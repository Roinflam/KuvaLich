package pers.roinflam.kuvalich.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;

/** 原版 GameRenderer 声明的方法，写 Mojmap 名。相机摆好以后、套上视角旋转之前插一层，只转世界，不转手里的东西。 */
@Mixin(GameRenderer.class)
public abstract class MixinMeleeCamera {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V"))
    private void kuvalich$meleeKick(float partialTick, long finishTime, PoseStack poses, CallbackInfo ci) {
        FirstPersonMelee.tiltCamera(poses, partialTick);
    }
}
