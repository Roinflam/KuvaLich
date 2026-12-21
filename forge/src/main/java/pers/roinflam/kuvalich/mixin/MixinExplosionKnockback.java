package pers.roinflam.kuvalich.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.compat.tacz.KuvaBlastGuard;

// 原版方法，正常重映射写 Mojmap 名。TaCZ 两版的爆炸都在加速度前调这一步，原版爆炸也是。
@Mixin(ProtectionEnchantment.class)
public abstract class MixinExplosionKnockback {
    @Inject(method = "getExplosionKnockbackAfterDampener", at = @At("HEAD"), cancellable = true)
    private static void kuvalich$spareShooter(LivingEntity entity, double knockback, CallbackInfoReturnable<Double> cir) {
        if (KuvaBlastGuard.spared(entity)) cir.setReturnValue(0.0D);
    }

    @Inject(method = "getExplosionKnockbackAfterDampener", at = @At("RETURN"), cancellable = true)
    private static void kuvalich$fixedPush(LivingEntity entity, double knockback, CallbackInfoReturnable<Double> cir) {
        double push = KuvaBlastGuard.push(entity);
        if (push != 1.0D) cir.setReturnValue(cir.getReturnValueD() * push);
    }
}
