package pers.roinflam.kuvalich.mc112.geo;

import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;

/**
 * 1.20.1 GeckoLib 4 {@code GeoAnimatable}：业务类照 4 的写法实现 {@link #registerControllers(AnimatableManager.ControllerRegistrar)}
 * 和 {@link #getAnimatableInstanceCache()}，GeckoLib 3 要的两个方法由这里接过去。
 */
public interface GeoAnimatable extends IAnimatable {

    void registerControllers(AnimatableManager.ControllerRegistrar controllers);

    AnimatableInstanceCache getAnimatableInstanceCache();

    /** 没有动画管着的骨骼回到原位要几刻。 */
    default double getBoneResetTime() {
        return 1;
    }

    default boolean shouldPlayAnimsWhileGamePaused() {
        return false;
    }

    /** 动画计时用的刻数；实体用自己的存活刻数，别的按真实时间（一秒 20 刻）。 */
    default double getTick(Object object) {
        return System.nanoTime() / 5.0E7D;
    }

    @Override
    default AnimationFactory getFactory() {
        return getAnimatableInstanceCache();
    }

    @Override
    default void registerControllers(AnimationData data) {
        registerControllers(new AnimatableManager.ControllerRegistrar(data));
    }
}
