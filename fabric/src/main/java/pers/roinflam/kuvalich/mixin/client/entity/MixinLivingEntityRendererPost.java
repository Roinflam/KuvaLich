// 改写自 CarianStyle（Roinflam，CC BY-NC-SA 4.0）的同名 mixin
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
 * 生物渲染后事件。Forge 在 {@code LivingEntityRenderer#render} 的最后一句发，原版方法只有一个返回，TAIL 就是同一位置。
 * 玩家经 {@code PlayerRenderer} 调父类也会到这里；玩家渲染前被取消时父类不会被调，这里也就不发，和 Forge 一样。
 * 方法按泛型擦除后的描述符写，避开参数是 {@code Entity} 的桥方法。
 */
@Mixin(LivingEntityRenderer.class)
public abstract class MixinLivingEntityRendererPost {

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("TAIL"))
    private void kuvalich$renderPost(LivingEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                                     MultiBufferSource bufferSource, int packedLight, CallbackInfo ci) {
        FabricClientEvents.renderLivingPost(entity, (LivingEntityRenderer<?, ?>) (Object) this, partialTick,
                poseStack, bufferSource, packedLight);
    }
}
