package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTBase;
import net.minecraft.entity.player.EntityPlayer;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;

import javax.annotation.Nullable;
import net.minecraftforge.common.util.Constants;

/**
 * 能力照旧挂在 {@link CapabilityRegistryHandler}，这里只是取；玩家对象移除后能力失效，取到 null。
 * persisted 就是 {@code ForgeData.PlayerPersisted}，存档路径不变。
 */
public final class ForgePlayerData implements KuvaPlayerData {

    @Override
    @Nullable
    public RequiemCard card(EntityPlayer player) {
        return player.getCapability(CapabilityRegistryHandler.REQUIEM_CARD).orElse(null);
    }

    @Override
    @Nullable
    public WarframeModules modules(EntityPlayer player) {
        return player.getCapability(CapabilityRegistryHandler.WARFRAME_MODULES).orElse(null);
    }

    @Override
    public NBTTagCompound persistedRead(EntityPlayer player) {
        return player.getPersistentData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }

    @Override
    public NBTTagCompound persistedForWrite(EntityPlayer player) {
        NBTTagCompound data = player.getPersistentData();
        if (!data.contains(EntityPlayer.PERSISTED_NBT_TAG, Constants.NBT.TAG_COMPOUND)) {
            data.put(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
        }
        return data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }

    @Override
    public NBTTagCompound volatileData(EntityPlayer player) {
        return player.getPersistentData();
    }
}
