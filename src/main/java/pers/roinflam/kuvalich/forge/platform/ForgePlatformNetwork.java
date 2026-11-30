package pers.roinflam.kuvalich.forge.platform;

import io.netty.buffer.Unpooled;
import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.versioning.DefaultArtifactVersion;
import net.minecraftforge.fml.relauncher.Side;
import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import pers.roinflam.kuvalich.mc112.net.KuvaMessage;
import pers.roinflam.kuvalich.network.KuvaPackets;
import pers.roinflam.kuvalich.platform.ClientPacketRoutes;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.platform.PlatformNetwork;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 每张包表一个 {@link SimpleNetworkWrapper}，通道里只登记一种 {@link KuvaMessage}，包序号写在消息体开头，
 * 序号和方向都和 1.20.1 的包表一样。
 * <p>
 * 1.12.2：处理器跑在网络线程上，解码就地做（和 1.20.1 一样），处理一律排到主线程。
 * 收到方向不对的包不解码、直接丢，对应 1.20.1 登记时带的方向。
 * 通道没有各自的协议号，两端对不对得上靠主类的 {@code @NetworkCheckHandler} 调 {@link #acceptsRemote}。
 * </p>
 */
public final class ForgePlatformNetwork implements PlatformNetwork {

    // 1.12.2 握手按最多 20 个字符读通道名，超了直接断线
    private static final int MAX_CHANNEL_NAME = 20;

    private final Set<String> channelNames = new HashSet<>();
    private volatile Map<Class<?>, Bound> byType = Compat.mapOf();
    private volatile Map<String, Bound> byName = Compat.mapOf();

    private static final class Bound {
        final PacketTable table;
        final SimpleNetworkWrapper wrapper;
        final Map<Class<?>, PacketTable.Entry<?>> entries = new HashMap<>();

        Bound(PacketTable table, SimpleNetworkWrapper wrapper) {
            this.table = table;
            this.wrapper = wrapper;
            for (PacketTable.Entry<?> e : table.entries()) {
                entries.put(e.type(), e);
            }
        }
    }

    /** 按通道名取登记过的 {@link SimpleNetworkWrapper}，没登记过返回 null。给比对包字节的测试用。 */
    @Nullable
    public static SimpleNetworkWrapper channel(String name) {
        Bound b = Services.network() instanceof ForgePlatformNetwork net ? net.byName.get(name) : null;
        return b == null ? null : b.wrapper;
    }

    public static String channelId(PacketTable table) {
        return Reference.MOD_ID + ":" + table.channel();
    }

    /**
     * 握手时比对方的模组版本。1.12.2 握手只交换模组列表，协议号传不过去，所以改成：对方的版本不低于
     * {@link KuvaPackets#PROTOCOL_SINCE}（当前协议从哪一版起）才放行。两端都查，新旧哪边先拒都会断开。
     * 对方没装本模组时一律拒绝，和 1.20.1 通道缺失时拒绝连接一样。
     */
    public static boolean acceptsRemote(Map<String, String> mods, Side remoteSide) {
        String version = mods.get(Reference.MOD_ID);
        if (version == null) {
            // 空表是 FML 启动时试探「接不接受原版对端」，不是真有人连进来
            if (!mods.isEmpty()) {
                LogUtil.warn("对方（" + remoteSide + "）没装赤毒玄骸，拒绝连接");
            }
            return false;
        }
        boolean ok = new DefaultArtifactVersion(version)
                .compareTo(new DefaultArtifactVersion(KuvaPackets.PROTOCOL_SINCE)) >= 0;
        if (!ok) {
            LogUtil.warn("对方（" + remoteSide + "）的赤毒玄骸版本是 " + version + "，至少要 " + KuvaPackets.PROTOCOL_SINCE
                    + "（协议 " + KuvaPackets.PROTOCOL_VERSION + "）");
        }
        return ok;
    }

    @Override
    public synchronized void register(PacketTable table) {
        if (!channelNames.add(table.channel())) {
            throw new IllegalStateException("通道登记了两次：" + table.channel());
        }
        String id = channelId(table);
        if (id.length() > MAX_CHANNEL_NAME) {
            throw new IllegalStateException("通道名超过 " + MAX_CHANNEL_NAME + " 个字符：" + id);
        }
        // 序号写成一个字节
        if (table.entries().size() > 256) {
            throw new IllegalStateException("一条通道最多 256 个包：" + id);
        }
        SimpleNetworkWrapper wrapper = NetworkRegistry.INSTANCE.newSimpleChannel(id);
        Bound bound = new Bound(table, wrapper);
        Map<Class<?>, Bound> next = new HashMap<>(byType);
        for (PacketTable.Entry<?> entry : table.entries()) {
            if (next.putIfAbsent(entry.type(), bound) != null) {
                throw new IllegalStateException("包类在两条通道里都登记了：" + entry.type().getName());
            }
        }
        // 两侧都登记同一个判别号：收包一侧按自己这一侧找处理器
        wrapper.registerMessage(new Receiver(table, Side.SERVER), KuvaMessage.class, 0, Side.SERVER);
        wrapper.registerMessage(new Receiver(table, Side.CLIENT), KuvaMessage.class, 0, Side.CLIENT);
        byType = Compat.mapCopyOf(next);
        Map<String, Bound> names = new HashMap<>(byName);
        names.put(table.channel(), bound);
        byName = Compat.mapCopyOf(names);
    }

    /** 包序号 + 包体，和线上一样。给测试比对字节用。 */
    public static <T> void encode(PacketTable.Entry<T> entry, Object packet, FriendlyByteBuf out) {
        out.writeByte(entry.index());
        entry.encoder().accept(entry.type().cast(packet), out);
    }

    /**
     * 读包序号，找出这一侧该收的那一项；序号不在表里、或者方向和收包这一侧不符时返回 null，调用方不再解码。
     * 1.20.1 收到不认识的序号、方向不对的包也是记一条日志就丢掉。
     */
    @Nullable
    public static PacketTable.Entry<?> entryFor(PacketTable table, FriendlyByteBuf in, Side receivingSide) {
        int index = in.readUnsignedByte();
        if (index >= table.entries().size()) {
            LogUtil.error("通道 " + table.channel() + " 收到不认识的包序号 " + index + "，丢掉");
            return null;
        }
        PacketTable.Entry<?> entry = table.entries().get(index);
        PacketTable.Direction expected = receivingSide == Side.SERVER
                ? PacketTable.Direction.TO_SERVER : PacketTable.Direction.TO_CLIENT;
        if (entry.direction() != expected) {
            LogUtil.error("通道 " + table.channel() + " 的包 " + entry.type().getSimpleName() + " 方向不对，丢掉");
            return null;
        }
        return entry;
    }

    public static final class Receiver implements IMessageHandler<KuvaMessage, IMessage> {
        private final PacketTable table;
        private final Side side;

        Receiver(PacketTable table, Side side) {
            this.table = table;
            this.side = side;
        }

        @Override
        @Nullable
        public IMessage onMessage(KuvaMessage message, MessageContext ctx) {
            FriendlyByteBuf in = message.read();
            PacketTable.Entry<?> entry = entryFor(table, in, side);
            if (entry == null) {
                return null;
            }
            Object packet = entry.decoder().apply(in);
            if (side == Side.SERVER) {
                // 发送者在网络线程上取（和 1.20.1 一样），处理放到主线程
                EntityPlayerMP sender = ctx.getServerHandler().player;
                FMLCommonHandler.instance().getWorldThread(ctx.netHandler)
                        .addScheduledTask(() -> handleOnServer(entry, packet, sender));
            } else {
                FMLCommonHandler.instance().getWorldThread(ctx.netHandler).addScheduledTask(() -> {
                    if (FMLCommonHandler.instance().getSide().isClient()) {
                        ClientPacketRoutes.dispatch(packet);
                    }
                });
            }
            return null;
        }
    }

    private static <T> void handleOnServer(PacketTable.Entry<T> entry, Object packet, @Nullable EntityPlayerMP sender) {
        if (entry.handler() != null) {
            entry.handler().accept(entry.type().cast(packet), sender);
        }
    }

    private Bound boundOf(Object packet) {
        Bound bound = byType.get(packet.getClass());
        if (bound == null) {
            throw new IllegalArgumentException("没有登记过的包：" + packet.getClass().getName());
        }
        return bound;
    }

    private static KuvaMessage message(Bound bound, Object packet) {
        PacketTable.Entry<?> entry = bound.entries.get(packet.getClass());
        FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
        encode(entry, packet, out);
        return new KuvaMessage(out);
    }

    @Override
    public boolean ready() {
        return !byType.isEmpty();
    }

    @Override
    public void toPlayer(EntityPlayerMP player, Object packet) {
        Bound b = boundOf(packet);
        b.wrapper.sendTo(message(b, packet), player);
    }

    @Override
    public void toServer(Object packet) {
        Bound b = boundOf(packet);
        b.wrapper.sendToServer(message(b, packet));
    }

    @Override
    public void toTracking(Entity entity, Object packet) {
        Bound b = boundOf(packet);
        b.wrapper.sendToAllTracking(message(b, packet), entity);
    }

    // 1.12.2 的 sendToAllTracking 不含实体自己
    @Override
    public void toTrackingAndSelf(Entity entity, Object packet) {
        Bound b = boundOf(packet);
        KuvaMessage msg = message(b, packet);
        b.wrapper.sendToAllTracking(msg, entity);
        if (entity instanceof EntityPlayerMP player && player.connection != null) {
            b.wrapper.sendTo(msg, player);
        }
    }

    @Override
    public void toNear(World level, Vec3d point, double radius, Object packet) {
        Bound b = boundOf(packet);
        b.wrapper.sendToAllAround(message(b, packet), new NetworkRegistry.TargetPoint(
                level.provider.getDimension(), point.x, point.y, point.z, radius));
    }

    @Override
    public void toAll(MinecraftServer server, Object packet) {
        Bound b = boundOf(packet);
        b.wrapper.sendToAll(message(b, packet));
    }
}
