package pers.roinflam.kuvalich.mixin.client;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pers.roinflam.kuvalich.client.fx.ElementTint;
import pers.roinflam.kuvalich.client.fx.TintedBuffers;

/**
 * 中了元素的原版生物整只染色（玄骸和奴仆走 GeckoLib，在自己的渲染器里取色）。
 *
 * <p>注在第一个 {@code pushPose}，渲染前事件已经发完，别的模组在那里画的东西不会跟着变色。</p>
 */
@Mixin(LivingEntityRenderer.class)
public abstract class MixinLivingEntityTint {

    @ModifyVariable(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0), argsOnly = true)
    private MultiBufferSource kuvalich$tint(MultiBufferSource buffers, LivingEntity entity) {
        int rgb = ElementTint.tintRgb(entity);
        return rgb < 0 ? buffers : new TintedBuffers(buffers, rgb);
    }
}
