package pers.roinflam.kuvalich.mixin.client.input;

import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 移动输入（Forge 的 MovementInputUpdateEvent）：Forge 发在 {@code aiStep} 里 {@code Input#tick} 读完按键之后，
 * 原版这个方法里只有这一处 {@code tick}，注在它返回后，改 {@code input} 的字段就改了这一 tick 的移动。
 */
@Mixin(LocalPlayer.class)
public abstract class MixinLocalPlayerMovementInput {

    @Shadow
    public Input input;

    @Inject(method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/Input;tick(ZF)V", shift = At.Shift.AFTER))
    private void kuvalich$afterInputTick(CallbackInfo ci) {
        FabricClientEvents.movementInput(input);
    }
}
