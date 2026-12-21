package pers.roinflam.kuvalich.client.model;

import javax.annotation.Nullable;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.mercy.MercyAnimNames;
import pers.roinflam.kuvalich.mercy.MercyState;
import software.bernie.geckolib3.core.builder.Animation;
import pers.roinflam.kuvalich.mc112.geo.AnimationState;
import pers.roinflam.kuvalich.mc112.geo.CoreGeoBone;

/**
 * 赤毒奴仆模型（GeckoLib 4.x版本）
 * Kuva Slave Model (GeckoLib 4.x version)
 *
 * <p>倒地 / 处决的片段和玄骸的放在同一个 {@code kuva_mercy.animation.json} 里，名字以 {@code mercy.} 开头的从那里取。
 * 走、跑、待机、起势、出手用自己的 {@code kuva_slave.animation.json}（片段名和玄骸的一样，动作轻、快、发抖）。</p>
 */
public class KuvaSlaveModel extends KuvaArmourModel<KuvaSlaveEntity> {

    private final KuvaPoseLayer.Additive poseAdded = new KuvaPoseLayer.Additive();

    @Override
    @Nullable
    public Animation getAnimation(KuvaSlaveEntity animatable, String name) {
        if (name.startsWith(MercyAnimNames.PREFIX)) {
            return KuvaMasterModel.mercyAnimation(animatable, name);
        }
        return super.getAnimation(animatable, name);
    }

    @Override
    public void setCustomAnimations(KuvaSlaveEntity animatable, long instanceId, AnimationState<KuvaSlaveEntity> state) {
        super.setCustomAnimations(animatable, instanceId, state);
        KuvaPoseLayer.apply(this, animatable, state, false, this.poseAdded);
        CoreGeoBone kit = getAnimationProcessor().getBone("fieldKit");
        if (kit != null) {
            // 倒地后腾出双手撑地。模型在不同实体间共享，每次绘制都写回可见性。
            kit.setHidden(animatable.getMercyState() != MercyState.NONE || animatable.getHealth() <= 0.0F);
        }
    }
}
