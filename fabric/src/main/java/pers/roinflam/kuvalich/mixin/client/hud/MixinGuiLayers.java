package pers.roinflam.kuvalich.mixin.client.hud;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricHud;

/**
 * HUD 的三个锚点和整段 Pre / Post。1.21.1 的 Fabric API 没有 HUD 层的登记回调，{@code HudRenderCallback}
 * 只在方法末尾一处，所以直接往 {@code Gui} 构造器建的层表里插：
 * <ul>
 *     <li>最前面：层表刚建出来、原版还没往里加的时候（同 NeoForge 的 registerBelowAll，比暗角还早）。</li>
 *     <li>聊天前面：原版第二组里第 12 次 {@code add} 是聊天层（对着 1.21.1 的字节码数过，前 6 次是第一组），
 *     插在它前面（同 NeoForge 的 registerBelow(CHAT)）。</li>
 *     <li>最后面：构造器末尾（同 registerAboveAll）。</li>
 * </ul>
 * priority 1100：HEAD 上排在默认优先级的注入前面（Pre 最先发），TAIL 上排在 Fabric API 的 HudRenderCallback
 * 后面（Post 里指南把倍数换回去时别的模组已经画完）。
 */
@Mixin(value = Gui.class, priority = 1100)
public abstract class MixinGuiLayers {

    @Shadow
    @Final
    private LayeredDraw layers;

    @Inject(method = "<init>", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/Gui;layers:Lnet/minecraft/client/gui/LayeredDraw;",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void kuvalich$layersBelowAll(Minecraft minecraft, CallbackInfo ci) {
        FabricHud.addBelowAll(layers);
    }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/LayeredDraw;add(Lnet/minecraft/client/gui/LayeredDraw$Layer;)Lnet/minecraft/client/gui/LayeredDraw;",
            ordinal = 11))
    private LayeredDraw kuvalich$layersBelowChat(LayeredDraw group, LayeredDraw.Layer chat,
                                                 Operation<LayeredDraw> original) {
        FabricHud.addBelowChat(group);
        return original.call(group, chat);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kuvalich$layersAboveAll(Minecraft minecraft, CallbackInfo ci) {
        FabricHud.addAboveAll(layers);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("HEAD"), cancellable = true)
    private void kuvalich$hudStart(GuiGraphics g, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (FabricHud.renderStart((Gui) (Object) this, g, deltaTracker)) {
            ci.cancel();
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At("TAIL"))
    private void kuvalich$hudEnd(GuiGraphics g, DeltaTracker deltaTracker, CallbackInfo ci) {
        FabricHud.renderEnd(g);
    }
}
