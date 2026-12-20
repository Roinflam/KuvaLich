package pers.roinflam.kuvalich.mixin.tacz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaRenderNesting;

// TaCZ 1.2.0 的手部渲染直接调这个重载。只在有这个签名时由 TaczMixinPlugin 加载。
@Mixin(value = RenderHelper.class, remap = false)
public abstract class MixinKuvaArmSourceBuffered {
    @Inject(method = "renderFirstPersonArm(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/client/renderer/MultiBufferSource;)V", at = @At("HEAD"))
    private static void kuvalich$armBegin(LocalPlayer player, HumanoidArm hand, PoseStack pose, int light, MultiBufferSource buffers, CallbackInfo ci) {
        KuvaRenderNesting.armEnter(pose, hand);
    }

    @Inject(method = "renderFirstPersonArm(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/client/renderer/MultiBufferSource;)V", at = @At("RETURN"))
    private static void kuvalich$armEnd(LocalPlayer player, HumanoidArm hand, PoseStack pose, int light, MultiBufferSource buffers, CallbackInfo ci) {
        KuvaRenderNesting.armExit();
    }
}
