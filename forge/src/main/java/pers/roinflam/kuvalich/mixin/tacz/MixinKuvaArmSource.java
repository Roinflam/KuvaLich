package pers.roinflam.kuvalich.mixin.tacz;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.util.RenderHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaArmExtension;
import pers.roinflam.kuvalich.compat.tacz.client.KuvaGunScale;

@Mixin(value = RenderHelper.class, remap = false)
public abstract class MixinKuvaArmSource {
    @Inject(method = "renderFirstPersonArm", at = @At("HEAD"), require = 0)
    private static void kuvalich$armBegin(LocalPlayer player, HumanoidArm hand, PoseStack pose, int light, CallbackInfo ci) {
        KuvaGunScale.applyToArm(pose, hand);
        KuvaArmExtension.begin();
    }

    @Inject(method = "renderFirstPersonArm", at = @At("RETURN"), require = 0)
    private static void kuvalich$armEnd(LocalPlayer player, HumanoidArm hand, PoseStack pose, int light, CallbackInfo ci) {
        KuvaArmExtension.end();
    }
}
