package pers.roinflam.kuvalich.mc112.geo;

import net.minecraft.entity.Entity;

/** 1.20.1 GeckoLib 4 {@code GeoEntity}。 */
public interface GeoEntity extends GeoAnimatable {

    @Override
    default double getTick(Object entity) {
        return ((Entity) entity).ticksExisted;
    }
}
