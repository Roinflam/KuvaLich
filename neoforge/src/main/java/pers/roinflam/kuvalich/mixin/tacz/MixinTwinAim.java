package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.input.AimKey;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaTwinInput;

// TaCZ 分别从按键和按住预输入进入瞄准，两条路径都只让双子史度巴让出按键；按键那条在 MixinTwinAimKey。
@Mixin(value = AimKey.class, remap = false)
public abstract class MixinTwinAim {
    @Inject(method = "onAimHoldingPreInput", at = @At("HEAD"), cancellable = true)
    private static void kuvalich$hold(ClientTickEvent.Post event, CallbackInfo ci) {
        if (KuvaTwinInput.equipped(Minecraft.getInstance().player)) ci.cancel();
    }
}
