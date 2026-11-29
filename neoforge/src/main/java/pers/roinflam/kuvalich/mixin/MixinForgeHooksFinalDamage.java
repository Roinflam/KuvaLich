package pers.roinflam.kuvalich.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.module.weapon.DamageDisplayTracker;

/**
 * 伤害数字取实际扣的血。
 * <p>
 * 注在被调方法本身而不是 actuallyHurt 里的调用点：混合端改写 actuallyHurt 时调用点可能变成走不到的死代码，
 * 被调方法哪条路都汇到这里；也不和别的模组抢同一处调用。
 * </p>
 * <p>
 * onLivingDamagePost 在 setHealth 之后无条件发（扣 0 也发），容器里的 newDamage 就是扣血量，吸收已经扣完，
 * 护盾吃掉的部分照旧由 {@link DamageDisplayTracker} 按吸收差补回。受伤段取消时 actuallyHurt 整段跳过，这里也不发，同 1.20.1。
 * 只读不改。
 * </p>
 */
@Mixin(value = CommonHooks.class, remap = false)
public class MixinForgeHooksFinalDamage {

    @Inject(method = "onLivingDamagePost", at = @At("HEAD"), require = 1)
    private static void kuvalich$captureFinalDamage(LivingEntity entity, DamageContainer container, CallbackInfo ci) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        DamageDisplayTracker.onFinalDamage(entity, container.getSource(), container.getNewDamage());
    }
}
