package pers.roinflam.kuvalich.mc112.render;

/**
 * 1.20.1 {@code LightTexture} 里打包光照值的那几个。低 16 位是方块光 × 16，高 16 位是天空光 × 16，
 * 和 1.12.2 的光照贴图坐标（0~240）是同一个刻度，{@link VertexConsumer#uv2(int)} 直接拆开用。
 */
public final class LightTexture {

    public static final int FULL_BRIGHT = 0xF000F0;
    public static final int FULL_SKY = 0xF00000;
    public static final int FULL_BLOCK = 0xF0;

    private LightTexture() {
    }

    public static int pack(int block, int sky) {
        return block << 4 | sky << 20;
    }

    public static int block(int packed) {
        return (packed & 0xFFFF) >> 4;
    }

    public static int sky(int packed) {
        return packed >> 20 & 0xFFFF;
    }
}
