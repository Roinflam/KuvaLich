package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 包住 1.12.2 的 {@code BufferBuilder}，给出 1.20.1 的写法。
 * <p>
 * 1.12.2 必须按格式里元素的先后调 {@code pos / tex / color / lightmap / normal}，1.20.1 的调用点不讲究先后
 * （{@code POSITION_COLOR_TEX} 那种写法在 1.12.2 只有 {@code POSITION_TEX_COLOR}）。这里先把一个顶点的各元素存下，
 * {@link #endVertex()} 时按格式的先后写出去，调用点不用重排。格式里没有的元素丢掉。
 * </p>
 * <p>
 * 顶点色乘上 {@link RenderSystem#setShaderColor} 设的颜色（1.20.1 的着色器都乘 ColorModulator）。
 * 1.12.2：是写顶点那一刻乘，1.20.1 是画的那一刻乘；中途改颜色的调用点要留意。
 * </p>
 */
public final class BufferBuilder implements VertexConsumer {

    private static final int E_POSITION = 0;
    private static final int E_COLOR = 1;
    private static final int E_UV0 = 2;
    private static final int E_UV2 = 3;
    private static final int E_NORMAL = 4;
    private static final int E_SKIP = 5;

    private static final Map<VertexFormat, int[]> ORDERS = new IdentityHashMap<>();

    private final net.minecraft.client.renderer.BufferBuilder target;
    private int[] order = new int[0];
    private VertexFormat format;
    private Mode mode = Mode.QUADS;
    private boolean building;

    private double x;
    private double y;
    private double z;
    private int r = 255;
    private int g = 255;
    private int b = 255;
    private int a = 255;
    private float u;
    private float v;
    private int blockLight;
    private int skyLight;
    private float nx;
    private float ny = 1.0F;
    private float nz;

    public BufferBuilder(@Nonnull net.minecraft.client.renderer.BufferBuilder target) {
        this.target = target;
    }

    public BufferBuilder(int capacity) {
        this(new net.minecraft.client.renderer.BufferBuilder(capacity));
    }

    @Nonnull
    public net.minecraft.client.renderer.BufferBuilder unwrap() {
        return target;
    }

    public void begin(@Nonnull Mode mode, @Nonnull VertexFormat format) {
        if (building) {
            throw new IllegalStateException("Already building!");
        }
        this.mode = mode;
        this.format = format;
        this.order = orderOf(format);
        target.begin(mode.glMode, format);
        building = true;
    }

    public boolean building() {
        return building;
    }

    public Mode mode() {
        return mode;
    }

    public VertexFormat format() {
        return format;
    }

    /** 结束写入。返回值交给 {@link BufferUploader#drawWithShader} 画。 */
    @Nonnull
    public RenderedBuffer end() {
        if (!building) {
            throw new IllegalStateException("Not building!");
        }
        building = false;
        target.finishDrawing();
        return new RenderedBuffer(this);
    }

    /** 一个顶点都没写就丢掉并返回 null（同 1.20.1）。 */
    @Nullable
    public RenderedBuffer endOrDiscardIfEmpty() {
        if (building && target.getVertexCount() == 0) {
            discard();
            return null;
        }
        return end();
    }

    /** 没画就丢掉已写的顶点。 */
    public void discard() {
        if (building) {
            building = false;
            target.finishDrawing();
        }
        target.reset();
    }

    @Override
    public BufferBuilder vertex(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    @Override
    public BufferBuilder color(int r, int g, int b, int a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
    }

    @Override
    public BufferBuilder color(float r, float g, float b, float a) {
        return color((int) (r * 255.0F), (int) (g * 255.0F), (int) (b * 255.0F), (int) (a * 255.0F));
    }

    @Override
    public BufferBuilder color(int argb) {
        return color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24);
    }

    @Override
    public BufferBuilder uv(float u, float v) {
        this.u = u;
        this.v = v;
        return this;
    }

    @Override
    public BufferBuilder overlayCoords(int u, int v) {
        return this;
    }

    @Override
    public BufferBuilder uv2(int u, int v) {
        blockLight = u;
        skyLight = v;
        return this;
    }

    @Override
    public BufferBuilder uv2(int packed) {
        return uv2(packed & 0xFFFF, packed >> 16 & 0xFFFF);
    }

    @Override
    public BufferBuilder normal(float x, float y, float z) {
        nx = x;
        ny = y;
        nz = z;
        return this;
    }

    @Override
    public void endVertex() {
        if (!building) {
            throw new IllegalStateException("Not building!");
        }
        for (int e : order) {
            switch (e) {
                case E_POSITION:
                    target.pos(x, y, z);
                    break;
                case E_COLOR:
                    if (RenderSystem.isWhite()) {
                        target.color(r, g, b, a);
                    } else {
                        float[] c = RenderSystem.getShaderColor();
                        target.color((int) (r * c[0]), (int) (g * c[1]), (int) (b * c[2]), (int) (a * c[3]));
                    }
                    break;
                case E_UV0:
                    target.tex(u, v);
                    break;
                case E_UV2:
                    // 1.12.2 的 lightmap(天空, 方块)，和原版粒子的调法一致
                    target.lightmap(skyLight, blockLight);
                    break;
                case E_NORMAL:
                    target.normal(nx, ny, nz);
                    break;
                default:
                    break;
            }
        }
        target.endVertex();
    }

    /** 按格式里元素的先后排出要调的写法；补位元素 1.12.2 会自己跳过，不列。 */
    static int[] orderOf(VertexFormat format) {
        synchronized (ORDERS) {
            int[] cached = ORDERS.get(format);
            if (cached != null) {
                return cached;
            }
            List<VertexFormatElement> elements = format.getElements();
            int[] out = new int[elements.size()];
            int n = 0;
            for (VertexFormatElement el : elements) {
                int code;
                switch (el.getUsage()) {
                    case POSITION:
                        code = E_POSITION;
                        break;
                    case COLOR:
                        code = E_COLOR;
                        break;
                    case UV:
                        code = el.getIndex() == 0 ? E_UV0 : E_UV2;
                        break;
                    case NORMAL:
                        code = E_NORMAL;
                        break;
                    default:
                        code = E_SKIP;
                        break;
                }
                if (code != E_SKIP) {
                    out[n++] = code;
                }
            }
            int[] result = java.util.Arrays.copyOf(out, n);
            ORDERS.put(format, result);
            return result;
        }
    }

    static boolean hasUv0(VertexFormat format) {
        for (int e : orderOf(format)) {
            if (e == E_UV0) {
                return true;
            }
        }
        return false;
    }

    static boolean hasColor(VertexFormat format) {
        for (int e : orderOf(format)) {
            if (e == E_COLOR) {
                return true;
            }
        }
        return false;
    }

    /** {@link #end()} 的结果，1.20.1 {@code BufferBuilder.RenderedBuffer} 的同名替身。 */
    public static final class RenderedBuffer {
        private final BufferBuilder source;

        private RenderedBuffer(BufferBuilder source) {
            this.source = source;
        }

        public BufferBuilder source() {
            return source;
        }

        public boolean isEmpty() {
            return source.target.getVertexCount() == 0;
        }

        /** 不画，丢掉。 */
        public void release() {
            source.target.reset();
        }
    }
}
