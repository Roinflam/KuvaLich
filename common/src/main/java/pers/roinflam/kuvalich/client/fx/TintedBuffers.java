package pers.roinflam.kuvalich.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * 给一只生物的全部顶点乘上同一个颜色。
 *
 * <p>不用着色器颜色：那要在画这只前后各冲一次缓冲，Iris / Oculus 画生物时给的不是原版的 {@code BufferSource}，冲不了，
 * 等真正画的时候颜色早复位了。</p>
 */
public final class TintedBuffers implements MultiBufferSource {

    private final MultiBufferSource source;
    private final int r, g, b;

    public TintedBuffers(MultiBufferSource source, int rgb) {
        this.source = source;
        this.r = (rgb >> 16) & 0xFF;
        this.g = (rgb >> 8) & 0xFF;
        this.b = rgb & 0xFF;
    }

    /** 染色之后还要画不染色的东西时，拿回原来的缓冲源 */
    public static MultiBufferSource unwrap(MultiBufferSource buffers) {
        return buffers instanceof TintedBuffers t ? t.source : buffers;
    }

    // 每次给新的：附魔光效那种两份顶点一起写的，拿到同一个对象会抛错
    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return new Tinted(source.getBuffer(type), r, g, b);
    }

    private record Tinted(VertexConsumer out, int r, int g, int b) implements VertexConsumer {

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            out.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            out.color(red * r / 255, green * g / 255, blue * b / 255, alpha);
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            out.uv(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            out.overlayCoords(u, v);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            out.uv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            out.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            out.endVertex();
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
            out.defaultColor(red * r / 255, green * g / 255, blue * b / 255, alpha);
        }

        @Override
        public void unsetDefaultColor() {
            out.unsetDefaultColor();
        }

        @Override
        public void vertex(float x, float y, float z, float red, float green, float blue, float alpha,
                           float u, float v, int overlay, int light, float nx, float ny, float nz) {
            out.vertex(x, y, z, red * r / 255.0F, green * g / 255.0F, blue * b / 255.0F, alpha,
                    u, v, overlay, light, nx, ny, nz);
        }
    }
}
