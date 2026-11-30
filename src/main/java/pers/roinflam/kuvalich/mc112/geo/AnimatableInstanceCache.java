package pers.roinflam.kuvalich.mc112.geo;

import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * 1.20.1 GeckoLib 4 {@code AnimatableInstanceCache}：按实例编号存 {@link AnimatableManager}。
 * 同时是 GeckoLib 3 的 {@link AnimationFactory}，3 按 int 编号来取的是同一份。
 */
public class AnimatableInstanceCache extends AnimationFactory {

    static {
        // GeckoLib 3 的控制器换片、推进时都要按对象找模型；取最近一次给这个对象处理动画的那个模型
        software.bernie.geckolib3.core.controller.AnimationController.addModelFetcher(
                (software.bernie.geckolib3.core.controller.AnimationController.ModelFetcher<Object>) object ->
                        object instanceof GeoAnimatable ? modelOf((GeoAnimatable) object) : null);
    }

    private final GeoAnimatable animatable;
    private final Map<Integer, AnimatableManager<?>> managers = new HashMap<>();
    @Nullable
    private IAnimatableModel<?> model;

    public AnimatableInstanceCache(GeoAnimatable animatable) {
        super(animatable);
        this.animatable = animatable;
    }

    /** 编号取低 32 位：GeckoLib 3 一路传的是 int。 */
    @SuppressWarnings("unchecked")
    public <T extends GeoAnimatable> AnimatableManager<T> getManagerForId(long uniqueId) {
        Integer key = (int) uniqueId;
        AnimatableManager<?> manager = this.managers.get(key);
        if (manager == null) {
            manager = new AnimatableManager<>(this.animatable);
            this.managers.put(key, manager);
        }
        return (AnimatableManager<T>) manager;
    }

    @Override
    public AnimationData getOrCreateAnimationData(Integer uniqueID) {
        return getManagerForId(uniqueID).data();
    }

    @Nullable
    public IAnimatableModel<?> model() {
        return this.model;
    }

    /** 客户端模型每次给这个对象处理动画前登记自己。 */
    public void bindModel(IAnimatableModel<?> model) {
        this.model = model;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static IAnimatableModel<Object> modelOf(GeoAnimatable animatable) {
        AnimatableInstanceCache cache = animatable.getAnimatableInstanceCache();
        return cache == null ? null : (IAnimatableModel<Object>) cache.model;
    }
}
