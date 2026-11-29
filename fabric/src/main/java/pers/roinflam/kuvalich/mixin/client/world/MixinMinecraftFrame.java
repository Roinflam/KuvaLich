package pers.roinflam.kuvalich.mixin.client.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 每帧开头、结尾（NeoForge 的 RenderFrameEvent）：NeoForge 在 {@code runTick} 里 {@code GameRenderer#render} 前后各发一次，
 * 只在没关渲染时发，这里包住同一个调用。partialTick 取暂停时停在暂停那一刻的那个值，和 1.20.1 的 renderTickTime 一样。
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftFrame {

    @WrapOperation(method = "runTick(Z)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"))
    private void kuvalich$aroundFrame(GameRenderer renderer, DeltaTracker deltaTracker, boolean renderLevel,
                                      Operation<Void> original) {
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        FabricClientEvents.framePre(partialTick);
        original.call(renderer, deltaTracker, renderLevel);
        FabricClientEvents.framePost(partialTick);
    }
}
