package pers.roinflam.kuvalich.mixin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;

@Mixin(EntityPlayer.class)
public abstract class MixinKuvaSweepParticles {
    // 原版 spawnSweepParticles 只发白弧，伤害和声音由 attackTargetEntityWithCurrentItem 处理。MCP 名，由 Mixin 重映射。
    @Inject(method = "spawnSweepParticles()V", at = @At("HEAD"), cancellable = true)
    private void kuvalich$replaceSweep(CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinKuvaSweepParticles.replaceSweep");
        }
        if ((Object) this instanceof EntityPlayerMP player && WeaponCombatHandler.hasWeaponHitEffect(player)) {
            ci.cancel();
        }
    }
}
