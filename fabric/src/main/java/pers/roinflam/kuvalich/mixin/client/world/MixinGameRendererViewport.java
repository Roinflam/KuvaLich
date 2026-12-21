package pers.roinflam.kuvalich.mixin.client.world;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;
import pers.roinflam.kuvalich.fabric.event.client.FabricLevelStages;

/**
 * 视野和相机角度（Forge 的 ViewportEvent）。
 * <ul>
 *     <li>视野：{@code getFov} 有两个返回，第一个是全景截图的固定 90 度，Forge 不发事件；
 *     第二个是算完动态视野之后，Forge 在这里把结果交给事件改，这里注在同一个返回上。</li>
 *     <li>相机角度：Forge 在 {@code renderLevel} 里 {@code Camera#setup} 之后发，改完角度再乘滚转，
 *     接着才是原版按相机角度转姿态栈。这里注在 {@code setup} 返回后，后面那两句原版旋转读到的就是改过的角度。</li>
 *     <li>整个世界画完：和 Forge 发 {@code AFTER_LEVEL} 同一处，画手之前。</li>
 * </ul>
 */
@Mixin(GameRenderer.class)
public abstract class MixinGameRendererViewport {

    @Shadow
    public abstract Camera getMainCamera();

    @Inject(method = "getFov(Lnet/minecraft/client/Camera;FZ)D", at = @At(value = "RETURN", ordinal = 1),
            cancellable = true)
    private void kuvalich$computeFov(Camera camera, float partialTick, boolean useFovSetting,
                                     CallbackInfoReturnable<Double> cir) {
        double fov = cir.getReturnValueD();
        double result = FabricClientEvents.computeFov(camera, fov, useFovSetting);
        if (result != fov) {
            cir.setReturnValue(result);
        }
    }

    @Inject(method = "renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
                    shift = At.Shift.AFTER))
    private void kuvalich$computeCameraAngles(float partialTick, long finishTimeNano, PoseStack poseStack,
                                              CallbackInfo ci) {
        FabricClientEvents.computeCameraAngles(getMainCamera(), poseStack);
    }

    @Inject(method = "renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V",
                    shift = At.Shift.AFTER))
    private void kuvalich$afterLevel(float partialTick, long finishTimeNano, PoseStack poseStack, CallbackInfo ci) {
        FabricLevelStages.afterLevel(poseStack, RenderSystem.getProjectionMatrix(), partialTick, getMainCamera());
    }
}
