// 改写自 CarianStyle（Roinflam，CC BY-NC-SA 4.0）的同名 mixin
package pers.roinflam.kuvalich.mixin.client.entity;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 第一人称手部渲染事件。Forge 在 {@code renderHandsWithItems} 里主手、副手各自调 {@code renderArmWithItem} 之前各发一次，
 * 取消就跳过那只手；原版这个方法里也正好是这两处调用。这里包住它们，取消返回 false、那次调用不执行。
 * 视角晃动的两次 {@code mulPose} 都在这两处之前，姿态栈、缓冲、光照直接取被包调用的参数，和 Forge 传进事件的是同一批值。
 */
@Mixin(ItemInHandRenderer.class)
public abstract class MixinItemInHandRendererHands {

    @WrapWithCondition(method = "renderHandsWithItems",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private boolean kuvalich$renderHand(ItemInHandRenderer self, AbstractClientPlayer player, float partialTick,
                                        float pitch, InteractionHand hand, float swingProgress, ItemStack stack,
                                        float equippedProgress, PoseStack poseStack,
                                        MultiBufferSource bufferSource, int packedLight) {
        return FabricClientEvents.renderHand(hand, poseStack, bufferSource, packedLight);
    }
}
