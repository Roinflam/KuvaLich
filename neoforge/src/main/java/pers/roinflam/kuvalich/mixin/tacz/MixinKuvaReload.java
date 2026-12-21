package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.gameplay.LocalPlayerReload;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaReload;

@Mixin(value = LocalPlayerReload.class, remap = false)
public abstract class MixinKuvaReload {
    @Shadow @Final private LocalPlayer player;

    // TaCZ 的本地事件发生在状态锁之后。按键和手柄都要在上锁前暂存这一次输入。
    @Inject(method = "reload()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void kuvalich$defer(CallbackInfo ci) {
        if (KuvaReload.defer(player)) ci.cancel();
    }
}
