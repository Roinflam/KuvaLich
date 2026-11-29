// 改写自卡利亚式附魔（CarianStyle）1.21.1 NeoForge 版的伤害三段，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.damage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.forge.damage.DamageStages;

import java.util.Stack;

/**
 * LivingEntity 的三段伤害（玩家另见 {@link MixinPlayerDamageStages}）。行号是 NeoForge 21.1.265 的 LivingEntity。
 * <ul>
 *   <li>攻击段：hurt 开头（1114 行），isInvulnerableTo 之前。玩家跳过，在 Player.hurt 开头另发，
 *       1.20.1 Forge 的 onLivingAttack 同样跳过玩家。</li>
 *   <li>受伤段：actuallyHurt 开头（1739 行）。取消用 ci.cancel()：1.20.1 取消后什么都不往下走，
 *       别的模组注在 actuallyHurt 返回处的注入照样跳过，比「设 0 继续跑」更接近。</li>
 *   <li>伤害段：actuallyHurt 里 setAbsorptionAmount 之后（1746 行）。不挂在 NeoForge 的 ABSORPTION 减免里：
 *       那时吸收还没扣，监听改的吸收值会被下一行再扣一次。</li>
 * </ul>
 * damageContainers 是 NeoForge 补进 LivingEntity 的 protected 字段（264 行）。
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityDamageStages {

    @Shadow
    protected Stack<DamageContainer> damageContainers;

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void kuvalich$attackStage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player) {
            return;
        }
        if (DamageStages.attack((LivingEntity) (Object) this, source, amount)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void kuvalich$hurtStage(DamageSource source, float amount, CallbackInfo ci) {
        if (DamageStages.hurt((LivingEntity) (Object) this, source, this.damageContainers)) {
            ci.cancel();
        }
    }

    @Inject(method = "actuallyHurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;setAbsorptionAmount(F)V",
                    shift = At.Shift.AFTER))
    private void kuvalich$damageStage(DamageSource source, float amount, CallbackInfo ci) {
        DamageStages.damage((LivingEntity) (Object) this, source, this.damageContainers);
    }
}
