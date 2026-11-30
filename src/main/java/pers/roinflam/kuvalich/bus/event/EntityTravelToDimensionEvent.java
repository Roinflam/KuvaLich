package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.Entity;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：EntityTravelToDimensionEvent；NeoForge 1.21.1：EntityTravelToDimensionEvent。取消则不换维度。1.12.2 的维度是整数编号。 */
public class EntityTravelToDimensionEvent extends EntityEvent implements ICancellableEvent {

    private final int dimension;

    public EntityTravelToDimensionEvent(Entity entity, int dimension) {
        super(entity);
        this.dimension = dimension;
    }

    public int getDimension() {
        return dimension;
    }
}
