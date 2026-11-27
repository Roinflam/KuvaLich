package pers.roinflam.kuvalich.mixin.client.hud;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.objectweb.asm.Opcodes;
import pers.roinflam.kuvalich.fabric.event.client.FabricHud;

/**
 * HUD 的三个锚点和整段 Pre / Post。不用 HudRenderCallback：它只有方法末尾一处。
 * <p>
 * priority 1100：HEAD 上排在默认优先级的注入前面（Pre 最先发），TAIL 上排在 Fabric API 的 HudRenderCallback
 * 后面（最上层压住别的模组的 HUD，Post 里指南把倍数换回去时别的模组已经画完）。
 * </p>
 */
@Mixin(value = Gui.class, priority = 1100)
public abstract class MixinGuiLayers {

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;F)V", at = @At("HEAD"), cancellable = true)
    private void kuvalich$hudStart(GuiGraphics g, float partialTick, CallbackInfo ci) {
        if (FabricHud.renderStart((Gui) (Object) this, g, partialTick)) {
            ci.cancel();
        }
    }

    // Forge 的 registerBelowAll 插在整张层表最前面，比暗角还早；暗角只在高画质下画，不能挂 renderVignette
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;F)V", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;screenHeight:I",
            opcode = Opcodes.PUTFIELD, ordinal = 0, shift = At.Shift.AFTER))
    private void kuvalich$hudBelowAll(GuiGraphics g, float partialTick, CallbackInfo ci) {
        FabricHud.renderBelowAll(g);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;F)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent;render(Lnet/minecraft/client/gui/GuiGraphics;III)V"))
    private void kuvalich$hudBelowChat(GuiGraphics g, float partialTick, CallbackInfo ci) {
        FabricHud.renderBelowChat(g);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;F)V", at = @At("TAIL"))
    private void kuvalich$hudAboveAll(GuiGraphics g, float partialTick, CallbackInfo ci) {
        FabricHud.renderAboveAll(g);
    }
}
