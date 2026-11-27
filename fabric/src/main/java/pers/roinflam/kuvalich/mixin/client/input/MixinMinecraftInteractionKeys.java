package pers.roinflam.kuvalich.mixin.client.input;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.bus.event.client.InputEvent;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 攻击、使用、选取方块三个键触发、原版动手之前（Forge 的 InteractionKeyMappingTriggered）。四处位置都对着 Forge 核过：
 * <ul>
 *     <li>{@code startAttack}：前面几条提前返回之后、按准星类型分支之前，原版那里第一次 {@code HitResult#getType}。</li>
 *     <li>{@code continueAttack}（按住攻击挖方块）：判完方块不是空气之后，原版那里第一次 {@code BlockHitResult#getDirection}。</li>
 *     <li>{@code startUseItem}：每只手一次，取手上物品之前。</li>
 *     <li>{@code pickBlock}：判完准星不是空之后，原版那里第一次 {@code getAbilities}。</li>
 * </ul>
 * 取消时照 Forge：要挥手就挥（挖方块那条还出碎屑），然后整个返回。没取消时 Forge 还能单独关掉挥手，
 * 这里不做：本模组的监听只会取消和关挥手一起用。
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftInteractionKeys {

    @Inject(method = "startAttack()Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/HitResult;getType()Lnet/minecraft/world/phys/HitResult$Type;",
                    ordinal = 0),
            cancellable = true)
    private void kuvalich$beforeAttack(CallbackInfoReturnable<Boolean> cir) {
        InputEvent.InteractionKeyMappingTriggered e = FabricClientEvents.interactionKey();
        if (e != null && e.isCanceled()) {
            if (e.shouldSwingHand()) {
                kuvalich$self().player.swing(InteractionHand.MAIN_HAND);
            }
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack(Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/BlockHitResult;getDirection()Lnet/minecraft/core/Direction;",
                    ordinal = 0),
            cancellable = true)
    private void kuvalich$beforeContinueAttack(boolean leftClick, CallbackInfo ci) {
        InputEvent.InteractionKeyMappingTriggered e = FabricClientEvents.interactionKey();
        if (e != null && e.isCanceled()) {
            if (e.shouldSwingHand() && kuvalich$self().hitResult instanceof BlockHitResult hit) {
                BlockPos pos = hit.getBlockPos();
                Direction side = hit.getDirection();
                kuvalich$self().particleEngine.crack(pos, side);
                kuvalich$self().player.swing(InteractionHand.MAIN_HAND);
            }
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;",
                    ordinal = 0),
            cancellable = true)
    private void kuvalich$beforeUseItem(CallbackInfo ci, @Local InteractionHand hand) {
        InputEvent.InteractionKeyMappingTriggered e = FabricClientEvents.interactionKey();
        if (e != null && e.isCanceled()) {
            if (e.shouldSwingHand()) {
                kuvalich$self().player.swing(hand);
            }
            ci.cancel();
        }
    }

    @Inject(method = "pickBlock()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAbilities()Lnet/minecraft/world/entity/player/Abilities;",
                    ordinal = 0),
            cancellable = true)
    private void kuvalich$beforePickBlock(CallbackInfo ci) {
        InputEvent.InteractionKeyMappingTriggered e = FabricClientEvents.interactionKey();
        if (e != null && e.isCanceled()) {
            ci.cancel();
        }
    }

    @Unique
    private Minecraft kuvalich$self() {
        return (Minecraft) (Object) this;
    }
}
