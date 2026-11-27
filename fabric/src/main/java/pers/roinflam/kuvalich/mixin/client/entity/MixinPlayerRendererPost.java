package pers.roinflam.kuvalich.mixin.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;

/**
 * 玩家渲染后事件。Forge 发在 {@code PlayerRenderer#render} 调完父类渲染之后，原版这个方法只有一个返回，TAIL 就是同一位置；
 * 渲染前被取消时提前返回，不到这里，和 Forge 一样。方法写全描述符，避开桥方法。
 */
@Mixin(PlayerRenderer.class)
public abstract class MixinPlayerRendererPost {

    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("TAIL"))
    private void kuvalich$renderPost(AbstractClientPlayer player, float entityYaw, float partialTick,
                                     PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                                     CallbackInfo ci) {
        FabricClientEvents.renderPlayerPost(player, (PlayerRenderer) (Object) this, partialTick, poseStack);
    }
}
