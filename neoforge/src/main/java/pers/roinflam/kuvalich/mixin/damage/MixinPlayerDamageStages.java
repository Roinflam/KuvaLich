// 改写自卡利亚式附魔（CarianStyle）1.21.1 NeoForge 版的伤害三段，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.mixin.damage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.forge.damage.DamageStages;

/**
 * 玩家的三段伤害：Player 覆写了 hurt 和 actuallyHurt（后者不调 super），要在它自己的方法里发。行号是 NeoForge 21.1.265 的 Player。
 * <ul>
 *   <li>攻击段：Player.hurt 开头（889 行），在无敌、创造、已死判断和按难度缩放之前，同 1.20.1 的 onPlayerAttack。</li>
 *   <li>受伤段：Player.actuallyHurt 开头（989 行）。</li>
 *   <li>伤害段：Player.actuallyHurt 里 setAbsorptionAmount 之后（996 行），字节码里调用的所有者是 Player。</li>
 * </ul>
 * 客户端的 LocalPlayer.hurt 不调 super，攻击段发不到；本模组的攻击段监听都先判了客户端，不补。
 */
@Mixin(Player.class)
public abstract class MixinPlayerDamageStages extends LivingEntity {

    protected MixinPlayerDamageStages(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void kuvalich$attackStage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (DamageStages.attack(this, source, amount)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void kuvalich$hurtStage(DamageSource source, float amount, CallbackInfo ci) {
        if (DamageStages.hurt(this, source, this.damageContainers)) {
            ci.cancel();
        }
    }

    @Inject(method = "actuallyHurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;setAbsorptionAmount(F)V",
                    shift = At.Shift.AFTER))
    private void kuvalich$damageStage(DamageSource source, float amount, CallbackInfo ci) {
        DamageStages.damage(this, source, this.damageContainers);
    }
}
