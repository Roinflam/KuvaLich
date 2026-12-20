package pers.roinflam.kuvalich.mixin.tacz;

import com.tacz.guns.client.gameplay.LocalPlayerSprint;
import com.tacz.guns.client.input.ShootKey;
import com.tacz.guns.util.InputExtraCheck;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.compat.tacz.client.BrammaDraw;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaTwinInput;

@Mixin(value = ShootKey.class, remap = false)
public abstract class MixinBrammaInput {
    // TaCZ 同时轮询按键和处理按下事件。这里的方法都由 TaCZ 声明，保留原名。
    // 1.2.0 起没有 semiShoot / semiShootController，手柄只经 shootControllerTick 记下按键状态，由 autoShoot 统一处理。
    private static boolean kuvalich$pad;

    @Inject(method = "autoShoot", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kuvalich$poll(TickEvent.ClientTickEvent event, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (KuvaTwinInput.tick(player)) {
            ci.cancel();
            return;
        }
        if (!BrammaDraw.equipped(player)) return;
        ci.cancel();
        if (event.phase == TickEvent.Phase.END) {
            BrammaDraw.poll(player, InputExtraCheck.isInGame(), ShootKey.SHOOT_KEY.isDown() || kuvalich$pad);
        }
        LocalPlayerSprint.stopSprint = BrammaDraw.active();
    }

    @Inject(method = "semiShoot", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kuvalich$mouse(InputEvent.MouseButton.Post event, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (KuvaTwinInput.mouse(player, event)) {
            ci.cancel();
            return;
        }
        if (!BrammaDraw.equipped(player) || !ShootKey.SHOOT_KEY.matchesMouse(event.getButton())) return;
        ci.cancel();
        BrammaDraw.poll(player, InputExtraCheck.isInGame(), event.getAction() != GLFW.GLFW_RELEASE);
    }

    @Inject(method = "semiShootController", at = @At("HEAD"), cancellable = true, require = 0)
    private static void kuvalich$controller(boolean down, CallbackInfoReturnable<Boolean> cir) {
        var player = Minecraft.getInstance().player;
        if (BrammaDraw.equipped(player)) {
            cir.setReturnValue(BrammaDraw.controller(player, InputExtraCheck.isInGame(), down));
        }
    }

    @Inject(method = "shootControllerTick", at = @At("HEAD"), require = 0)
    private static void kuvalich$padTick(boolean down, CallbackInfoReturnable<Boolean> cir) {
        kuvalich$pad = down;
    }
}
