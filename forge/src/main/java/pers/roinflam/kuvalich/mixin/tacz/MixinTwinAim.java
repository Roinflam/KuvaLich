package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.input.AimKey;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaTwinInput;

// TaCZ 分别从鼠标事件和按住预输入进入瞄准，两条路径都只让双子史度巴让出按键。
@Mixin(value = AimKey.class, remap = false)
public abstract class MixinTwinAim {
    @Inject(method = "onAimPress", at = @At("HEAD"), cancellable = true)
    private static void kuvalich$press(InputEvent.MouseButton.Post event, CallbackInfo ci) {
        if (KuvaTwinInput.equipped(Minecraft.getInstance().player)) ci.cancel();
    }

    @Inject(method = "onAimHoldingPreInput", at = @At("HEAD"), cancellable = true)
    private static void kuvalich$hold(TickEvent.ClientTickEvent event, CallbackInfo ci) {
        if (KuvaTwinInput.equipped(Minecraft.getInstance().player)) ci.cancel();
    }
}
