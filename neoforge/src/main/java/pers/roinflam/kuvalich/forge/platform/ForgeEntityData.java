package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import pers.roinflam.kuvalich.platform.PlatformEntityData;

public final class ForgeEntityData implements PlatformEntityData {

    @Override
    public CompoundTag get(Entity entity) {
        return entity.getPersistentData();
    }
}
