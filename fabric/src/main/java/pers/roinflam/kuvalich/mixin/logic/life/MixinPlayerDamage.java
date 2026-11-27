// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的伤害三段，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.world.damagesource.DamageSource;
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
 * 玩家的伤害三段。{@code Player.actuallyHurt} 不调 super，槽位和 {@link MixinLivingEntityDamage} 一样。
 * {@code ServerPlayer.hurt} 先做出生保护 / PVP 检查再调 super，不另挂。攻击蓄力的处理不在这个类里。
 */
@Mixin(Player.class)
public abstract class MixinPlayerDamage {

    // 创造 / 已死 / 难度缩放之前，同 Forge onPlayerAttack
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void kuvalich$attackStage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (KuvaBus.post(new LivingIncomingDamageEvent((Player) (Object) this, source, amount)).isCanceled()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void kuvalich$hurtStage(DamageSource source, float ignored, CallbackInfo ci,
                                    @Local(argsOnly = true) LocalFloatRef amount) {
        Player self = (Player) (Object) this;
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

    // 同 MixinLivingEntityDamage 的伤害段：槽 4 存完（偏移 51）时护盾已扣
    @ModifyVariable(method = "actuallyHurt", at = @At("STORE"), ordinal = 2)
    private float kuvalich$damageStage(float absorbed,
                                       @Local(argsOnly = true) DamageSource source,
                                       @Local(argsOnly = true) LocalFloatRef amount) {
        Player self = (Player) (Object) this;
        LivingDamageEvent.Pre event = KuvaBus.post(new LivingDamageEvent.Pre(self, source, amount.get()));
        float result = event.isCanceled() ? 0.0F : event.getAmount();
        amount.set(result);
        if (!self.level().isClientSide()) {
            DamageDisplayTracker.onFinalDamage(self, source, result);
        }
        return absorbed;
    }
}
