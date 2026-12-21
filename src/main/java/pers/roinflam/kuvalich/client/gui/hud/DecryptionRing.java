package pers.roinflam.kuvalich.client.gui.hud;

import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.gui.requiem.GuiShapes;

import static pers.roinflam.kuvalich.client.gui.requiem.GuiShapes.argb;

/** 以正上方为零点的解密环。点列只在 HUD 渲染线程复用。 */
final class DecryptionRing {
    static final float RADIUS = .038F;
    static final float LABEL = .055F;
    static final float TOP = RADIUS * 1.15F;

    private static final float TAU = (float) (2 * Math.PI);
    private static final int GOLD = 0xFFDA93;
    private static final int IVORY = 0xFFF1CB;
    private static final float[] POINTS = new float[2 * 129];
    private static final float[] SEAL = {0,-.55F, .26F,-.07F, .26F,.15F, 0,.43F, -.26F,.15F, -.26F,-.07F};
    private static final float[] VEIN = {0,-.39F, .14F,-.05F, .14F,.10F, 0,.27F};

    private DecryptionRing() {}

    static void draw(GuiGraphics g, float x, float y, float radius, float lw, float progress,
                     float previous, float highlight, float unlock, float alpha, float frame) {
        if (alpha < .003F && frame < .003F) return;
        int red = blend(FxPalette.KUVA, GOLD, unlock);
        int pale = blend(FxPalette.KUVA_PALE, IVORY, unlock);
        float band = radius * .143F;
        float orbit = radius * .84F;
        float fine = Math.max(lw * .72F, radius * .033F);
        GuiShapes.begin(g);
        try {
            if (frame > .003F) {
                GuiShapes.ring(g, x, y, radius, fine, argb(GOLD, frame), 1);
            }
            if (alpha < .003F) return;

            GuiShapes.disc(g, x, y, radius * 1.035F, argb(0x080811, .89F * alpha));
            GuiShapes.ring(g, x, y, radius, fine, argb(0xD5B8AC, .47F * alpha), 1);
            GuiShapes.ring(g, x, y, orbit, band + fine * 1.7F, argb(0x060710, alpha), 1);
            GuiShapes.ring(g, x, y, orbit, band, argb(0x52424B, alpha), 1);
            GuiShapes.ring(g, x, y, .675F * radius, fine, argb(red, .40F * alpha), 1);
            GuiShapes.disc(g, x, y, .63F * radius, argb(FxPalette.KUVA_MIST, alpha * (.41F + .22F * highlight)));

            if (progress > 0) {
                GuiShapes.ring(g, x, y, orbit, band + fine * 2, argb(red, .29F * alpha), progress);
                GuiShapes.ring(g, x, y, orbit, band, argb(red, alpha), progress);
                GuiShapes.ring(g, x, y, orbit + band * .33F, fine, argb(pale, .54F * alpha), progress);
                if (highlight > 0 && previous < progress) {
                    arc(g, x, y, orbit, band, previous, progress, argb(IVORY, .89F * highlight * alpha));
                }
            }
            for (int i = 0; i < 12; i++) {
                float angle = TAU * (i / 12F);
                float dx = Mth.sin(angle) * radius;
                float dy = -Mth.cos(angle) * radius;
                boolean major = i % 3 == 0;
                float r = major ? 1.078F : 1F;
                GuiShapes.hairline(g, x + dx * .935F, y + dy * .935F, x + dx * r, y + dy * r,
                        major ? fine : fine * .68F, argb(pale, (major ? .9F : .48F) * alpha));
            }
            for (int i = -1; i <= 1; i += 2) {
                float dx = radius * i;
                GuiShapes.hairline(g, x + dx * 1.10F, y, x + dx * 1.49F, y, fine,
                        argb(pale, .87F * alpha), argb(pale, 0));
                GuiShapes.diamondFill(g, x + dx * 1.14F, y, .065F * radius, .10F * radius, argb(pale, alpha));
            }
            GuiShapes.diamondFill(g, x, y - radius, .063F * radius, .117F * radius, argb(IVORY, alpha));
            seal(g, x, y, radius, fine, red, pale, alpha);
            if (progress > 0 && progress < .9999F) {
                float px = x + Mth.sin(TAU * progress) * orbit;
                float py = y - Mth.cos(TAU * progress) * orbit;
                GuiShapes.disc(g, px, py, radius * (.15F + .07F * highlight), argb(red, alpha * .34F));
                GuiShapes.disc(g, px, py, radius * .094F, argb(IVORY, alpha));
                GuiShapes.disc(g, px, py, radius * .052F, argb(FxPalette.WHITE, alpha));
            }
        } finally {
            GuiShapes.end();
        }
    }

    private static void seal(GuiGraphics g, float x, float y, float r, float lw, int red, int pale, float alpha) {
        // 中央血滴的切面与护翼，空心保留在最亮的部分。
        for (int j = 0; j < SEAL.length; j += 2) {
            POINTS[j] = x + SEAL[j] * r;
            POINTS[j+1] = y + SEAL[j+1] * r;
        }
        GuiShapes.convexFill(g, POINTS, SEAL.length / 2, argb(red, .90F * alpha));
        GuiShapes.polyline(g, SEAL, SEAL.length / 2, true, x, y, r, lw, argb(pale, alpha));
        GuiShapes.polyline(g, VEIN, VEIN.length / 2, false, x, y, r, lw, argb(IVORY, .78F * alpha));
        GuiShapes.diamondFill(g, x, y + .07F * r, .089F * r, .146F * r, argb(0x260919, alpha));
        for (int i = -1; i <= 1; i += 2) {
            float dx = i * r;
            GuiShapes.hairline(g, x + dx * .49F, y - .20F * r, x + dx * .375F, y + .20F * r,
                    lw, argb(red, .5F * alpha), argb(pale, alpha));
            GuiShapes.hairline(g, x + dx * .375F, y + .20F * r, x + dx * .12F, y + .46F * r,
                    lw, argb(pale, alpha), argb(red, .54F * alpha));
        }
    }

    private static void arc(GuiGraphics g, float x, float y, float r, float w, float start, float end, int color) {
        int steps = Mth.clamp((int) Math.ceil((end - start) * 128), 1, 128);
        for (int i = 0; i <= steps; i++) {
            float angle = TAU * Mth.lerp(i / (float) steps, start, end);
            POINTS[2*i] = x + Mth.sin(angle) * r;
            POINTS[2*i+1] = y - Mth.cos(angle) * r;
        }
        GuiShapes.polyline(g, POINTS, steps + 1, false, w, color);
    }

    private static int blend(int from, int to, float t) {
        return Math.round(Mth.lerp(t, (from >> 16) & 255, (to >> 16) & 255)) << 16
                | Math.round(Mth.lerp(t, (from >> 8) & 255, (to >> 8) & 255)) << 8
                | Math.round(Mth.lerp(t, from & 255, to & 255));
    }
}
