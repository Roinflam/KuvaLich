package pers.roinflam.kuvalich.mixin.client.input;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 鼠标按键处理完之后、不在界面里时的滚轮。
 * <ul>
 *     <li>按键：Forge 发在 {@code onPress} 最后一个返回之前，中途提前返回的几条路 Forge 也不发，同原版 TAIL。</li>
 *     <li>滚轮：Forge 发在 {@code onScroll} 里扣完累计滚动量之后、判旁观者之前，取消就直接返回，
 *     旁观者菜单、调飞行速度、切快捷栏都不做；原版这个方法里只有这一处 {@code isSpectator}，注在它前面。</li>
 * </ul>
 */
@Mixin(MouseHandler.class)
public abstract class MixinMouseHandlerInput {

    @Inject(method = "onPress(JIII)V", at = @At("TAIL"))
    private void kuvalich$afterPress(long window, int button, int action, int modifiers, CallbackInfo ci) {
        FabricClientEvents.mouseButtonPost(button, action);
    }

    @Inject(method = "onScroll(JDD)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"),
            cancellable = true)
    private void kuvalich$beforeScrollInGame(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (FabricClientEvents.mouseScroll()) {
            ci.cancel();
        }
    }
}
