package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.Entity;
import pers.roinflam.kuvalich.bus.Event;

/** Forge：EntityEvent；NeoForge 1.21.1：EntityEvent。 */
public abstract class EntityEvent extends Event {

    private final Entity entity;

    protected EntityEvent(Entity entity) {
        this.entity = entity;
    }

    public Entity getEntity() {
        return entity;
    }
}
