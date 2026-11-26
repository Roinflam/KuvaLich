package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.item.ItemEntity;

/** Forge：ItemEvent；NeoForge 1.21.1：ItemEvent。 */
public abstract class ItemEvent extends EntityEvent {

    protected ItemEvent(ItemEntity itemEntity) {
        super(itemEntity);
    }

    @Override
    public ItemEntity getEntity() {
        return (ItemEntity) super.getEntity();
    }
}
