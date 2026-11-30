package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import pers.roinflam.kuvalich.platform.ClientPacketRoutes;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.platform.PlatformNetwork;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 每张包表一个 {@link SimpleChannel}：通道名、协议号、两端都只认同一个协议号、消息 id 就是表里的序号、
 * 每个包都带方向，和改造前逐项相同，线上的包字节不变。
 */
public final class ForgePlatformNetwork implements PlatformNetwork {

    private final Set<String> channelNames = new HashSet<>();
    private volatile Map<Class<?>, SimpleChannel> byType = Compat.mapOf();
    private volatile Map<String, SimpleChannel> byName = Compat.mapOf();

    /** 按通道名取登记过的 {@link SimpleChannel}，没登记过返回 null。给还没改走发包门面的老调用点和比对包字节的测试用。 */
    @Nullable
    public static SimpleChannel channel(String name) {
        return Services.network() instanceof ForgePlatformNetwork net ? net.byName.get(name) : null;
    }

    @Override
    public synchronized void register(PacketTable table) {
        if (!channelNames.add(table.channel())) {
            throw new IllegalStateException("通道登记了两次：" + table.channel());
        }
        String protocol = table.protocol();
        SimpleChannel channel = NetworkRegistry.newSimpleChannel(
                KuvaIds.of(Reference.MOD_ID, table.channel()),
                () -> protocol, protocol::equals, protocol::equals);
        Map<Class<?>, SimpleChannel> next = new HashMap<>(byType);
        for (PacketTable.Entry<?> entry : table.entries()) {
            if (next.putIfAbsent(entry.type(), channel) != null) {
                throw new IllegalStateException("包类在两条通道里都登记了：" + entry.type().getName());
            }
            registerEntry(channel, entry);
        }
        byType = Compat.mapCopyOf(next);
        Map<String, SimpleChannel> names = new HashMap<>(byName);
        names.put(table.channel(), channel);
        byName = Compat.mapCopyOf(names);
    }

    private static <T> void registerEntry(SimpleChannel channel, PacketTable.Entry<T> entry) {
        boolean toServer = entry.direction() == PacketTable.Direction.TO_SERVER;
        channel.registerMessage(entry.index(), entry.type(), entry.encoder(), entry.decoder(),
                toServer ? serverHandler(entry.handler()) : ForgePlatformNetwork::clientHandler,
                Optional.of(toServer ? NetworkDirection.PLAY_TO_SERVER : NetworkDirection.PLAY_TO_CLIENT));
    }

    // 发送者在网络线程上取（和改造前的处理函数一样），处理放到主线程
    private static <T> BiConsumer<T, Supplier<NetworkEvent.Context>> serverHandler(BiConsumer<T, EntityPlayerMP> handler) {
        return (msg, ctxSupplier) -> {
            NetworkEvent.Context ctx = ctxSupplier.get();
            EntityPlayerMP sender = ctx.getSender();
            ctx.enqueueWork(() -> handler.accept(msg, sender));
            ctx.setPacketHandled(true);
        };
    }

    private static <T> void clientHandler(T msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                ClientPacketRoutes.dispatch(msg);
            }
        });
        ctx.setPacketHandled(true);
    }

    private SimpleChannel channelOf(Object packet) {
        SimpleChannel channel = byType.get(packet.getClass());
        if (channel == null) {
            throw new IllegalArgumentException("没有登记过的包：" + packet.getClass().getName());
        }
        return channel;
    }

    @Override
    public boolean ready() {
        return !byType.isEmpty();
    }

    @Override
    public void toPlayer(EntityPlayerMP player, Object packet) {
        channelOf(packet).send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    @Override
    public void toServer(Object packet) {
        channelOf(packet).sendToServer(packet);
    }

    @Override
    public void toTracking(Entity entity, Object packet) {
        channelOf(packet).send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), packet);
    }

    @Override
    public void toTrackingAndSelf(Entity entity, Object packet) {
        channelOf(packet).send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), packet);
    }

    @Override
    public void toNear(World level, Vec3d point, double radius, Object packet) {
        channelOf(packet).send(PacketDistributor.NEAR.with(
                () -> new PacketDistributor.TargetPoint(point.x, point.y, point.z, radius, level.dimension())), packet);
    }

    @Override
    public void toAll(MinecraftServer server, Object packet) {
        channelOf(packet).send(PacketDistributor.ALL.noArg(), packet);
    }
}
