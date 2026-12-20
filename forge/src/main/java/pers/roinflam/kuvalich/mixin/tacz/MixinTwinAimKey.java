package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.input.AimKey;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaTwinInput;

// TaCZ 1.2.0 起瞄准键走统一的按键表，返回 false 表示没处理。只在有这个签名时由 TaczMixinPlugin 加载。
@Mixin(value = AimKey.class, remap = false)
public abstract class MixinTwinAimKey {
    @Inject(method = "onAimPress()Z", at = @At("HEAD"), cancellable = true)
    private static void kuvalich$press(CallbackInfoReturnable<Boolean> cir) {
        if (KuvaTwinInput.equipped(Minecraft.getInstance().player)) cir.setReturnValue(false);
    }
}
