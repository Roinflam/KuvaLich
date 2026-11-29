package pers.roinflam.kuvalich.fabric.platform;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent;
import pers.roinflam.kuvalich.data.CommonPlayerData;
import pers.roinflam.kuvalich.data.PlayerDataIO;
import pers.roinflam.kuvalich.fabric.event.logic.FabricLogicEvents;
import pers.roinflam.kuvalich.platform.TestPlatform;

/**
 * 有 Fabric 回调的走回调（追踪），登入走逻辑事件那边 mixin 调的同一个入口；跨维度在 Fabric 上本来就是 mixin 直接发自带事件，这里也直接发。
 */
public final class FabricTestPlatform implements TestPlatform {

    @Override
    public Loader loader() {
        return Loader.FABRIC;
    }

    @Override
    public ServerPlayer fakePlayer(ServerLevel level, GameProfile profile) {
        return FakePlayer.get(level, profile);
    }

    @Override
    public void fireLoggedIn(ServerPlayer player) {
        FabricLogicEvents.loggedIn(player);
    }

    @Override
    public void fireStartTracking(ServerPlayer viewer, Entity target) {
        EntityTrackingEvents.START_TRACKING.invoker().onStartTracking(target, viewer);
    }

    @Override
    public boolean fireTravelToDimension(Entity entity, ResourceKey<Level> dimension) {
        return !KuvaBus.post(new EntityTravelToDimensionEvent(entity, dimension)).isCanceled();
    }

    @Override
    public void revivePlayerData(Player player) {
        CommonPlayerData.overrideAvailability(player, true);
    }

    @Override
    public void invalidatePlayerData(Player player) {
        CommonPlayerData.overrideAvailability(player, false);
    }

    @Override
    public CompoundTag persistedInSave(CompoundTag savedPlayer) {
        return savedPlayer.getCompound(PlayerDataIO.ROOT).getCompound(PlayerDataIO.PERSISTED);
    }

    // 只用于失败信息。Forge 的 isAddedToWorld 在开始 / 结束追踪时置、清，对应这里能不能按 UUID 在世界里查到它
    @Override
    public boolean isAddedToWorld(Entity entity) {
        return !entity.isRemoved() && entity.level() instanceof ServerLevel level
                && level.getEntity(entity.getUUID()) == entity;
    }
}
