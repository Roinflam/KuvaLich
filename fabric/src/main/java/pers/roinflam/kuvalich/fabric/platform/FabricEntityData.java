package pers.roinflam.kuvalich.fabric.platform;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import pers.roinflam.kuvalich.platform.PlatformEntityData;

public final class FabricEntityData implements PlatformEntityData {

    @Override
    public CompoundTag get(Entity entity) {
        return ((KuvaEntityStore) entity).kuvalich$entityData();
    }
}
