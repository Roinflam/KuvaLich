package pers.roinflam.kuvalich.forge.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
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
    public EntityPlayerMP fakePlayer(WorldServer level, GameProfile profile) {
        return FakePlayerFactory.get(level, profile);
    }

    @Override
    public void fireLoggedIn(EntityPlayerMP player) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    }

    @Override
    public void fireStartTracking(EntityPlayerMP viewer, Entity target) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.StartTracking(viewer, target));
    }

    @Override
    public boolean fireTravelToDimension(Entity entity, ResourceKey<World> dimension) {
        return !MinecraftForge.EVENT_BUS.post(new EntityTravelToDimensionEvent(entity, dimension));
    }

    @Override
    public void revivePlayerData(EntityPlayer player) {
        player.reviveCaps();
    }

    @Override
    public void invalidatePlayerData(EntityPlayer player) {
        player.invalidateCaps();
    }

    @Override
    public NBTTagCompound persistedInSave(NBTTagCompound savedPlayer) {
        return savedPlayer.getCompoundTag("ForgeData").getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }

    @Override
    public boolean isAddedToWorld(Entity entity) {
        return entity.isAddedToWorld();
    }
}
