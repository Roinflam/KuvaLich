package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.vertex.VertexFormat;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;

import javax.annotation.Nonnull;

/**
 * 1.20.1 {@code BufferUploader} 的同名替身。
 * <p>
 * 1.20.1 画的时候由着色器决定用不用贴图、怎么丢透明片元；固定管线下按顶点格式补上这几项，画完还原：
 * 没有贴图坐标的格式临时关贴图，带颜色的临时平滑着色；alpha 测试临时改成只丢全透明
 * （1.20.1 的 position_color、position_tex、position_tex_color 只丢 a = 0，1.12.2 默认丢 a &lt; 0.1，
 * 很淡的色块、预模糊的软边、乘了低透明度的贴图会整片没了）。只有位置的格式不动。
 * </p>
 */
public final class BufferUploader {

    private static final WorldVertexBufferUploader UPLOADER = new WorldVertexBufferUploader();
    private static final GlPreset COLOR_ONLY = GlPresets.spec().texture(false).smooth().alphaFunc(GL11.GL_GREATER, 0.0F);
    private static final GlPreset TEX_COLOR = GlPresets.spec().texture(true).smooth().alphaFunc(GL11.GL_GREATER, 0.0F);
    private static final GlPreset TEX_ONLY = GlPresets.spec().texture(true).alphaFunc(GL11.GL_GREATER, 0.0F);
    private static final GlPreset POSITION_ONLY = GlPresets.spec().texture(false);

    private BufferUploader() {
    }

    public static void drawWithShader(@Nonnull BufferBuilder.RenderedBuffer buffer) {
        draw(buffer);
    }

    public static void draw(@Nonnull BufferBuilder.RenderedBuffer buffer) {
        net.minecraft.client.renderer.BufferBuilder raw = buffer.source().unwrap();
        if (raw.getVertexCount() == 0) {
            raw.reset();
            return;
        }
        GuiGraphics.flushPending();
        GlStateSnapshot s = presetFor(raw.getVertexFormat()).enter();
        try {
            UPLOADER.draw(raw);
        } finally {
            s.restore();
        }
    }

    static GlPreset presetFor(VertexFormat format) {
        boolean uv = BufferBuilder.hasUv0(format);
        boolean color = BufferBuilder.hasColor(format);
        if (uv) {
            return color ? TEX_COLOR : TEX_ONLY;
        }
        return color ? COLOR_ONLY : POSITION_ONLY;
    }
}
