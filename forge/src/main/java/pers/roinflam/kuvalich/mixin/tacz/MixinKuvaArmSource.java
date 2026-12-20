package pers.roinflam.kuvalich.mixin.tacz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaRenderNesting;

@Mixin(value = RenderHelper.class, remap = false)
public abstract class MixinKuvaArmSource {
    @Inject(method = "renderFirstPersonArm(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;I)V", at = @At("HEAD"), require = 0)
    private static void kuvalich$armBegin(LocalPlayer player, HumanoidArm hand, PoseStack pose, int light, CallbackInfo ci) {
        KuvaRenderNesting.armEnter(pose, hand);
    }

    @Inject(method = "renderFirstPersonArm(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;I)V", at = @At("RETURN"), require = 0)
    private static void kuvalich$armEnd(LocalPlayer player, HumanoidArm hand, PoseStack pose, int light, CallbackInfo ci) {
        KuvaRenderNesting.armExit();
    }
}
