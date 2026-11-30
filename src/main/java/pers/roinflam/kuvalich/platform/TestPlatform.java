package pers.roinflam.kuvalich.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;

/**
 * 测试里要走平台原生路径的几件事。两端共用的测试经这里发平台的事件，走到的是平台自己的转发 / 回调，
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
    boolean fireTravelToDimension(Entity entity, int dimension);

    /**
     * 测试要读移出世界那一刻的数据、或模拟重新登录时先恢复，用完再 {@link #invalidatePlayerData} 失效回去。
     * 1.12.2：能力本身不失效，失效是 ForgePlayerData 对已移出的玩家装的，这里开关的是它。
     */
    void revivePlayerData(EntityPlayer player);

    void invalidatePlayerData(EntityPlayer player);

    /** 玩家存档 NBT（{@code writeToNBT} 的结果）里死亡后还在的那棵数据，对应 {@link KuvaPlayerData#persistedRead}；没有时给空 tag。 */
    NBTTagCompound persistedInSave(NBTTagCompound savedPlayer);

    /** 只用于失败信息：实体是否已经正式加入世界。 */
    boolean isAddedToWorld(Entity entity);
}
