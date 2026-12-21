package pers.roinflam.kuvalich.fabric.event.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.fabric.event.client.ClientEventImpls.LevelStage;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 世界渲染的五个阶段。主发出点在 {@code MixinLevelRendererStages}，位置和 Forge 发这几个阶段是同一句；
 * Fabric API 的 {@code WorldRenderEvents} 时机对不上（极佳画质下半透明之后那一刻在粒子目标解绑之后），只拿来兜底。
 * <p>
 * 兜底：每帧开头清记号，半透明阶段（Fabric API 的）时天空、实心方块、粒子三个还没发过就补发，
 * 世界渲染最后时天气还没发过就补发。别的渲染模组改掉注入点时特效照样出来，只是时机晚一些，日志里各记一次。
 * 只在渲染线程读写。
 * </p>
 */
public final class FabricLevelStages {

    private static final int SKY = 0;
    private static final int SOLID = 1;
    private static final int PARTICLES = 2;
    private static final int WEATHER = 3;
    private static final int LEVEL = 4;
    private static final EventStage[] STAGES = {
            EventStage.AFTER_SKY, EventStage.AFTER_SOLID_BLOCKS, EventStage.AFTER_PARTICLES, EventStage.AFTER_WEATHER,
            EventStage.AFTER_LEVEL};

    private static final boolean[] firedThisFrame = new boolean[STAGES.length];
    private static final boolean[] fallbackLogged = new boolean[STAGES.length];

    private static float partialTick;
    private static Frustum frustum;
    private static int solidCallDepth;
    private static boolean solidFiredInCall;
    private static boolean solidWrapLogged;

    private FabricLevelStages() {
    }

    static void register() {
        KuvaBus.provideStages(RenderLevelStageEvent.class, STAGES);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> {
            fallback(SKY, ctx);
            fallback(SOLID, ctx);
            fallback(PARTICLES, ctx);
        });
        WorldRenderEvents.LAST.register(ctx -> fallback(WEATHER, ctx));
    }

    public static void beginFrame(float partialTick) {
        FabricLevelStages.partialTick = partialTick;
        for (int i = 0; i < firedThisFrame.length; i++) {
            firedThisFrame[i] = false;
        }
    }

    public static void afterSky(PoseStack poseStack, Matrix4f projection, float partialTick, Camera camera,
                                Frustum frustum) {
        fire(SKY, poseStack, projection, partialTick, camera, frustum);
    }

    public static void afterParticles(PoseStack poseStack, Matrix4f projection, float partialTick, Camera camera,
                                      Frustum frustum) {
        fire(PARTICLES, poseStack, projection, partialTick, camera, frustum);
    }

    public static void afterWeather(PoseStack poseStack, Matrix4f projection, float partialTick, Camera camera,
                                    Frustum frustum) {
        fire(WEATHER, poseStack, projection, partialTick, camera, frustum);
    }

    /** 整个世界画完、画手之前，光影这时已经合成完 */
    public static void afterLevel(PoseStack poseStack, Matrix4f projection, float partialTick, Camera camera) {
        fire(LEVEL, poseStack, projection, partialTick, camera, frustum);
    }

    /**
     * 实心方块层里清渲染状态之前（Forge 发这个阶段的同一句）。经 {@link #beginSolidLayer} 包住的那次调用里只发第一次：
     * 方法体被别的模组改写后可能匹配到好几处。不经包装的直接调用（光影的阴影那一遍）每次照发，同 Forge，
     * 名牌那边靠投影矩阵把阴影那一遍认出来。
     */
    public static void solidLayerDrawn(PoseStack poseStack, Matrix4f projection, Frustum frustum) {
        if (solidCallDepth > 0) {
            if (solidFiredInCall) {
                return;
            }
            solidFiredInCall = true;
        }
        fire(SOLID, poseStack, projection, partialTick, Minecraft.getInstance().gameRenderer.getMainCamera(), frustum);
    }

    public static void beginSolidLayer() {
        solidCallDepth++;
        solidFiredInCall = false;
    }

    /** 实心方块层画完返回后，层里那一处没发就在这里补发（Sodium 整个换掉了那个方法时走这里）。 */
    public static void endSolidLayer(boolean completed, PoseStack poseStack, Matrix4f projection, Frustum frustum) {
        solidCallDepth--;
        if (completed && !solidFiredInCall) {
            solidFiredInCall = true;
            if (!solidWrapLogged) {
                solidWrapLogged = true;
                LogUtil.info("实心方块层里的渲染阶段注入点没有挂上（LevelRenderer 可能被别的渲染模组改写过），"
                        + "改在这一层画完之后发出。");
            }
            fire(SOLID, poseStack, projection, partialTick, Minecraft.getInstance().gameRenderer.getMainCamera(),
                    frustum);
        }
    }

    private static void fallback(int stage, WorldRenderContext ctx) {
        if (firedThisFrame[stage]) {
            return;
        }
        if (!fallbackLogged[stage]) {
            fallbackLogged[stage] = true;
            LogUtil.warn("世界渲染阶段 " + STAGES[stage] + " 的注入点没有挂上（LevelRenderer 可能被别的渲染模组改写过），"
                    + "改由 Fabric API 的世界渲染回调补发，相关特效的前后遮挡可能和平常不同。");
        }
        fire(stage, ctx.matrixStack(), ctx.projectionMatrix(), ctx.tickDelta(), ctx.camera(), ctx.frustum());
    }

    private static void fire(int stage, PoseStack poseStack, Matrix4f projection, float partialTick, Camera camera,
                             Frustum frustum) {
        firedThisFrame[stage] = true;
        FabricLevelStages.frustum = frustum;
        if (KuvaBus.hasListeners(LevelStage.class)) {
            KuvaBus.post(new LevelStage(STAGES[stage], poseStack, projection, partialTick, camera, frustum));
        }
        if (stage == PARTICLES) {
            FabricClientEvents.damageAfterParticles(poseStack);
        }
    }
}
