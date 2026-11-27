// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的换目标接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingChangeTargetEvent;

/**
 * 换目标（目标选择器那条路）：Mob.setTarget 第一行。Forge 把方法体换成「发事件，没取消就写 getNewTarget()」，
 * 这里取消就整个跳过、否则把参数换成事件里的新目标。大脑记忆那条路在 {@link MixinStartAttackingTarget}。
 */
@Mixin(Mob.class)
public abstract class MixinMobTarget {

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void kuvalich$changeTarget(LivingEntity ignored, CallbackInfo ci,
                                       @Local(argsOnly = true) LocalRef<LivingEntity> target) {
        LivingChangeTargetEvent event = KuvaBus.post(new LivingChangeTargetEvent((Mob) (Object) this, target.get()));
        if (event.isCanceled()) {
            ci.cancel();
            return;
        }
        target.set(event.getNewTarget());
    }
}
