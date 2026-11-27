// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的换目标接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingChangeTargetEvent;

/**
 * 换目标（大脑记忆那条路）：StartAttacking 选好目标、canAttack 通过后、写 ATTACK_TARGET 之前（lambda 偏移 61），
 * 取消 = 这次不开打（返回 false），同 Forge 在这里的补丁。Forge 还会改写成事件里的新目标，
 * 本模组的监听只取消、不换目标，这里没做。
 * <p>
 * lambda 名：Mojmap 不给 lambda 起名，开发环境和正式环境都是中间名 method_47123。
 * 这个 lambda 里 LivingEntity 类型的局部只有选中的目标（槽 9），Mob 是参数（槽 5）。
 * </p>
 */
@Mixin(StartAttacking.class)
public abstract class MixinStartAttackingTarget {

    @Inject(method = "method_47123",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/behavior/declarative/MemoryAccessor;set(Ljava/lang/Object;)V"),
            cancellable = true)
    private static void kuvalich$changeTarget(CallbackInfoReturnable<Boolean> cir,
                                              @Local(argsOnly = true) Mob mob,
                                              @Local LivingEntity target) {
        if (KuvaBus.post(new LivingChangeTargetEvent(mob, target)).isCanceled()) {
            cir.setReturnValue(false);
        }
    }
}
