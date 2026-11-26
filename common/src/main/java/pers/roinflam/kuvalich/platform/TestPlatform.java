package pers.roinflam.kuvalich.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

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
    ServerPlayer fakePlayer(ServerLevel level, GameProfile profile);

    void fireLoggedIn(ServerPlayer player);

    void fireStartTracking(ServerPlayer viewer, Entity target);

    /** @return 没被取消，允许去 */
    boolean fireTravelToDimension(Entity entity, ResourceKey<Level> dimension);
}
