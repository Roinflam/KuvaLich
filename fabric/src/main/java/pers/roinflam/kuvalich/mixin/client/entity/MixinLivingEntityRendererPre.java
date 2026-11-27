package pers.roinflam.kuvalich.mixin.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 生物渲染前事件。Forge 发在 {@code LivingEntityRenderer#render} 第一句，取消就整个返回、渲染后事件也不发，这里同样注 HEAD。
 * 方法按泛型擦除后的描述符写，避开参数是 {@code Entity} 的桥方法。
 */
@Mixin(LivingEntityRenderer.class)
public abstract class MixinLivingEntityRendererPre {

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void kuvalich$renderPre(LivingEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                                    MultiBufferSource bufferSource, int packedLight, CallbackInfo ci) {
        if (FabricClientEvents.renderLivingPre(entity, (LivingEntityRenderer<?, ?>) (Object) this, partialTick,
                poseStack, bufferSource, packedLight)) {
            ci.cancel();
        }
    }
}
