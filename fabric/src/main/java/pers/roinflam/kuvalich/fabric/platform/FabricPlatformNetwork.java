package pers.roinflam.kuvalich.fabric.platform;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.platform.KuvaPayload;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.platform.PlatformNetwork;
import pers.roinflam.kuvalich.platform.Services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * 每个包一个负载类型，id 是包表给的 {@code kuvalich:<表的短名><序号>}。负载类型两端都在这里登记（Fabric 要求先登记类型、
 * 再挂收包处理器）；服务端收的包在这里挂处理器，客户端收的由客户端入口经 {@link #forEachTable} 挂。
 * 协议号的核对在配置阶段做，见 {@code net/FabricHandshake}。
 */
public final class FabricPlatformNetwork implements PlatformNetwork {

    private final List<PacketTable> tables = new ArrayList<>();
    private final List<Consumer<PacketTable>> tableListeners = new ArrayList<>();
    private volatile Map<Class<?>, PacketTable.Entry<?>> byType = Map.of();
    private volatile Consumer<CustomPacketPayload> serverSender;

    public static FabricPlatformNetwork get() {
        return (FabricPlatformNetwork) Services.network();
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
                    throw new IllegalStateException("两条通道的短名相同，负载 id 会撞：" + table.shortName());
                }
            }
            Map<Class<?>, PacketTable.Entry<?>> next = new HashMap<>(byType);
            for (PacketTable.Entry<?> entry : table.entries()) {
                if (next.putIfAbsent(entry.type(), entry) != null) {
                    throw new IllegalStateException("包类在两条通道里都登记了：" + entry.type().getName());
                }
            }
            for (PacketTable.Entry<?> entry : table.entries()) {
                registerType(entry);
            }
            tables.add(table);
            byType = Map.copyOf(next);
            listeners = List.copyOf(tableListeners);
        }
        for (Consumer<PacketTable> listener : listeners) {
            listener.accept(table);
        }
    }

    // Fabric 的收包处理器本来就在服务端主线程上调，包体在网络线程上已经解完
    private static <T> void registerType(PacketTable.Entry<T> entry) {
        if (entry.direction() == PacketTable.Direction.TO_CLIENT) {
            PayloadTypeRegistry.playS2C().register(entry.payloadType(), entry.codec());
            return;
        }
        PayloadTypeRegistry.playC2S().register(entry.payloadType(), entry.codec());
        BiConsumer<T, ServerPlayer> handler = Objects.requireNonNull(entry.handler());
        ServerPlayNetworking.registerGlobalReceiver(entry.payloadType(),
                (payload, context) -> handler.accept(payload.body(), context.player()));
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
    public void setServerSender(Consumer<CustomPacketPayload> sender) {
        if (serverSender != null) {
            throw new IllegalStateException("往服务端发包的通路已经接过了");
        }
        serverSender = Objects.requireNonNull(sender);
    }

    private KuvaPayload<?> wrap(Object packet) {
        PacketTable.Entry<?> entry = byType.get(packet.getClass());
        if (entry == null) {
            throw new IllegalArgumentException("没有登记过的包：" + packet.getClass().getName());
        }
        return entry.wrap(packet);
    }

    private Packet<?> toClientPacket(Object packet) {
        return ServerPlayNetworking.createS2CPacket(wrap(packet));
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
        Consumer<CustomPacketPayload> sender = serverSender;
        if (sender == null) {
            throw new IllegalStateException("只有客户端能往服务端发包：" + packet.getClass().getName());
        }
        sender.accept(wrap(packet));
    }

    // 下面三种和 NeoForge 的 PacketDistributor 走的是同一个原版方法，收到的人一样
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
