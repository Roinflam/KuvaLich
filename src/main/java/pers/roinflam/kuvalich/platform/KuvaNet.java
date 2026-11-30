package pers.roinflam.kuvalich.platform;

import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;

/**
 * 发包门面。六种发法一一对应改造前用到的 {@code PacketDistributor}：
 * PLAYER、{@code sendToServer}、TRACKING_ENTITY、TRACKING_ENTITY_AND_SELF、NEAR、ALL。
 * 原来先判 {@code KuvaLich.network == null} 的地方改判 {@link #ready()}。
 */
public final class KuvaNet {

    private KuvaNet() {
    }

    public static boolean ready() {
        return Services.network().ready();
    }

    public static void toPlayer(EntityPlayerMP player, Object packet) {
        Services.network().toPlayer(player, packet);
    }

    /** 只在客户端调。 */
    public static void toServer(Object packet) {
        Services.network().toServer(packet);
    }

    public static void toTracking(Entity entity, Object packet) {
        Services.network().toTracking(entity, packet);
    }

    public static void toTrackingAndSelf(Entity entity, Object packet) {
        Services.network().toTrackingAndSelf(entity, packet);
    }

    public static void toNear(World level, Vec3d point, double radius, Object packet) {
        Services.network().toNear(level, point, radius, packet);
    }

    public static void toAll(MinecraftServer server, Object packet) {
        Services.network().toAll(server, packet);
    }
}
