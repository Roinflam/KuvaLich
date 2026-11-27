// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的伤害三段，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.event.LivingIncomingDamageEvent;
import pers.roinflam.kuvalich.module.weapon.DamageDisplayTracker;

/**
 * 非玩家生物的伤害三段，位置和 Forge 1.20.1 的 LivingAttack / LivingHurt / LivingDamage 一一对应；玩家的在 {@link MixinPlayerDamage}。
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityDamage {

    // 玩家跳过：Player.hurt 开头另发一次，Forge 的 onLivingAttack 同样跳过玩家
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void kuvalich$attackStage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Player) {
            return;
        }
        if (KuvaBus.post(new LivingIncomingDamageEvent(self, source, amount)).isCanceled()) {
            cir.setReturnValue(false);
        }
    }

    /*
     * 挂 HEAD 自己判一次 isInvulnerableTo，和 Forge onLivingHurt 的位置等价。不能挂在 getDamageAfterArmorAbsorb
     * 调用上：参数那时已经压栈，改了不生效。取消或改到 0 以下时 hurt 照样返回 true，只少了扣血，同 Forge。
     */
    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void kuvalich$hurtStage(DamageSource source, float ignored, CallbackInfo ci,
                                    @Local(argsOnly = true) LocalFloatRef amount) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.isInvulnerableTo(source)) {
            return;
        }
        LivingHurtEvent event = KuvaBus.post(new LivingHurtEvent(self, source, amount.get()));
        if (event.isCanceled() || event.getAmount() <= 0.0F) {
            ci.cancel();
            return;
        }
        amount.set(event.getAmount());
    }

    /*
     * 伤害段：float 局部第三个（槽 4，被吸收量，偏移 51）存完时护盾已扣，只剩扣血，改槽 2 的伤害值。处理器原样返回槽 4。
     * 取消 = 0，原版 if (amount != 0) 自然跳过扣血。全被护盾吃掉时这里照样走到，伤害数字的护盾部分靠它。
     * 最终数字在发完事件后就记，别的模组之后再改伤害的，数字显示改之前的值。
     */
    @ModifyVariable(method = "actuallyHurt", at = @At("STORE"), ordinal = 2)
    private float kuvalich$damageStage(float absorbed,
                                       @Local(argsOnly = true) DamageSource source,
                                       @Local(argsOnly = true) LocalFloatRef amount) {
        LivingEntity self = (LivingEntity) (Object) this;
        LivingDamageEvent.Pre event = KuvaBus.post(new LivingDamageEvent.Pre(self, source, amount.get()));
        float result = event.isCanceled() ? 0.0F : event.getAmount();
        amount.set(result);
        if (!self.level().isClientSide()) {
            DamageDisplayTracker.onFinalDamage(self, source, result);
        }
        return absorbed;
    }
}
