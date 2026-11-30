package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;

import javax.annotation.Nonnull;
import java.nio.FloatBuffer;

/**
 * 在世界渲染里（{@code RenderWorldLastEvent}）给 1.20.1 写法的绘制代码搭场子，用法同 1.20.1 的 {@code RenderLevelStageEvent}：
 * 顶点按「世界坐标 − {@link Camera#getPosition()}」给，乘上 {@link Context#pose} 就是视空间，GL 模型视图矩阵此时是单位阵。
 * <p>
 * {@link #begin} 读当时的 GL 模型视图矩阵 M（原版留下的镜头变换，相对渲染原点），姿态取 M × 平移(镜头偏移)，
 * 这样「相对镜头」的坐标和原版「相对渲染原点」的坐标对得上；然后 GL 模型视图压栈换成单位阵。{@link #end} 弹回。
 * 两个必须配对，可以嵌套。
 * </p>
 */
public final class WorldStage {

    private static final FloatBuffer BUF = BufferUtils.createFloatBuffer(16);

    private WorldStage() {
    }

    @Nonnull
    public static Context begin(float partialTick) {
        GuiGraphics.flushPending();
        Matrix4f modelView = read(GL11.GL_MODELVIEW_MATRIX);
        Matrix4f projection = read(GL11.GL_PROJECTION_MATRIX);
        Vec3d off = ActiveRenderInfo.getCameraPosition();
        modelView.translate((float) off.x, (float) off.y, (float) off.z);

        RenderManager rm = Minecraft.getMinecraft().getRenderManager();
        // new Frustum() 用此刻的 GL 矩阵重建裁剪面，得在换成单位阵之前建
        Frustum frustum = new Frustum();
        frustum.setPosition(rm.viewerPosX, rm.viewerPosY, rm.viewerPosZ);

        PoseStack pose = new PoseStack();
        pose.last().pose().set(modelView);
        pose.last().normal().set(modelView);

        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        return new Context(pose, projection, frustum, partialTick);
    }

    public static void end() {
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
    }

    private static Matrix4f read(int which) {
        BUF.clear();
        GL11.glGetFloat(which, BUF);
        BUF.rewind();
        return new Matrix4f().set(BUF);
    }

    public static final class Context {
        /** 镜头的旋转和偏移，同 1.20.1 事件里的 {@code PoseStack}；法线矩阵是镜头的旋转。 */
        public final PoseStack pose;
        /** 此刻的投影矩阵（新对象）。 */
        public final Matrix4f projection;
        /** 相对渲染原点的视锥，判盒子用 {@code isBoundingBoxInFrustum}（世界坐标）。 */
        public final Frustum frustum;
        public final float partialTick;

        Context(PoseStack pose, Matrix4f projection, Frustum frustum, float partialTick) {
            this.pose = pose;
            this.projection = projection;
            this.frustum = frustum;
            this.partialTick = partialTick;
        }
    }
}
