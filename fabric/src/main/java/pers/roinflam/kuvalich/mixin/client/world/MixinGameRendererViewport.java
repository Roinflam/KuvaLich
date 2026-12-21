package pers.roinflam.kuvalich.mixin.client.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;
import pers.roinflam.kuvalich.fabric.event.client.FabricLevelStages;

/**
 * 视野和相机角度（NeoForge 的 ViewportEvent）。
 * <ul>
 *     <li>视野：{@code getFov} 有两个返回，第一个是全景截图的固定 90 度，NeoForge 不发事件；
 *     第二个是算完动态视野之后，NeoForge 在这里把结果交给事件改，这里注在同一个返回上。</li>
 *     <li>相机角度：注在 {@code renderLevel} 里 {@code Camera#setup} 返回后。1.21.1 的视图矩阵紧接着由
 *     {@code camera.rotation()} 生成，原版相机没有滚转；这里不改相机自己的四元数和朝向向量，只把生成视图矩阵读的那个
 *     四元数换成按事件角度和滚转算的，和 1.20.1 只转姿态栈是一个效果：画面跟着晃，朝着相机的贴片不跟。</li>
 *     <li>整个世界画完：和 NeoForge 发 {@code AFTER_LEVEL} 同一处，画手之前。</li>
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

    @Inject(method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V",
                    shift = At.Shift.AFTER))
    private void kuvalich$computeCameraAngles(DeltaTracker deltaTracker, CallbackInfo ci,
                                              @Share("kuvalich$view") LocalRef<Quaternionf> view) {
        view.set(FabricClientEvents.computeCameraAngles(getMainCamera()));
    }

    @ModifyExpressionValue(method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;rotation()Lorg/joml/Quaternionf;"))
    private Quaternionf kuvalich$viewRotation(Quaternionf original,
                                              @Share("kuvalich$view") LocalRef<Quaternionf> view) {
        Quaternionf q = view.get();
        return q != null ? q : original;
    }

    @WrapOperation(method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private void kuvalich$afterLevel(LevelRenderer renderer, DeltaTracker deltaTracker, boolean outline, Camera camera,
                                     GameRenderer self, LightTexture light, Matrix4f modelView, Matrix4f projection,
                                     Operation<Void> original) {
        original.call(renderer, deltaTracker, outline, camera, self, light, modelView, projection);
        FabricLevelStages.afterLevel(modelView, projection, camera);
    }
}
