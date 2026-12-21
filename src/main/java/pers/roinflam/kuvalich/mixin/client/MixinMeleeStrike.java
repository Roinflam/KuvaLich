package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;
import pers.roinflam.kuvalich.client.motion.MeleeStrike;
import pers.roinflam.kuvalich.forge.MixinProbe;

/**
 * 左键单击入口，目标是原版方法，写 MCP 名，由映射表换成 SRG 名。第二个注入点卡在原版发攻击包之前，
 * 冷却检查已经走过；接下后原版这次既不发攻击包也不挥手。
 * <p>
 * 放在可以落空的那份配置里：没挂上时第一人称近战的伤害不跟着动作走，点击当场结算。
 * </p>
 */
@Mixin(Minecraft.class)
public abstract class MixinMeleeStrike {

    @Inject(method = "clickMouse", at = @At("HEAD"), cancellable = true, require = 0)
    private void kuvalich$keepCooldown(CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinMeleeStrike.keepCooldown");
        }
        FirstPersonMelee.onAttackKey(Minecraft.getMinecraft().player);
        if (MeleeStrike.swallow(Minecraft.getMinecraft().player)) {
            ci.cancel();
        }
    }

    @Inject(method = "clickMouse", require = 0, cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/PlayerControllerMP;attackEntity(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;)V"))
    private void kuvalich$deferStrike(CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinMeleeStrike.deferStrike");
        }
        if (MeleeStrike.defer(Minecraft.getMinecraft().player)) {
            ci.cancel();
        }
    }
}
