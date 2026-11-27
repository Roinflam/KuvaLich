// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的生物事件接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.logic.life;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityTickEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.LivingHealEvent;

/** {@code LivingEntity} 上的 tick、死亡、治疗，三处 Forge 都发在方法第一行。两端都发，同 Forge。 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityLife {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void kuvalich$livingTick(CallbackInfo ci) {
        if (KuvaBus.post(new EntityTickEvent.Pre((LivingEntity) (Object) this)).isCanceled()) {
            ci.cancel();
        }
    }

    /*
     * 看五档全跑完之后的取消状态：处决收尾在最低档把前面的取消撤掉（receiveCanceled），这时要照常死。
     * 玩家不跳过：Player.die 先发再调 super，客户端玩家会发两次，同 Forge；ServerPlayer.die 不调 super。
     */
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void kuvalich$livingDeath(DamageSource source, CallbackInfo ci) {
        if (KuvaBus.post(new LivingDeathEvent((LivingEntity) (Object) this, source)).isCanceled()) {
            ci.cancel();
        }
    }

    // 原版没有 <= 0 的判断，照 Forge 补上
    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void kuvalich$livingHeal(float ignored, CallbackInfo ci, @Local(argsOnly = true) LocalFloatRef amount) {
        LivingHealEvent event = KuvaBus.post(new LivingHealEvent((LivingEntity) (Object) this, amount.get()));
        float result = event.isCanceled() ? 0.0F : event.getAmount();
        amount.set(result);
        if (result <= 0.0F) {
            ci.cancel();
        }
    }
}
