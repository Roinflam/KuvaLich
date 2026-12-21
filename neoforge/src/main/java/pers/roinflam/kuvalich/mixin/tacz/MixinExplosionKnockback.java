package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.util.block.ProjectileExplosion;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import pers.roinflam.kuvalich.compat.tacz.KuvaBlastGuard;

// NeoForge 运行时就是 Mojmap 名，remap = false 直接写明文。TaCZ 只在这里读爆炸击退抗性，读成 1 就不推；
// 推力正比于 1 - 抗性，要压回各枪默认击退也在这里换算。
@Mixin(value = ProjectileExplosion.class, remap = false)
public abstract class MixinExplosionKnockback {
    @Redirect(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double kuvalich$fixedPush(LivingEntity entity, Holder<Attribute> attribute) {
        if (KuvaBlastGuard.spared(entity)) return 1.0D;
        double resistance = entity.getAttributeValue(attribute);
        double push = KuvaBlastGuard.push(entity);
        return push == 1.0D ? resistance : 1.0D - (1.0D - resistance) * push;
    }
}
