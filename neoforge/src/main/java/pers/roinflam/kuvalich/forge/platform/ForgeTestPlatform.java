package pers.roinflam.kuvalich.forge.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import pers.roinflam.kuvalich.data.CommonPlayerData;
import pers.roinflam.kuvalich.data.PlayerDataIO;
import pers.roinflam.kuvalich.platform.TestPlatform;

/** 发的都是 NeoForge 总线上的原事件，经转发进自带总线，测到的就是转发本身。 */
public final class ForgeTestPlatform implements TestPlatform {

    @Override
    public Loader loader() {
        return Loader.FORGE;
    }

    @Override
    public ServerPlayer fakePlayer(ServerLevel level, GameProfile profile) {
        return FakePlayerFactory.get(level, profile);
    }

    @Override
    public void fireLoggedIn(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    }

    @Override
    public void fireStartTracking(ServerPlayer viewer, Entity target) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.StartTracking(viewer, target));
    }

    @Override
    public boolean fireTravelToDimension(Entity entity, ResourceKey<Level> dimension) {
        return !NeoForge.EVENT_BUS.post(new EntityTravelToDimensionEvent(entity, dimension)).isCanceled();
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

    @Override
    public boolean isAddedToWorld(Entity entity) {
        return entity.isAddedToLevel();
    }
}
