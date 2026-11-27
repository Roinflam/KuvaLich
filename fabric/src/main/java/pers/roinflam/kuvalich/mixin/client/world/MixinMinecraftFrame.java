package pers.roinflam.kuvalich.mixin.client.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 每帧开头、结尾（Forge 的 RenderTickEvent）：Forge 在 {@code runTick} 里 {@code GameRenderer#render} 前后各发一次，
 * 只在没关渲染时发，这里包住同一个调用。partialTick 取这次调用的参数（暂停时是暂停那一刻的值），和 Forge 传的一样。
 */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftFrame {

    @WrapOperation(method = "runTick(Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(FJZ)V"))
    private void kuvalich$aroundFrame(GameRenderer renderer, float partialTick, long nanoTime, boolean renderLevel,
                                      Operation<Void> original) {
        FabricClientEvents.framePre(partialTick);
        original.call(renderer, partialTick, nanoTime, renderLevel);
        FabricClientEvents.framePost(partialTick);
    }
}
