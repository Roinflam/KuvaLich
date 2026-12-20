package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.gameplay.LocalPlayerInspect;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.BrammaDraw;

@Mixin(value = LocalPlayerInspect.class, remap = false)
public abstract class MixinBrammaInspect {
    // TaCZ 在进入动作前会先播放检视音，只有正拉弓时才拦截这个入口。
    @Inject(method = "inspect()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void kuvalich$keepDraw(CallbackInfo ci) {
        if (BrammaDraw.active() && BrammaDraw.equipped(Minecraft.getInstance().player)) ci.cancel();
    }
}
