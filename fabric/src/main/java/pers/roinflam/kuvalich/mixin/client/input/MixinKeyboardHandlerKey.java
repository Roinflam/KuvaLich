package pers.roinflam.kuvalich.mixin.client.input;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 键盘按键事件。Forge 发在 {@code keyPress} 最后一个返回之前；中途那几个提前返回（截图、全屏、界面吃掉了按键）
 * Forge 也不发，原版的最后一个返回就是 TAIL，同一位置。
 */
@Mixin(KeyboardHandler.class)
public abstract class MixinKeyboardHandlerKey {

    @Inject(method = "keyPress(JIIII)V", at = @At("TAIL"))
    private void kuvalich$afterKeyPress(long window, int key, int scanCode, int action, int modifiers,
                                        CallbackInfo ci) {
        FabricClientEvents.keyInput(key, scanCode, action);
    }
}
