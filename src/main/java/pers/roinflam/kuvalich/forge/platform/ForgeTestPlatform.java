package pers.roinflam.kuvalich.forge.platform;

import com.mojang.authlib.GameProfile;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import pers.roinflam.kuvalich.platform.TestPlatform;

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
        FMLCommonHandler.instance().firePlayerLoggedIn(player);
    }

    @Override
    public void fireStartTracking(EntityPlayerMP viewer, Entity target) {
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.StartTracking(viewer, target));
    }

    @Override
    public boolean fireTravelToDimension(Entity entity, int dimension) {
        return !MinecraftForge.EVENT_BUS.post(new EntityTravelToDimensionEvent(entity, dimension));
    }

    @Override
    public void revivePlayerData(EntityPlayer player) {
        ForgePlayerData.revive(player);
    }

    @Override
    public void invalidatePlayerData(EntityPlayer player) {
        ForgePlayerData.invalidate(player);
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
