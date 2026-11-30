package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.renderer.Tessellator;

import javax.annotation.Nonnull;

/** 1.20.1 {@code Tesselator} 的同名替身，共用原版 {@code Tessellator} 的缓冲。只在渲染线程用。 */
public final class Tesselator {

    private static final Tesselator INSTANCE = new Tesselator();

    private final BufferBuilder builder = new BufferBuilder(Tessellator.getInstance().getBuffer());

    private Tesselator() {
    }

    @Nonnull
    public static Tesselator getInstance() {
        return INSTANCE;
    }

    @Nonnull
    public BufferBuilder getBuilder() {
        return builder;
    }

    /** 结束并画出。 */
    public void end() {
        BufferUploader.drawWithShader(builder.end());
    }
}
