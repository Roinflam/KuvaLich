// 改写自 CarianStyle（Roinflam，CC BY-NC-SA 4.0）的同名 mixin
package pers.roinflam.kuvalich.mixin.client.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.fabric.event.client.FabricLevelStages;

/**
 * 世界渲染的四个阶段，位置逐个对着 Forge 打过补丁的 {@code LevelRenderer} 核过：
 * <ul>
 *     <li>天空之后：{@code renderLevel} 里 {@code renderSky} 返回后，只有一处。</li>
 *     <li>实心方块之后：Forge 在 {@code renderChunkLayer} 末尾、{@code RenderType#clearRenderState} 之前按层发，
 *     原版这个方法里也只有这一处清状态，同一句；外面再包住 {@code renderLevel} 里的 {@code renderChunkLayer} 调用，
 *     层里那一处没挂上（Sodium 整个换掉了这个方法）就在实心层返回后补发。</li>
 *     <li>粒子之后：{@code ParticleEngine#render} 返回后，极佳画质和其它画质各一处，Forge 也是这两处、在粒子目标解绑之前。</li>
 *     <li>天气之后：{@code renderSnowAndRain} 返回后，同样两处。</li>
 * </ul>
 * 全部 {@code require = 0}，挂不上时由 {@link FabricLevelStages} 用 Fabric API 的回调兜底。
 * <p>
 * 优先级必须高于 1000：Sodium 用默认优先级 {@code @Overwrite} 了 {@code renderChunkLayer}，Mixin 不许更低或同级的
 * mixin 往被别人合并过的方法里注入，那时不看 {@code require} 直接报错，客户端启动即崩。
 * </p>
 */
@Mixin(value = LevelRenderer.class, priority = 1500)
public abstract class MixinLevelRendererStages {

    @Shadow
    private Frustum cullingFrustum;

    @Shadow
    @Nullable
    private Frustum capturedFrustum;

    // 和 Forge 的 LevelRenderer#getFrustum 一样
    private Frustum kuvalich$frustum() {
        return capturedFrustum != null ? capturedFrustum : cullingFrustum;
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void kuvalich$beginFrame(PoseStack poseStack, float partialTick, long finishNanoTime,
                                     boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
                                     LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo ci) {
        FabricLevelStages.beginFrame(partialTick);
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSky(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;FLnet/minecraft/client/Camera;ZLjava/lang/Runnable;)V",
                    shift = At.Shift.AFTER),
            require = 0)
    private void kuvalich$afterSky(PoseStack poseStack, float partialTick, long finishNanoTime,
                                   boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
                                   LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo ci) {
        FabricLevelStages.afterSky(poseStack, projectionMatrix, partialTick, camera, kuvalich$frustum());
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/particle/ParticleEngine;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;F)V",
                    shift = At.Shift.AFTER),
            require = 0)
    private void kuvalich$afterParticles(PoseStack poseStack, float partialTick, long finishNanoTime,
                                         boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
                                         LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo ci) {
        FabricLevelStages.afterParticles(poseStack, projectionMatrix, partialTick, camera, kuvalich$frustum());
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSnowAndRain(Lnet/minecraft/client/renderer/LightTexture;FDDD)V",
                    shift = At.Shift.AFTER),
            require = 0)
    private void kuvalich$afterWeather(PoseStack poseStack, float partialTick, long finishNanoTime,
                                       boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
                                       LightTexture lightTexture, Matrix4f projectionMatrix, CallbackInfo ci) {
        FabricLevelStages.afterWeather(poseStack, projectionMatrix, partialTick, camera, kuvalich$frustum());
    }

    @Inject(method = "renderChunkLayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderType;clearRenderState()V"),
            require = 0)
    private void kuvalich$beforeClearRenderState(RenderType renderType, PoseStack poseStack, double camX,
                                                 double camY, double camZ, Matrix4f projectionMatrix,
                                                 CallbackInfo ci) {
        if (renderType == RenderType.solid()) {
            FabricLevelStages.solidLayerDrawn(poseStack, projectionMatrix, kuvalich$frustum());
        }
    }

    @WrapOperation(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderChunkLayer(Lnet/minecraft/client/renderer/RenderType;Lcom/mojang/blaze3d/vertex/PoseStack;DDDLorg/joml/Matrix4f;)V"),
            require = 0)
    private void kuvalich$wrapChunkLayer(LevelRenderer self, RenderType renderType, PoseStack poseStack,
                                         double camX, double camY, double camZ, Matrix4f projectionMatrix,
                                         Operation<Void> original) {
        if (renderType != RenderType.solid()) {
            original.call(self, renderType, poseStack, camX, camY, camZ, projectionMatrix);
            return;
        }
        FabricLevelStages.beginSolidLayer();
        boolean completed = false;
        try {
            original.call(self, renderType, poseStack, camX, camY, camZ, projectionMatrix);
            completed = true;
        } finally {
            FabricLevelStages.endSolidLayer(completed, poseStack, projectionMatrix, kuvalich$frustum());
        }
    }
}
