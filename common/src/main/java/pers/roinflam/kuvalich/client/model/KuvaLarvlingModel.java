package pers.roinflam.kuvalich.client.model;

import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.mercy.MercyAnimNames;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.core.animation.AnimationState;

/**
 * 赤毒幼体与奴仆共用骨骼名，幼体的双手没有胸前装备，待机、起势和收招单独制作。
 *
 * <p>走、跑、待机、出手取 {@code kuva_larvling.animation.json}；倒地、处决取 {@code kuva_mercy.animation.json} 里
 * {@code mercy.} 开头的片段，走的是奴仆那几套（幼体在处决流程里就是奴仆）。</p>
 */
public class KuvaLarvlingModel extends KuvaArmourModel<KuvaLarvlingEntity> {

    private final KuvaPoseLayer.Additive poseAdded = new KuvaPoseLayer.Additive();

    @Override
    @Nullable
    public Animation getAnimation(KuvaLarvlingEntity animatable, String name) {
        if (name.startsWith(MercyAnimNames.PREFIX)) {
            return KuvaMasterModel.mercyAnimation(animatable, name);
        }
        return super.getAnimation(animatable, name);
    }

    @Override
    public void setCustomAnimations(KuvaLarvlingEntity animatable, long instanceId, AnimationState<KuvaLarvlingEntity> state) {
        super.setCustomAnimations(animatable, instanceId, state);
        KuvaPoseLayer.apply(this, animatable, state, false, this.poseAdded);
    }
}
