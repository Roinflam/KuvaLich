package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.client.motion.MeleeSlamInput;
import pers.roinflam.kuvalich.forge.MixinProbe;

/**
 * 左键单击和按住挖掘两个入口，目标是原版方法，写 MCP 名，由映射表换成 SRG 名。
 * 空中点一下改成下坠重击，并在按住期间不让原版接着挖方块。
 * <p>
 * 放在可以落空的那份配置里：没挂上时空中点击照常普攻，下坠重击发不出去。
 * </p>
 */
@Mixin(Minecraft.class)
public abstract class MixinMeleeSlamInput {

    @Inject(method = "clickMouse", at = @At("HEAD"), cancellable = true, require = 0)
    private void kuvalich$plunge(CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinMeleeSlamInput.plunge");
        }
        if (MeleeSlamInput.request(Minecraft.getMinecraft().player)) {
            ci.cancel();
        }
    }

    @Inject(method = "sendClickBlockToController", at = @At("HEAD"), cancellable = true, require = 0)
    private void kuvalich$holdAttack(boolean leftClick, CallbackInfo ci) {
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinMeleeSlamInput.holdAttack");
        }
        if (MeleeSlamInput.blockDigging(Minecraft.getMinecraft().player, leftClick)) {
            ci.cancel();
        }
    }
}
