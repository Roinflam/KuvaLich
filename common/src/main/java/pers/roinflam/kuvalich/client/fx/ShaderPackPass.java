package pers.roinflam.kuvalich.client.fx;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.client.ephemera.EphemeraRenderer;
import pers.roinflam.kuvalich.client.mercy.KuvaStateFx;
import pers.roinflam.kuvalich.client.renderer.ElementGeometryRenderer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * 开着光影包时，世界里的特效等光影合成完再画。
 *
 * <p>Iris / Oculus 画世界期间会锁住自制着色器的颜色写入，在原来的阶段提交等于没画。合成完深度还在，画出来和不开光影一样。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class ShaderPackPass {

    private static final MethodHandle IN_USE = find();

    private static WorldView world;
    private static float fogStart;
    private static float fogEnd;
    private static FogShape fogShape = FogShape.SPHERE;

    private ShaderPackPass() {
    }

    private static MethodHandle find() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return MethodHandles.publicLookup()
                    .findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class))
                    .bindTo(api.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    public static boolean active() {
        if (IN_USE == null) {
            return false;
        }
        try {
            return (boolean) IN_USE.invokeExact();
        } catch (Throwable t) {
            return false;
        }
    }

    @SubscribeEvent(order = 1, stage = {EventStage.AFTER_PARTICLES, EventStage.AFTER_LEVEL})
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        boolean last = event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL;
        if (!last && event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES
                || !active() || Minecraft.getInstance().level == null) {
            return;
        }
        if (!last) {
            world = new WorldView(event);
            fogStart = RenderSystem.getShaderFogStart();
            fogEnd = RenderSystem.getShaderFogEnd();
            fogShape = RenderSystem.getShaderFogShape();
            return;
        }
        WorldView view = world;
        world = null;
        if (view == null) {
            return;
        }
        // 原版画完世界就把雾关了
        float start = RenderSystem.getShaderFogStart();
        float end = RenderSystem.getShaderFogEnd();
        FogShape shape = RenderSystem.getShaderFogShape();
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        RenderSystem.setShaderFogShape(fogShape);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(view.projection, VertexSorting.DISTANCE_TO_ORIGIN);
        try {
            KuvaParticleRenderTypes.drawHeld(view);
            ElementGeometryRenderer.draw(view);
            KuvaStateFx.draw(view);
            EphemeraRenderer.draw(view);
            KuvaFxDirector.draw(view);
        } finally {
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
            RenderSystem.setShaderFogShape(shape);
        }
    }

    // 画世界时的姿态和投影，留到合成后用
    private static final class WorldView extends RenderLevelStageEvent {
        private final PoseStack pose = new PoseStack();
        private final Matrix4f projection;
        private final float partialTick;
        private final Camera camera;
        private final Frustum frustum;

        WorldView(RenderLevelStageEvent e) {
            pose.last().pose().set(e.getPoseStack().last().pose());
            pose.last().normal().set(e.getPoseStack().last().normal());
            projection = new Matrix4f(e.getProjectionMatrix());
            partialTick = e.getPartialTick();
            camera = e.getCamera();
            frustum = e.getFrustum();
        }

        @Override
        public EventStage getStage() {
            return EventStage.AFTER_LEVEL;
        }

        @Override
        public PoseStack getPoseStack() {
            return pose;
        }

        @Override
        public Matrix4f getProjectionMatrix() {
            return projection;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }

        @Override
        public Camera getCamera() {
            return camera;
        }

        @Override
        public Frustum getFrustum() {
            return frustum;
        }
    }
}
