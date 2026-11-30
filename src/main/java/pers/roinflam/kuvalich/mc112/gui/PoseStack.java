package pers.roinflam.kuvalich.mc112.gui;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import pers.roinflam.kuvalich.mc112.math.Matrix3f;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.mc112.math.Quaternionf;

import javax.annotation.Nonnull;
import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 1.20.1 {@code PoseStack} 的同名替身：CPU 上的矩阵栈，和 1.20.1 一样只影响拿到它的那些画法，不碰 GL 矩阵。
 * <p>
 * {@link GuiGraphics} 的色块、贴图在 CPU 上乘它；文字、物品这类走原版画法的，画之前 {@link #glPush(Matrix4f)}
 * 乘进 GL、画完 {@link #glPop()}。{@code RenderSystem.getModelViewStack()} 返回的是另一种：每一步同时改 GL 的模型视图矩阵
 * （见 {@link RenderSystem#getModelViewStack()}），{@code applyModelViewMatrix} 因此不用做事。
 * </p>
 */
public class PoseStack {

    private static final FloatBuffer GL_MATRIX = BufferUtils.createFloatBuffer(16);
    private static final Matrix4f SCRATCH = new Matrix4f();

    private final Deque<Pose> stack = new ArrayDeque<>();

    public PoseStack() {
        stack.addLast(new Pose(new Matrix4f(), new Matrix3f()));
    }

    public void translate(double x, double y, double z) {
        translate((float) x, (float) y, (float) z);
    }

    public void translate(float x, float y, float z) {
        last().pose.translate(x, y, z);
    }

    public void scale(float x, float y, float z) {
        Pose pose = last();
        pose.pose.scale(x, y, z);
        if (x == y && y == z) {
            if (x > 0.0F) {
                return;
            }
            pose.normal.scale(-1.0F);
        }
        float ix = 1.0F / x;
        float iy = 1.0F / y;
        float iz = 1.0F / z;
        float k = Mth.fastInvCubeRoot(ix * iy * iz);
        pose.normal.scale(k * ix, k * iy, k * iz);
    }

    public void mulPose(@Nonnull Quaternionf q) {
        Pose pose = last();
        pose.pose.rotate(q);
        pose.normal.rotate(q);
    }

    public void rotateAround(@Nonnull Quaternionf q, float x, float y, float z) {
        Pose pose = last();
        pose.pose.rotateAround(q, x, y, z);
        pose.normal.rotate(q);
    }

    public void mulPoseMatrix(@Nonnull Matrix4f m) {
        last().pose.mul(m);
    }

    public void pushPose() {
        Pose top = last();
        stack.addLast(new Pose(new Matrix4f(top.pose), new Matrix3f(top.normal)));
    }

    public void popPose() {
        if (stack.size() <= 1) {
            throw new IllegalStateException("PoseStack 弹空了");
        }
        stack.removeLast();
    }

    @Nonnull
    public Pose last() {
        return stack.getLast();
    }

    /** 只剩最底一层时为 true（1.20.1 同名方法）。 */
    public boolean clear() {
        return stack.size() == 1;
    }

    public void setIdentity() {
        Pose pose = last();
        pose.pose.identity();
        pose.normal.identity();
    }

    /** 弹回最底一层（界面一帧结束时收拾没配对的 push）。 */
    public void popAll() {
        while (stack.size() > 1) {
            stack.removeLast();
        }
    }

    /** GL 模型视图压栈并乘上 {@code m}。原版画法（字体、物品）要跟着姿态走时用，配 {@link #glPop()}。 */
    public static void glPush(@Nonnull Matrix4f m) {
        // 攒着的色块在 CPU 上已经乘过姿态，留到推完矩阵再画会乘两次（z 翻倍后把同层的字盖掉）
        GuiGraphics.flushPending();
        GlStateManager.pushMatrix();
        glMul(m);
    }

    public static void glPop() {
        GuiGraphics.flushPending();
        GlStateManager.popMatrix();
    }

    static void glMul(@Nonnull Matrix4f m) {
        GL_MATRIX.clear();
        m.get(GL_MATRIX);
        GL_MATRIX.rewind();
        GlStateManager.multMatrix(GL_MATRIX);
    }

    static Matrix4f scratch() {
        return SCRATCH;
    }

    public static final class Pose {
        final Matrix4f pose;
        final Matrix3f normal;

        Pose(Matrix4f pose, Matrix3f normal) {
            this.pose = pose;
            this.normal = normal;
        }

        public Matrix4f pose() {
            return pose;
        }

        public Matrix3f normal() {
            return normal;
        }
    }

    /**
     * 每一步同时改 GL 模型视图矩阵的栈（{@code RenderSystem.getModelViewStack()}）。CPU 上那份只记从这里开始乘上去的部分，
     * {@code setIdentity} 之后才等于 GL 里的整个矩阵。
     */
    static final class GlMirror extends PoseStack {

        @Override
        public void translate(float x, float y, float z) {
            GuiGraphics.flushPending();
            super.translate(x, y, z);
            GlStateManager.translate(x, y, z);
        }

        @Override
        public void scale(float x, float y, float z) {
            GuiGraphics.flushPending();
            super.scale(x, y, z);
            GlStateManager.scale(x, y, z);
        }

        @Override
        public void mulPose(@Nonnull Quaternionf q) {
            GuiGraphics.flushPending();
            super.mulPose(q);
            glMul(SCRATCH.identity().rotate(q));
        }

        @Override
        public void rotateAround(@Nonnull Quaternionf q, float x, float y, float z) {
            GuiGraphics.flushPending();
            super.rotateAround(q, x, y, z);
            glMul(SCRATCH.identity().rotateAround(q, x, y, z));
        }

        @Override
        public void mulPoseMatrix(@Nonnull Matrix4f m) {
            GuiGraphics.flushPending();
            super.mulPoseMatrix(m);
            glMul(m);
        }

        @Override
        public void pushPose() {
            GuiGraphics.flushPending();
            super.pushPose();
            GlStateManager.pushMatrix();
        }

        @Override
        public void popPose() {
            GuiGraphics.flushPending();
            super.popPose();
            GlStateManager.popMatrix();
        }

        @Override
        public void setIdentity() {
            GuiGraphics.flushPending();
            super.setIdentity();
            GlStateManager.loadIdentity();
        }
    }
}
