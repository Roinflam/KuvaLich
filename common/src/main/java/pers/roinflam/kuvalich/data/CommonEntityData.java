package pers.roinflam.kuvalich.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import pers.roinflam.kuvalich.platform.PlatformEntityData;

public final class CommonEntityData implements PlatformEntityData {

    public static final CommonEntityData INSTANCE = new CommonEntityData();

    private CommonEntityData() {
    }

    @Override
    public CompoundTag get(Entity entity) {
        return ((KuvaEntityStore) entity).kuvalich$entityData();
    }
}
