package pers.roinflam.kuvalich.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;

/**
 * 原版 GameRenderer 声明的方法，写 Mojmap 名。1.21 的视角旋转是 renderLevel 里第二个 Matrix4f，
 * 在它前面左乘一层，只转世界，不转手里的东西（画手时会先乘回它的逆）。
 */
@Mixin(GameRenderer.class)
public abstract class MixinMeleeCamera {
    @ModifyVariable(method = "renderLevel", at = @At("STORE"), ordinal = 1)
    private Matrix4f kuvalich$meleeKick(Matrix4f view, DeltaTracker tracker) {
        PoseStack tilt = new PoseStack();
        if (!FirstPersonMelee.tiltCamera(tilt, tracker.getGameTimeDeltaPartialTick(true))) return view;
        return new Matrix4f(tilt.last().pose()).mul(view);
    }
}
