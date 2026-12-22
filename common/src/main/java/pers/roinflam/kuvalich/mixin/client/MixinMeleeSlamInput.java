package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.client.motion.MeleeSlamInput;

/** Minecraft 声明的单击和持续挖掘入口，Mojmap 名由 Loom 重映射。Better Combat 在同一处开头接管左键，下坠要先判。 */
@Mixin(value = Minecraft.class, priority = 900)
public abstract class MixinMeleeSlamInput {
    @Shadow public LocalPlayer player;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void kuvalich$plunge(CallbackInfoReturnable<Boolean> cir) {
        if (MeleeSlamInput.request(player)) cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void kuvalich$holdAttack(boolean held, CallbackInfo ci) {
        if (MeleeSlamInput.blockDigging(player, held)) ci.cancel();
    }
}
