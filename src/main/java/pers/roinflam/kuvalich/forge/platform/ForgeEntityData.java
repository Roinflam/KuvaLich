package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import pers.roinflam.kuvalich.platform.PlatformEntityData;

public final class ForgeEntityData implements PlatformEntityData {

    @Override
    public NBTTagCompound get(Entity entity) {
        return entity.getEntityData();
    }
}
