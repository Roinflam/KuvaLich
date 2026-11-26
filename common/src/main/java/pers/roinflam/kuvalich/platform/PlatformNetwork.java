package pers.roinflam.kuvalich.platform;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 网络的平台实现。业务代码不直接用，发包走 {@link KuvaNet}；包表由入口在初始化时交给 {@link #register}。
 * 发包按包对象的类找它所在的通道，没登记过的类抛 {@link IllegalArgumentException}。
 */
public interface PlatformNetwork {

    /** 登记一条通道和它的全部包。每条通道只登记一次。 */
    void register(PacketTable table);

    /** 登记过包表了（之前发包没有通道可走）。 */
    boolean ready();

    void toPlayer(ServerPlayer player, Object packet);

    void toServer(Object packet);

    /** 追踪这个实体的玩家，不含实体自己。 */
    void toTracking(Entity entity, Object packet);

    /** 追踪这个实体的玩家，实体是玩家时也发给它自己。 */
    void toTrackingAndSelf(Entity entity, Object packet);

    /** {@code level} 这个维度里、离 {@code point} 不超过 {@code radius} 格的玩家。 */
    void toNear(Level level, Vec3 point, double radius, Object packet);

    void toAll(MinecraftServer server, Object packet);
}
