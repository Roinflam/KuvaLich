package pers.roinflam.kuvalich.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;

/** 原版 ItemInHandRenderer 声明的方法，Mojmap 名由 Loom 重映射。该入口位于两端的手部事件之后。 */
@Mixin(ItemInHandRenderer.class)
public abstract class MixinFirstPersonMelee {
    @Inject(method = "renderHandsWithItems", at = {@At("HEAD"), @At("RETURN")})
    private void kuvalich$clearGrip(CallbackInfo ci) {
        FirstPersonMelee.beginFrame();
    }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void kuvalich$firstPersonMelee(AbstractClientPlayer player, float partialTick, float pitch,
                                           InteractionHand hand, float swing, ItemStack stack, float equip,
                                           PoseStack poses, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (FirstPersonMelee.render((ItemInHandRenderer) (Object) this, player, partialTick, hand, stack,
                poses, buffers, light)) {
            ci.cancel();
        }
    }
}
