package pers.roinflam.kuvalich.mc112.geo.client;

import pers.roinflam.kuvalich.mc112.geo.GeoAnimatable;
import software.bernie.geckolib3.core.IAnimatableModel;

import javax.annotation.Nullable;

/**
 * 1.20.1 GeckoLib 4 {@code AnimationProcessor}：就是 GeckoLib 3 的那个，按名字取骨骼时给 4 的 {@link GeoBone}。
 * 动画落在 3 的骨骼上，取到的包装读写的也是同一根。
 */
public class AnimationProcessor<T extends GeoAnimatable> extends software.bernie.geckolib3.core.processor.AnimationProcessor<T> {

    @Nullable
    private BakedGeoModel activeModel;

    public AnimationProcessor(IAnimatableModel<T> model) {
        super(model);
    }

    void setActiveModel(BakedGeoModel model) {
        this.activeModel = model;
        clearModelRendererList();
        for (GeoBone bone : model.topLevelBones()) {
            register(bone);
        }
    }

    private void register(GeoBone bone) {
        registerModelRenderer(bone.raw());
        for (GeoBone child : bone.getChildBones()) {
            register(child);
        }
    }

    @Override
    @Nullable
    public GeoBone getBone(String boneName) {
        return this.activeModel == null ? null : this.activeModel.getBone(boneName).orElse(null);
    }
}
