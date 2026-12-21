package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.particle.AmmoParticleSpawner;
import com.tacz.guns.client.resource.pojo.display.ammo.AmmoParticle;
import com.tacz.guns.entity.EntityKineticBullet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaShellFx;
import pers.roinflam.kuvalich.compat.tacz.client.SobekDisplay;

@Mixin(value = AmmoParticleSpawner.class, remap = false)
public abstract class MixinShellParticle {
    @Inject(method = "spawnParticle", at = @At("HEAD"), cancellable = true)
    private static void kuvalich$firstSparks(EntityKineticBullet bullet, AmmoParticle style, CallbackInfo ci) {
        if (SobekDisplay.sparks(bullet, style)) ci.cancel();
    }

    // 六把爆炸武器共用一种弹药，弹药显示里那串原版火焰粒子按枪去不掉。它们的弹体另有余迹，这里只拦它们的。
    @Inject(method = "addParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kuvalich$ownTrail(EntityKineticBullet bullet, CallbackInfo ci) {
        if (KuvaShellFx.tracked(bullet)) ci.cancel();
    }
}
