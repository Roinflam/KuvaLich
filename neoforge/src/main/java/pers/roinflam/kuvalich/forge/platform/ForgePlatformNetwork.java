package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import pers.roinflam.kuvalich.platform.ClientPacketRoutes;
import pers.roinflam.kuvalich.platform.KuvaPayload;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.platform.PlatformNetwork;
import pers.roinflam.kuvalich.platform.Services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 每张包表的每一项登记成一种负载，id 是表里的 {@code kuvalich:<短名><序号>}，协议号按表各自协商。
 * <p>
 * 包表在通用设置时才交进来，NeoForge 的 {@link RegisterPayloadHandlersEvent} 在加载完成之后才发，
 * 所以先收着，到事件里一次登记；事件发过之后再交进来的表登记不上，直接报错。
 * 处理函数默认在主线程跑。
 * </p>
 */
public final class ForgePlatformNetwork implements PlatformNetwork {

    private final Set<String> channelNames = new HashSet<>();
    private final List<PacketTable> pending = new ArrayList<>();
    private volatile Map<Class<?>, PacketTable.Entry<?>> byType = Map.of();
    private boolean locked;

    public static void attach(IEventBus modEventBus) {
        ForgePlatformNetwork net = (ForgePlatformNetwork) Services.network();
        modEventBus.addListener(RegisterPayloadHandlersEvent.class, net::onRegisterPayloadHandlers);
    }

    @Override
    public synchronized void register(PacketTable table) {
        if (locked) {
            throw new IllegalStateException("网络负载已经登记完了，来不及登记通道：" + table.channel());
        }
        if (!channelNames.add(table.channel())) {
            throw new IllegalStateException("通道登记了两次：" + table.channel());
        }
        Map<Class<?>, PacketTable.Entry<?>> next = new HashMap<>(byType);
        for (PacketTable.Entry<?> entry : table.entries()) {
            if (next.putIfAbsent(entry.type(), entry) != null) {
                throw new IllegalStateException("包类在两条通道里都登记了：" + entry.type().getName());
            }
        }
        byType = Map.copyOf(next);
        pending.add(table);
    }

    private synchronized void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
        locked = true;
        for (PacketTable table : pending) {
            PayloadRegistrar registrar = event.registrar(table.protocol());
            for (PacketTable.Entry<?> entry : table.entries()) {
                registerEntry(registrar, entry);
            }
        }
        pending.clear();
    }

    private static <T> void registerEntry(PayloadRegistrar registrar, PacketTable.Entry<T> entry) {
        if (entry.direction() == PacketTable.Direction.TO_SERVER) {
            var handler = entry.handler();
            registrar.playToServer(entry.payloadType(), entry.codec(),
                    (payload, ctx) -> handler.accept(payload.body(), (ServerPlayer) ctx.player()));
        } else {
            registrar.playToClient(entry.payloadType(), entry.codec(), (payload, ctx) -> {
                if (FMLEnvironment.dist.isClient()) {
                    ClientPacketRoutes.dispatch(payload.body());
                }
            });
        }
    }

    private KuvaPayload<?> wrap(Object packet) {
        PacketTable.Entry<?> entry = byType.get(packet.getClass());
        if (entry == null) {
            throw new IllegalArgumentException("没有登记过的包：" + packet.getClass().getName());
        }
        return entry.wrap(packet);
    }

    @Override
    public boolean ready() {
        return !byType.isEmpty();
    }

    @Override
    public void toPlayer(ServerPlayer player, Object packet) {
        PacketDistributor.sendToPlayer(player, wrap(packet));
    }

    @Override
    public void toServer(Object packet) {
        PacketDistributor.sendToServer(wrap(packet));
    }

    @Override
    public void toTracking(Entity entity, Object packet) {
        PacketDistributor.sendToPlayersTrackingEntity(entity, wrap(packet));
    }

    @Override
    public void toTrackingAndSelf(Entity entity, Object packet) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, wrap(packet));
    }

    @Override
    public void toNear(Level level, Vec3 point, double radius, Object packet) {
        if (level instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayersNear(serverLevel, null, point.x, point.y, point.z, radius, wrap(packet));
        }
    }

    @Override
    public void toAll(MinecraftServer server, Object packet) {
        server.getPlayerList().broadcastAll(new ClientboundCustomPayloadPacket(wrap(packet)));
    }
}
