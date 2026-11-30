package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nonnull;
import java.util.Objects;

/**
 * 1.20.1 {@code RenderType} 的同名替身：顶点格式、图元、一套 GL 状态（{@link GlPreset}）。
 * <p>
 * 只当 {@link MultiBufferSource} 的分批键用：同一个对象攒进同一批，{@code endBatch} 时进状态、画、还原。
 * 本模组自建的几种在 {@link GlPresets} 里；别处要新的用 {@link #create}。
 * </p>
 */
public final class RenderType {

    private final String name;
    private final VertexFormat format;
    private final Mode mode;
    private final GlPreset state;
    private final int bufferSize;

    private RenderType(String name, VertexFormat format, Mode mode, int bufferSize, GlPreset state) {
        this.name = Objects.requireNonNull(name, "name");
        this.format = Objects.requireNonNull(format, "format");
        this.mode = Objects.requireNonNull(mode, "mode");
        this.bufferSize = bufferSize;
        this.state = Objects.requireNonNull(state, "state");
    }

    @Nonnull
    public static RenderType create(String name, VertexFormat format, Mode mode, int bufferSize, GlPreset state) {
        return new RenderType(name, format, mode, bufferSize, state);
    }

    /** 界面色块（1.20.1 {@code RenderType.gui()}）。 */
    @Nonnull
    public static RenderType gui() {
        return GlPresets.GUI;
    }

    /** 1.20.1 {@code RenderType.lightning()}：纯色、加色混合、不写深度。 */
    @Nonnull
    public static RenderType lightning() {
        return GlPresets.LIGHTNING;
    }

    /** 不透明实体、不剔除、丢掉 alpha ≤ 0.1 的像素（1.20.1 {@code entityCutoutNoCull}）。格式见 {@link GlPresets#ENTITY}。 */
    @Nonnull
    public static RenderType entityCutoutNoCull(@Nonnull ResourceLocation texture) {
        return GlPresets.entity(GlPresets.EntityKind.CUTOUT_NO_CULL, texture);
    }

    /** 半透明实体、不剔除、写深度（1.20.1 {@code entityTranslucent}）。 */
    @Nonnull
    public static RenderType entityTranslucent(@Nonnull ResourceLocation texture) {
        return GlPresets.entity(GlPresets.EntityKind.TRANSLUCENT, texture);
    }

    /** 半透明、不受光照、不写深度（1.20.1 {@code entityTranslucentEmissive}）。 */
    @Nonnull
    public static RenderType entityTranslucentEmissive(@Nonnull ResourceLocation texture) {
        return GlPresets.entity(GlPresets.EntityKind.TRANSLUCENT_EMISSIVE, texture);
    }

    /** 加色发光、不写深度、雾里熄灭（1.20.1 {@code eyes}）。 */
    @Nonnull
    public static RenderType eyes(@Nonnull ResourceLocation texture) {
        return GlPresets.entity(GlPresets.EntityKind.EYES, texture);
    }

    public String name() {
        return name;
    }

    public VertexFormat format() {
        return format;
    }

    public Mode mode() {
        return mode;
    }

    public GlPreset state() {
        return state;
    }

    public int bufferSize() {
        return bufferSize;
    }

    @Override
    public String toString() {
        return "RenderType[" + name + "]";
    }
}
