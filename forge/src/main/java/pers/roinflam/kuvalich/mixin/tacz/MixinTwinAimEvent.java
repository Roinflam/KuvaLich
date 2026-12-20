package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.input.AimKey;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaTwinInput;

// TaCZ 1.1.7：瞄准键直接挂在鼠标事件上。只在有这个签名时由 TaczMixinPlugin 加载。
@Mixin(value = AimKey.class, remap = false)
public abstract class MixinTwinAimEvent {
    @Inject(method = "onAimPress(Lnet/minecraftforge/client/event/InputEvent$MouseButton$Post;)V", at = @At("HEAD"), cancellable = true)
    private static void kuvalich$press(InputEvent.MouseButton.Post event, CallbackInfo ci) {
        if (KuvaTwinInput.equipped(Minecraft.getInstance().player)) ci.cancel();
    }
}
