package pers.roinflam.kuvalich.fabric.platform;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.platform.PlatformNetwork;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * 每个包一个频道 {@code kuvalich:<表的短名><序号>}（{@code m0}…{@code m22}、{@code e0}），包体就是包类自己的编码，
 * 不像 Forge 那样在通道里再带一个序号。服务端收的包在这里挂，客户端收的由客户端入口经 {@link #forEachTable} 挂；
 * 方向不对的包两端都没有接收的，到了直接丢掉。协议号的核对在登录阶段做，见 {@code net/FabricHandshake}。
 */
public final class FabricPlatformNetwork implements PlatformNetwork {

    public record Channel<T>(ResourceLocation id, PacketTable.Entry<T> entry) {

        FriendlyByteBuf encode(Object packet) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            entry.encoder().accept(entry.type().cast(packet), buf);
            return buf;
        }
    }

    private final List<PacketTable> tables = new ArrayList<>();
    private final List<Consumer<PacketTable>> tableListeners = new ArrayList<>();
    private volatile Map<Class<?>, Channel<?>> byType = Map.of();
    private volatile BiConsumer<ResourceLocation, FriendlyByteBuf> serverSender;

    public static FabricPlatformNetwork get() {
        return (FabricPlatformNetwork) Services.network();
    }

    public static ResourceLocation channelId(PacketTable table, PacketTable.Entry<?> entry) {
        return KuvaIds.of(Reference.MOD_ID, table.shortName() + entry.index());
    }

    @Override
    public void register(PacketTable table) {
        List<Consumer<PacketTable>> listeners;
        synchronized (this) {
            for (PacketTable known : tables) {
                if (known.channel().equals(table.channel())) {
                    throw new IllegalStateException("通道登记了两次：" + table.channel());
                }
                if (known.shortName().equals(table.shortName())) {
                    throw new IllegalStateException("两条通道的短名相同，频道名会撞：" + table.shortName());
                }
            }
            Map<Class<?>, Channel<?>> next = new HashMap<>(byType);
            for (PacketTable.Entry<?> entry : table.entries()) {
                if (next.putIfAbsent(entry.type(), new Channel<>(channelId(table, entry), entry)) != null) {
                    throw new IllegalStateException("包类在两条通道里都登记了：" + entry.type().getName());
                }
            }
            for (PacketTable.Entry<?> entry : table.entries()) {
                if (entry.direction() == PacketTable.Direction.TO_SERVER) {
                    registerServerReceiver(channelId(table, entry), entry);
                }
            }
            tables.add(table);
            byType = Map.copyOf(next);
            listeners = List.copyOf(tableListeners);
        }
        for (Consumer<PacketTable> listener : listeners) {
            listener.accept(table);
        }
    }

    // 包体在网络线程上解完（回调返回后缓冲就释放了），发送者也在这里取，处理放到主线程
    private static <T> void registerServerReceiver(ResourceLocation id, PacketTable.Entry<T> entry) {
        BiConsumer<T, ServerPlayer> handler = Objects.requireNonNull(entry.handler());
        ServerPlayNetworking.registerGlobalReceiver(id, (server, player, listener, buf, responseSender) -> {
            T packet = entry.decoder().apply(buf);
            server.execute(() -> handler.accept(packet, player));
        });
    }

    /** 已登记的表先逐个交给 {@code listener}，之后新登记的也交给它。 */
    public void forEachTable(Consumer<PacketTable> listener) {
        List<PacketTable> known;
        synchronized (this) {
            known = List.copyOf(tables);
            tableListeners.add(listener);
        }
        for (PacketTable table : known) {
            listener.accept(table);
        }
    }

    /** 已登记的表，按登记先后。 */
    public synchronized List<PacketTable> tables() {
        return List.copyOf(tables);
    }

    /** 往服务端发的那条路只有客户端有，由客户端入口接上。 */
    public void setServerSender(BiConsumer<ResourceLocation, FriendlyByteBuf> sender) {
        if (serverSender != null) {
            throw new IllegalStateException("往服务端发包的通路已经接过了");
        }
        serverSender = Objects.requireNonNull(sender);
    }

    private Channel<?> channelOf(Object packet) {
        Channel<?> channel = byType.get(packet.getClass());
        if (channel == null) {
            throw new IllegalArgumentException("没有登记过的包：" + packet.getClass().getName());
        }
        return channel;
    }

    private Packet<?> toClientPacket(Object packet) {
        Channel<?> channel = channelOf(packet);
        return ServerPlayNetworking.createS2CPacket(channel.id(), channel.encode(packet));
    }

    @Override
    public boolean ready() {
        return !byType.isEmpty();
    }

    @Override
    public void toPlayer(ServerPlayer player, Object packet) {
        Packet<?> vanilla = toClientPacket(packet);
        if (player.connection != null) {
            player.connection.send(vanilla);
        }
    }

    @Override
    public void toServer(Object packet) {
        BiConsumer<ResourceLocation, FriendlyByteBuf> sender = serverSender;
        if (sender == null) {
            throw new IllegalStateException("只有客户端能往服务端发包：" + packet.getClass().getName());
        }
        Channel<?> channel = channelOf(packet);
        sender.accept(channel.id(), channel.encode(packet));
    }

    // 下面三种和 Forge 的 PacketDistributor 走的是同一个原版方法，收到的人一样
    @Override
    public void toTracking(Entity entity, Object packet) {
        Packet<?> vanilla = toClientPacket(packet);
        if (entity.level().getChunkSource() instanceof ServerChunkCache chunks) {
            chunks.broadcast(entity, vanilla);
        }
    }

    @Override
    public void toTrackingAndSelf(Entity entity, Object packet) {
        Packet<?> vanilla = toClientPacket(packet);
        if (entity.level().getChunkSource() instanceof ServerChunkCache chunks) {
            chunks.broadcastAndSend(entity, vanilla);
        }
    }

    @Override
    public void toNear(Level level, Vec3 point, double radius, Object packet) {
        Packet<?> vanilla = toClientPacket(packet);
        MinecraftServer server = level.getServer();
        if (server != null) {
            server.getPlayerList().broadcast(null, point.x, point.y, point.z, radius, level.dimension(), vanilla);
        }
    }

    @Override
    public void toAll(MinecraftServer server, Object packet) {
        server.getPlayerList().broadcastAll(toClientPacket(packet));
    }
}
