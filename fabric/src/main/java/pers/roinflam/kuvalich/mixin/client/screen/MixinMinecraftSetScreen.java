package pers.roinflam.kuvalich.mixin.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricScreens;

// 开 / 关界面事件。要赶在原版调旧界面 removed() 之前，只能挂 HEAD
@Mixin(Minecraft.class)
public abstract class MixinMinecraftSetScreen {

    @Inject(method = "setScreen(Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("HEAD"), cancellable = true)
    private void kuvalich$setScreen(Screen screen, CallbackInfo ci) {
        if (FabricScreens.beforeSetScreen((Minecraft) (Object) this, screen)) {
            ci.cancel();
        }
    }
}
