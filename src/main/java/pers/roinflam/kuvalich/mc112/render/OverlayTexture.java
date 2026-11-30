package pers.roinflam.kuvalich.mc112.render;

/**
 * 1.20.1 {@code OverlayTexture} 的打包值，只为让调用点照原样编过。
 * 1.12.2：没有覆盖层贴图，受击变红由原版 {@code RenderLivingBase} 另外处理，{@code overlayCoords} 写进去的值不起作用。
 */
public final class OverlayTexture {

    public static final int NO_WHITE_U = 0;
    public static final int RED_OVERLAY_V = 3;
    public static final int WHITE_OVERLAY_V = 10;
    public static final int NO_OVERLAY = pack(NO_WHITE_U, WHITE_OVERLAY_V);

    private OverlayTexture() {
    }

    public static int u(float whiteOverlayProgress) {
        return (int) (whiteOverlayProgress * 15.0F);
    }

    public static int v(boolean hurt) {
        return hurt ? RED_OVERLAY_V : WHITE_OVERLAY_V;
    }

    public static int pack(int u, int v) {
        return u | v << 16;
    }

    public static int pack(float u, boolean hurt) {
        return pack(u(u), v(hurt));
    }
}
