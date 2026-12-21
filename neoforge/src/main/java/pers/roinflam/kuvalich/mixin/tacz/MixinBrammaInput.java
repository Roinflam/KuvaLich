package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.gameplay.LocalPlayerSprint;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.util.InputExtraCheck;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.compat.tacz.client.BrammaDraw;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaTwinInput;

@Mixin(value = ShootKey.class, remap = false)
public abstract class MixinBrammaInput {
    // 这一版 TaCZ 的单发、连发都在 autoShoot 里处理，手柄只经 shootControllerTick 记下按键状态。
    private static boolean kuvalich$pad;

    @Inject(method = "autoShoot", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kuvalich$poll(ClientTickEvent.Post event, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (KuvaTwinInput.tick(player)) {
            ci.cancel();
            return;
        }
        if (!BrammaDraw.equipped(player)) return;
        ci.cancel();
        BrammaDraw.poll(player, InputExtraCheck.isInGame(), ShootKey.SHOOT_KEY.isDown() || kuvalich$pad);
        LocalPlayerSprint.stopSprint = BrammaDraw.active();
    }

    @Inject(method = "shootControllerTick", at = @At("HEAD"), require = 0)
    private static void kuvalich$padTick(boolean down, CallbackInfoReturnable<Boolean> cir) {
        kuvalich$pad = down;
    }
}
