package pers.roinflam.kuvalich.bus.event;

import net.minecraft.resources.ResourceKey;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：EntityTravelToDimensionEvent；NeoForge 1.21.1：EntityTravelToDimensionEvent。取消则不换维度。 */
public class EntityTravelToDimensionEvent extends EntityEvent implements ICancellableEvent {

    private final ResourceKey<World> dimension;

    public EntityTravelToDimensionEvent(Entity entity, ResourceKey<World> dimension) {
        super(entity);
        this.dimension = dimension;
    }

    public ResourceKey<World> getDimension() {
        return dimension;
    }
}
