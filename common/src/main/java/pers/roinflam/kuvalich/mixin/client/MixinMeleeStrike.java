package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;
import pers.roinflam.kuvalich.client.motion.MeleeStrike;

/**
 * Minecraft 声明的单击入口，Mojmap 名由 Loom 重映射。第二个注入点卡在原版发攻击包之前，
 * 冷却检查和两端各自的点击事件都已经走过；接下以后原版这次既不发攻击包也不发挥手包。
 */
@Mixin(Minecraft.class)
public abstract class MixinMeleeStrike {
    @Shadow public LocalPlayer player;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void kuvalich$keepCooldown(CallbackInfoReturnable<Boolean> cir) {
        FirstPersonMelee.onAttackKey(player);
        if (MeleeStrike.swallow(player)) cir.setReturnValue(false);
    }

    @Inject(method = "startAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"),
            cancellable = true)
    private void kuvalich$deferStrike(CallbackInfoReturnable<Boolean> cir) {
        if (MeleeStrike.defer(player)) cir.setReturnValue(false);
    }
}
