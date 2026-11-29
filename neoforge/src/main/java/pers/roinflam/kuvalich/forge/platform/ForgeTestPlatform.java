package pers.roinflam.kuvalich.forge.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import pers.roinflam.kuvalich.platform.TestPlatform;

/** 发的都是 Forge 总线上的原事件，经转发进自带总线，测到的就是转发本身。 */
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
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    }

    @Override
    public void fireStartTracking(ServerPlayer viewer, Entity target) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.StartTracking(viewer, target));
    }

    @Override
    public boolean fireTravelToDimension(Entity entity, ResourceKey<Level> dimension) {
        return !MinecraftForge.EVENT_BUS.post(new EntityTravelToDimensionEvent(entity, dimension));
    }

    @Override
    public void revivePlayerData(Player player) {
        player.reviveCaps();
    }

    @Override
    public void invalidatePlayerData(Player player) {
        player.invalidateCaps();
    }

    @Override
    public CompoundTag persistedInSave(CompoundTag savedPlayer) {
        return savedPlayer.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG);
    }

    @Override
    public boolean isAddedToWorld(Entity entity) {
        return entity.isAddedToWorld();
    }
}
