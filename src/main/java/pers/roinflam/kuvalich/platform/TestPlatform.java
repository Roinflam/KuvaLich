package pers.roinflam.kuvalich.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

/**
 * GameTest 里要走平台原生路径的几件事。两端共用的测试经这里发平台的事件，走到的是各平台自己的转发 / 回调，
 * 不是直接发自带总线的事件。
 */
public interface TestPlatform {

    enum Loader {
        FORGE,
        FABRIC
    }

    /** 已知差异只在某个平台上出现的测试，按它跳过。 */
    Loader loader();

    /** 加载器的假玩家（不进玩家列表、没有连接）。 */
    EntityPlayerMP fakePlayer(WorldServer level, GameProfile profile);

    void fireLoggedIn(EntityPlayerMP player);

    void fireStartTracking(EntityPlayerMP viewer, Entity target);

    /** @return 没被取消，允许去 */
    boolean fireTravelToDimension(Entity entity, ResourceKey<World> dimension);

    /**
     * 移出世界的玩家对象（下线、死亡后）上 {@link KuvaPlayerData#card} / {@link KuvaPlayerData#modules} 取到 null；
     * 测试要读那一刻的数据、或模拟重新登录时先恢复，用完再 {@link #invalidatePlayerData} 失效回去（Forge 的 reviveCaps / invalidateCaps）。
     */
    void revivePlayerData(EntityPlayer player);

    void invalidatePlayerData(EntityPlayer player);

    /** 玩家存档 NBT（{@code saveWithoutId} 的结果）里死亡后还在的那棵数据，对应 {@link KuvaPlayerData#persistedRead}；没有时给空 tag。 */
    NBTTagCompound persistedInSave(NBTTagCompound savedPlayer);

    /** 只用于失败信息：实体是否已经正式加入世界（Forge 的 isAddedToWorld）。 */
    boolean isAddedToWorld(Entity entity);
}
