// 改写自 CarianStyle（Roinflam，CC BY-NC-SA 4.0）的同名 mixin
package pers.roinflam.kuvalich.mixin.client.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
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
 * 世界渲染的四个阶段，位置逐个对着 NeoForge 打过补丁的 {@code LevelRenderer} 核过：
 * <ul>
 *     <li>天空之后：{@code renderLevel} 里 {@code renderSky} 返回后，只有一处。</li>
 *     <li>实心方块之后：NeoForge 在 {@code renderSectionLayer} 末尾、{@code RenderType#clearRenderState} 之前按层发，
 *     原版这个方法里也只有这一处清状态，同一句；外面再包住 {@code renderLevel} 里的 {@code renderSectionLayer} 调用，
 *     层里那一处没挂上（Sodium 整个换掉了这个方法）就在实心层返回后补发。</li>
 *     <li>粒子之后：{@code ParticleEngine#render} 返回后，极佳画质和其它画质各一处（每帧只走一处），
 *     NeoForge 也是这两处、在粒子目标解绑之前。</li>
 *     <li>天气之后：{@code renderSnowAndRain} 返回后，同样两处。</li>
 * </ul>
 * 1.21.1 这几处都拿不到带相机旋转的 PoseStack 了，各处传 {@code renderLevel} 的模型视图矩阵（第六个参数），
 * 由 {@link FabricLevelStages} 建 PoseStack。
 * <p>
 * 除了帧开头，全部 {@code require = 0}：光影、Sodium 这类模组会改写或整段替换 {@code renderLevel} 和
 * {@code renderSectionLayer}，挂不上时游戏照常启动，由 {@link FabricLevelStages} 用 Fabric API 的回调兜底并记一次日志。
 * 优先级必须高于 1000：Sodium 用默认优先级 {@code @Overwrite} 了 {@code renderSectionLayer}，Mixin 不许更低或同级的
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

    // 和 NeoForge 的 LevelRenderer#getFrustum 一样
    private Frustum kuvalich$frustum() {
        return capturedFrustum != null ? capturedFrustum : cullingFrustum;
    }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void kuvalich$beginFrame(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera,
                                     GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f modelView,
                                     Matrix4f projection, CallbackInfo ci) {
        FabricLevelStages.beginFrame(deltaTracker.getGameTimeDeltaPartialTick(false));
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/Camera;ZLjava/lang/Runnable;)V",
                    shift = At.Shift.AFTER),
            // 落空时由 Fabric API 的半透明回调补发
            require = 0)
    private void kuvalich$afterSky(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera,
                                   GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f modelView,
                                   Matrix4f projection, CallbackInfo ci) {
        FabricLevelStages.afterSky(modelView, projection, camera, kuvalich$frustum());
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/particle/ParticleEngine;render(Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;F)V",
                    shift = At.Shift.AFTER),
            // 同上
            require = 0, expect = 2)
    private void kuvalich$afterParticles(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera,
                                         GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f modelView,
                                         Matrix4f projection, CallbackInfo ci) {
        FabricLevelStages.afterParticles(modelView, projection, camera, kuvalich$frustum());
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSnowAndRain(Lnet/minecraft/client/renderer/LightTexture;FDDD)V",
                    shift = At.Shift.AFTER),
            // 落空时由 Fabric API 的 LAST 回调补发
            require = 0, expect = 2)
    private void kuvalich$afterWeather(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera,
                                       GameRenderer gameRenderer, LightTexture lightTexture, Matrix4f modelView,
                                       Matrix4f projection, CallbackInfo ci) {
        FabricLevelStages.afterWeather(modelView, projection, camera, kuvalich$frustum());
    }

    @Inject(method = "renderSectionLayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderType;clearRenderState()V"),
            // Sodium 整段替换这个方法时落空，由下面包住调用的那个补发
            require = 0)
    private void kuvalich$beforeClearRenderState(RenderType renderType, double camX, double camY, double camZ,
                                                 Matrix4f modelView, Matrix4f projection, CallbackInfo ci) {
        if (renderType == RenderType.solid()) {
            FabricLevelStages.solidLayerDrawn(modelView, projection, kuvalich$frustum());
        }
    }

    @WrapOperation(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSectionLayer(Lnet/minecraft/client/renderer/RenderType;DDDLorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"),
            // 渲染模组改掉这些调用时落空，由 Fabric API 的回调兜底
            require = 0, expect = 7)
    private void kuvalich$wrapSectionLayer(LevelRenderer self, RenderType renderType, double camX, double camY,
                                           double camZ, Matrix4f modelView, Matrix4f projection,
                                           Operation<Void> original) {
        if (renderType != RenderType.solid()) {
            original.call(self, renderType, camX, camY, camZ, modelView, projection);
            return;
        }
        FabricLevelStages.beginSolidLayer();
        boolean completed = false;
        try {
            original.call(self, renderType, camX, camY, camZ, modelView, projection);
            completed = true;
        } finally {
            FabricLevelStages.endSolidLayer(completed, modelView, projection, kuvalich$frustum());
        }
    }
}
