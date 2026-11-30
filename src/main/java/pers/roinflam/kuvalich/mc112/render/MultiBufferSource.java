package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.renderer.GlStateManager;

import javax.annotation.Nonnull;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 1.20.1 {@code MultiBufferSource} 的同名替身：按 {@link RenderType} 分批攒顶点，{@code endBatch} 时逐批进状态、画、还原。
 * 每种类型各有一块缓冲，取别的类型不会提前画掉前一批。批的先后 = 第一次取到它的先后。
 */
public interface MultiBufferSource {

    VertexConsumer getBuffer(RenderType type);

    /** 1.20.1 {@code MultiBufferSource.immediate(...)}：新的一组缓冲。 */
    @Nonnull
    static BufferSource immediate() {
        return new BufferSource();
    }

    /** 顶替 {@code Minecraft.renderBuffers().bufferSource()}：渲染线程共用的一组。用完记得 {@code endBatch}。 */
    @Nonnull
    static BufferSource shared() {
        return BufferSource.SHARED;
    }

    /**
     * 画的时候先把 GL 平移 (x, y, z)。实体渲染事件用：1.12.2 事件发出时 GL 还没挪到实体那里，
     * 1.20.1 的写法是顶点相对实体给的。
     */
    @Nonnull
    static BufferSource offset(double x, double y, double z) {
        BufferSource s = new BufferSource();
        s.offset = true;
        s.ox = x;
        s.oy = y;
        s.oz = z;
        return s;
    }

    final class BufferSource implements MultiBufferSource {

        static final BufferSource SHARED = new BufferSource();

        private final Map<RenderType, BufferBuilder> buffers = new LinkedHashMap<>();
        private boolean offset;
        private double ox;
        private double oy;
        private double oz;

        @Override
        public BufferBuilder getBuffer(@Nonnull RenderType type) {
            BufferBuilder b = buffers.get(type);
            if (b == null) {
                b = new BufferBuilder(Math.max(256, type.bufferSize()) * type.format().getNextOffset());
                buffers.put(type, b);
            }
            if (!b.building()) {
                b.begin(type.mode(), type.format());
            }
            return b;
        }

        public void endBatch() {
            for (Map.Entry<RenderType, BufferBuilder> e : buffers.entrySet()) {
                draw(e.getKey(), e.getValue());
            }
        }

        public void endBatch(@Nonnull RenderType type) {
            BufferBuilder b = buffers.get(type);
            if (b != null) {
                draw(type, b);
            }
        }

        /** 还有没画掉的顶点。 */
        public boolean hasPending() {
            for (BufferBuilder b : buffers.values()) {
                if (b.building()) {
                    return true;
                }
            }
            return false;
        }

        public void endLastBatch() {
            endBatch();
        }

        private void draw(RenderType type, BufferBuilder b) {
            if (!b.building()) {
                return;
            }
            BufferBuilder.RenderedBuffer rendered = b.end();
            if (rendered.isEmpty()) {
                rendered.release();
                return;
            }
            GlStateSnapshot s = type.state().enter();
            if (offset) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(ox, oy, oz);
            }
            try {
                BufferUploader.draw(rendered);
            } finally {
                if (offset) {
                    GlStateManager.popMatrix();
                }
                s.restore();
            }
        }
    }
}
