package pers.roinflam.kuvalich.mc112.geo;

/** 1.20.1 GeckoLib 4 {@code GeckoLibUtil}。 */
public final class GeckoLibUtil {

    private GeckoLibUtil() {
    }

    public static AnimatableInstanceCache createInstanceCache(GeoAnimatable animatable) {
        return new AnimatableInstanceCache(animatable);
    }
}
