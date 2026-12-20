package pers.roinflam.kuvalich.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;

@Mixin(Player.class)
public abstract class MixinKuvaSweepParticles {

    // 1.20.1 原版 sweepAttack 只发白弧，伤害和声音由 attack 处理。Mojmap 名由加载器重映射。
    @Inject(method = "sweepAttack()V", at = @At("HEAD"), cancellable = true)
    private void kuvalich$replaceSweep(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && WeaponCombatHandler.hasWeaponHitEffect(player)) {
            ci.cancel();
        }
    }
}
