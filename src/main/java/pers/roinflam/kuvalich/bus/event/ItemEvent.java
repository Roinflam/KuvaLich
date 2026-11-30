package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.item.EntityItem;

/** Forge：ItemEvent；NeoForge 1.21.1：ItemEvent。 */
public abstract class ItemEvent extends EntityEvent {

    protected ItemEvent(EntityItem itemEntity) {
        super(itemEntity);
    }

    @Override
    public EntityItem getEntity() {
        return (EntityItem) super.getEntity();
    }
}
