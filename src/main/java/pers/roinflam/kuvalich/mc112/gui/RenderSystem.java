package pers.roinflam.kuvalich.mc112.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.render.VertexSorting;

import javax.annotation.Nonnull;
import java.nio.FloatBuffer;

/**
 * 1.20.1 {@code RenderSystem} 里本模组用到的那些，落到 {@code GlStateManager}。
 * <p>
 * 固定管线下用不上的（{@code setShader}、{@code setShaderLights}、{@code runAsFancy}）没有，调用点删掉；
 * {@link #applyModelViewMatrix()} 留着但不做事：{@link #getModelViewStack()} 每一步都直接改 GL。
 * 着色器颜色同时设成 GL 当前颜色（给没有顶点色的贴图用），{@link GuiGraphics} 的色块、文字和
 * {@code mc112.render.BufferBuilder} 的顶点色另外乘上它（1.20.1 的着色器都乘 ColorModulator）。
 * </p>
 * <p>
 * 每个会改状态的方法先把 {@link GuiGraphics} 攒着的色块画掉，保证先后和调用顺序一致。
 * </p>
 */
public final class RenderSystem {

    private static final float[] SHADER_COLOR = {1.0F, 1.0F, 1.0F, 1.0F};
    private static final int[] SHADER_TEXTURES = new int[8];
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final PoseStack MODEL_VIEW = new PoseStack.GlMirror();
    private static final Matrix4f SAVED_PROJECTION = new Matrix4f();
    private static final Matrix4f PROJECTION = new Matrix4f();

    private RenderSystem() {
    }

    // 颜色

    public static void setShaderColor(float r, float g, float b, float a) {
        GuiGraphics.flushPending();
        SHADER_COLOR[0] = r;
        SHADER_COLOR[1] = g;
        SHADER_COLOR[2] = b;
        SHADER_COLOR[3] = a;
        GlStateManager.color(r, g, b, a);
    }

    /** 当前着色器颜色（就是内部那一份，别改它）。 */
    @Nonnull
    public static float[] getShaderColor() {
        return SHADER_COLOR;
    }

    /** 原版画法（字体、物品）会改 GL 当前颜色，画完设回着色器颜色，后面没有顶点色的贴图才对。 */
    public static void restoreGlColor() {
        GlStateManager.color(SHADER_COLOR[0], SHADER_COLOR[1], SHADER_COLOR[2], SHADER_COLOR[3]);
    }

    public static boolean isWhite() {
        return SHADER_COLOR[0] == 1.0F && SHADER_COLOR[1] == 1.0F && SHADER_COLOR[2] == 1.0F && SHADER_COLOR[3] == 1.0F;
    }

    /** ARGB 乘上着色器颜色。 */
    public static int modulate(int argb) {
        if (isWhite()) {
            return argb;
        }
        int a = (int) ((argb >>> 24) * SHADER_COLOR[3]);
        int r = (int) ((argb >> 16 & 0xFF) * SHADER_COLOR[0]);
        int g = (int) ((argb >> 8 & 0xFF) * SHADER_COLOR[1]);
        int b = (int) ((argb & 0xFF) * SHADER_COLOR[2]);
        return a << 24 | r << 16 | g << 8 | b;
    }

    // 混合

    public static void enableBlend() {
        GuiGraphics.flushPending();
        GlStateManager.enableBlend();
    }

    public static void disableBlend() {
        GuiGraphics.flushPending();
        GlStateManager.disableBlend();
    }

    public static void defaultBlendFunc() {
        blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
    }

    public static void blendFunc(GlStateManager.SourceFactor src, GlStateManager.DestFactor dst) {
        blendFunc(src.factor, dst.factor);
    }

    public static void blendFunc(int src, int dst) {
        GuiGraphics.flushPending();
        GlStateManager.blendFunc(src, dst);
    }

    public static void blendFuncSeparate(GlStateManager.SourceFactor srcRgb, GlStateManager.DestFactor dstRgb,
                                         GlStateManager.SourceFactor srcAlpha, GlStateManager.DestFactor dstAlpha) {
        blendFuncSeparate(srcRgb.factor, dstRgb.factor, srcAlpha.factor, dstAlpha.factor);
    }

    public static void blendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        GuiGraphics.flushPending();
        GlStateManager.tryBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    // 深度、剔除、写掩码

    public static void enableDepthTest() {
        GuiGraphics.flushPending();
        GlStateManager.enableDepth();
    }

    public static void disableDepthTest() {
        GuiGraphics.flushPending();
        GlStateManager.disableDepth();
    }

    public static void depthFunc(int func) {
        GuiGraphics.flushPending();
        GlStateManager.depthFunc(func);
    }

    public static void depthMask(boolean write) {
        GuiGraphics.flushPending();
        GlStateManager.depthMask(write);
    }

    public static void colorMask(boolean r, boolean g, boolean b, boolean a) {
        GuiGraphics.flushPending();
        GlStateManager.colorMask(r, g, b, a);
    }

    public static void enableCull() {
        GuiGraphics.flushPending();
        GlStateManager.enableCull();
    }

    public static void disableCull() {
        GuiGraphics.flushPending();
        GlStateManager.disableCull();
    }

    /** 1.12.2：clear 不带 Mac 那个参数。 */
    public static void clear(int mask, boolean onOsx) {
        GuiGraphics.flushPending();
        GlStateManager.clear(mask);
    }

    public static void clearColor(float r, float g, float b, float a) {
        GlStateManager.clearColor(r, g, b, a);
    }

    // 裁剪（窗口像素坐标，原点左下，同 1.20.1）

    public static void enableScissor(int x, int y, int width, int height) {
        GuiGraphics.flushPending();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x, y, Math.max(0, width), Math.max(0, height));
    }

    public static void disableScissor() {
        GuiGraphics.flushPending();
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    // 贴图

    /** 绑到第 {@code unit} 个贴图单元（0 = 默认，1 = 光照贴图那个单元），画完切回默认单元。 */
    public static void setShaderTexture(int unit, @Nonnull ResourceLocation texture) {
        GuiGraphics.flushPending();
        withUnit(unit, () -> Minecraft.getMinecraft().getTextureManager().bindTexture(texture));
        SHADER_TEXTURES[unit & 7] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
    }

    public static void setShaderTexture(int unit, int glId) {
        GuiGraphics.flushPending();
        withUnit(unit, () -> GlStateManager.bindTexture(glId));
        SHADER_TEXTURES[unit & 7] = glId;
    }

    public static int getShaderTexture(int unit) {
        return SHADER_TEXTURES[unit & 7];
    }

    public static void bindTexture(int glId) {
        GuiGraphics.flushPending();
        GlStateManager.bindTexture(glId);
    }

    /** 1.20.1 {@code GlStateManager._texParameter}：改当前绑定贴图的参数。 */
    public static void texParameter(int target, int name, int value) {
        GuiGraphics.flushPending();
        GL11.glTexParameteri(target, name, value);
    }

    public static void texParameter(int target, int name, float value) {
        GuiGraphics.flushPending();
        GL11.glTexParameterf(target, name, value);
    }

    private static void withUnit(int unit, Runnable bind) {
        if (unit == 0) {
            bind.run();
            return;
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
        try {
            bind.run();
        } finally {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        }
    }

    // 雾

    public static void setShaderFogStart(float start) {
        GuiGraphics.flushPending();
        GlStateManager.setFogStart(start);
    }

    public static float getShaderFogStart() {
        return GL11.glGetFloat(GL11.GL_FOG_START);
    }

    // 矩阵

    /** 每一步都直接改 GL 模型视图矩阵的栈，用法同 1.20.1（push → 改 → 画 → pop）。 */
    @Nonnull
    public static PoseStack getModelViewStack() {
        return MODEL_VIEW;
    }

    /** 1.12.2：不做事，{@link #getModelViewStack()} 已经直接改了 GL。 */
    public static void applyModelViewMatrix() {
    }

    /** GL 里当前的模型视图矩阵（新对象）。 */
    @Nonnull
    public static Matrix4f getModelViewMatrix() {
        return read(GL11.GL_MODELVIEW_MATRIX, new Matrix4f());
    }

    /** GL 里当前的投影矩阵（共用的一份，下次调会被改写，要留着就复制）。 */
    @Nonnull
    public static Matrix4f getProjectionMatrix() {
        return read(GL11.GL_PROJECTION_MATRIX, PROJECTION);
    }

    public static void setProjectionMatrix(@Nonnull Matrix4f m, VertexSorting sorting) {
        GuiGraphics.flushPending();
        MATRIX.clear();
        m.get(MATRIX);
        MATRIX.rewind();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GL11.glLoadMatrix(MATRIX);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

    /** 只有一格，同 1.20.1：连着备份两次，第一次的就丢了。 */
    public static void backupProjectionMatrix() {
        read(GL11.GL_PROJECTION_MATRIX, SAVED_PROJECTION);
    }

    public static void restoreProjectionMatrix() {
        setProjectionMatrix(SAVED_PROJECTION, VertexSorting.ORTHOGRAPHIC_Z);
    }

    private static Matrix4f read(int which, Matrix4f into) {
        MATRIX.clear();
        GL11.glGetFloat(which, MATRIX);
        MATRIX.rewind();
        return into.set(MATRIX);
    }
}
