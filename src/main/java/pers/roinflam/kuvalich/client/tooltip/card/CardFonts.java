package pers.roinflam.kuvalich.client.tooltip.card;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.render.GlPreset;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.render.TexEnv;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 卡内文字：模组自带的 Noto Sans SC 子集，在物理像素坐标里一比一画。字体没加载上时整张卡改用原版字体按整数倍放大。
 *
 * <p>1.12.2 没有 TTF 字体源，字形预先烘成 20、40 像素两档图集（{@code textures/gui/hover_card/glyph/}），
 * 字宽按 1.20.1 每个字号自己的 size 现算，和 1.20.1 逐位相同；字形按 f / 档位 缩放着画。
 * 一行里有图集没有的字时整行退原版字。</p>
 */
final class CardFonts {

    static final int MIN_SIZE = 9;
    static final int MAX_SIZE = 40;

    /** 画布相对屏幕的放大倍数，CardPainter 每次画之前设 */
    static int ss = 1;

    private static final Logger LOGGER = LogManager.getLogger();
    private static final int[] TIERS = {20, 40};
    private static final GlPreset TEXT_CUT = GlPresets.spec().alphaTest(true).alphaFunc(GL11.GL_GEQUAL, 0.1F);
    private static final char FORMAT = '§';

    /** 图集度量从哪儿读；测试里换成直接读资源目录 */
    interface Source {
        Reader open(String file) throws IOException;
    }

    static Source source = file -> CardTextures.open(CardTextures.rl("glyph/" + file));

    private static Face regular;
    private static Face bold;
    private static boolean loadFailed;

    private CardFonts() {
    }

    /** 一份字重：每个字的字体单位 advance、9～40 号各自的 size，加上两档图集 */
    static final class Face {
        final Map<Integer, Integer> units = new HashMap<>();
        final float[] scale = new float[MAX_SIZE + 1];
        final Tier[] tiers = new Tier[TIERS.length];

        boolean has(int cp) {
            return units.containsKey(cp);
        }

        /** 1.20.1 TrueTypeGlyphProvider 的 advance：字体单位 × (size / (ascent − descent))，全用 float */
        float advance(int cp, int f) {
            return units.get(cp) * scale[f];
        }

        Tier tier(int f) {
            return f <= TIERS[0] ? tiers[0] : tiers[1];
        }
    }

    static final class Tier {
        final int px;
        final ResourceLocation tex;
        final float texW;
        final float texH;
        /** 码位 → bearingX, bearingY, u, v, w, h（这一档像素下的） */
        final Map<Integer, float[]> glyphs = new HashMap<>();

        Tier(int px, ResourceLocation tex, float texW, float texH) {
            this.px = px;
            this.tex = tex;
            this.texW = texW;
            this.texH = texH;
        }
    }

    static void reset() {
        regular = null;
        bold = null;
        loadFailed = false;
    }

    private static boolean ensureLoaded() {
        if (regular != null) {
            return true;
        }
        if (loadFailed) {
            return false;
        }
        try {
            Face r = loadFace("r");
            Face b = loadFace("b");
            regular = r;
            bold = b;
            return true;
        } catch (Exception e) {
            LOGGER.warn("Failed to read hover card glyph atlas; falling back to the vanilla font", e);
            loadFailed = true;
            return false;
        }
    }

    private static Face loadFace(String weight) throws IOException {
        Face face = new Face();
        for (int i = 0; i < TIERS.length; i++) {
            int px = TIERS[i];
            JsonObject root;
            try (Reader reader = source.open(weight + px + ".json")) {
                root = new JsonParser().parse(reader).getAsJsonObject();
            }
            Tier t = new Tier(px, CardTextures.rl("glyph/" + weight + px + ".png"),
                    root.get("width").getAsFloat(), root.get("height").getAsFloat());
            boolean first = i == 0;
            if (first) {
                int min = root.get("minSize").getAsInt();
                float unitsHeight = (float) root.get("unitsHeight").getAsInt();
                JsonArray sizes = root.getAsJsonArray("sizes");
                for (int f = MIN_SIZE; f <= MAX_SIZE; f++) {
                    face.scale[f] = sizes.get(f - min).getAsFloat() / unitsHeight;
                }
            }
            for (JsonElement e : root.getAsJsonArray("glyphs")) {
                JsonArray g = e.getAsJsonArray();
                int cp = g.get(0).getAsInt();
                if (first) {
                    face.units.put(cp, g.get(1).getAsInt());
                }
                t.glyphs.put(cp, new float[]{g.get(3).getAsFloat(), g.get(4).getAsFloat(), g.get(5).getAsFloat(),
                        g.get(6).getAsFloat(), g.get(7).getAsFloat(), g.get(8).getAsFloat()});
            }
            face.tiers[i] = t;
        }
        return face;
    }

    private static Face face(boolean b) {
        return b ? bold : regular;
    }

    /** 和 1.20.1 StringSplitter 一样逐字累加 float；§ 和它后面那个字是格式码，不占宽 */
    private static float advanceSum(Face face, String text, int f) {
        float w = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == FORMAT) {
                if (i >= text.length()) {
                    break;
                }
                i += Character.charCount(text.codePointAt(i));
                continue;
            }
            w += face.advance(cp, f);
        }
        return w;
    }

    private static float vanillaWidth(String text) {
        return Font.get().getSplitter().stringWidth(text);
    }

    /**
     * 一行文字在某个字号下的画法。排版时建好，每帧直接画，不再分配。
     */
    static final class Run {
        final String text;
        final int f;
        final boolean bold;
        final boolean fallback;
        /** 两倍字号，画布放大两倍时用；字号太大或太小时为 0 */
        final int hiF;
        /** 实际用的字体字号与放大倍数 */
        final float scale;
        final int width;

        Run(String text, int f, boolean bold, boolean fallback) {
            this.text = text;
            this.f = f;
            this.bold = bold;
            // 图集缺字时整行退原版字，不像 1.20.1 那样单个字落到原版字体
            this.fallback = fallback || !covers(text, bold);
            if (this.fallback) {
                this.scale = Math.max(1, Math.round(f / 9.0F));
                this.hiF = 0;
                this.width = Math.round(vanillaWidth(text) * scale);
            } else {
                int af = Math.min(f, MAX_SIZE);
                this.scale = f / (float) af;
                // 宽度仍按一倍字号量，排版和不放大时一样
                this.hiF = f >= MIN_SIZE && f * 2 <= MAX_SIZE ? f * 2 : 0;
                this.width = (int) Math.ceil(advanceSum(face(bold), text, af) * scale);
            }
        }

        /**
         * 画在字盒顶 {@code boxTop}（物理像素），字盒高 f，汉字墨迹在盒内上下居中。
         * MC 的 ttf 字形墨迹中线在绘制 y 下 0.73 × 字形字号 − 3，这 3 像素不随字号变，缩放着画时要跟着乘。
         * 卡字体的字经 {@link CardDraw} 画，坐标带它的 (ox, oy)；退回原版字体时走 {@code g}，平移由调用方推好。
         */
        void draw(GuiGraphics g, int x, int boxTop, int rgb, float alpha) {
            if (alpha < 0.02F) {
                return;
            }
            int a = Math.max(4, Math.min(255, Math.round(alpha * 255)));
            boolean hi = ss == 2 && hiF != 0;
            float y;
            if (fallback) {
                y = boxTop + Math.round((f - 7 * scale) / 2.0F);
            } else {
                // 差半像素时往上偏
                y = Math.round(boxTop + (f - 1) / 2.0F - 0.73F * f + 3 * (hi ? 0.5F : scale) - 0.01F);
            }
            if (fallback) {
                CardDraw.blendNormal();
                int color = (a << 24) | (rgb & 0xFFFFFF);
                Font font = Font.get();
                if (scale == 1.0F) {
                    g.drawString(font, text, x, (int) y, color, false);
                } else {
                    g.pose().pushPose();
                    g.pose().translate(x, y, 0);
                    g.pose().scale(scale, scale, 1);
                    g.drawString(font, text, 0, 0, color, false);
                    g.pose().popPose();
                }
            } else if (hi) {
                glyphs(text, hiF, bold, x, y, 0.5F, rgb, a);
            } else if (scale == 1.0F) {
                glyphs(text, f, bold, x, (int) y, 1, rgb, a);
            } else {
                glyphs(text, Math.min(f, MAX_SIZE), bold, x, y, scale, rgb, a);
            }
        }
    }

    /**
     * 照 1.20.1 Font 的画法排字：笔位逐字累加 advance，字形左上 = 笔位 + bearing，顶边再减 3，整串以 (x, y) 为原点放大 s 倍。
     * 1.20.1 的 ttf 字形是亮度贴图（rgb 也乘覆盖率）、丢掉 alpha &lt; 0.1 的片元，这里用纹理合成和 alpha 测试照做。
     */
    private static void glyphs(String text, int f, boolean b, float x, float y, float s, int rgb, int alpha) {
        Face face = face(b);
        Tier t = face.tier(f);
        float k = f / (float) t.px;
        float a = alpha / 255.0F;
        CardDraw.blendNormal();
        CardDraw.texture(t.tex, false);
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        // 纹理合成 GlPresets 里没有：rgb = 贴图 alpha × 顶点色，alpha = 贴图 alpha × 顶点 alpha；画完整套还原
        TexEnv env = TexEnv.capture();
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL11.GL_TEXTURE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB, GL11.GL_SRC_ALPHA);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_RGB, GL13.GL_PRIMARY_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL11.GL_TEXTURE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_ALPHA, GL11.GL_SRC_ALPHA);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_ALPHA, GL13.GL_PRIMARY_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_ALPHA, GL11.GL_SRC_ALPHA);
        GlStateSnapshot cut = TEXT_CUT.enter();
        try {
            float pen = 0;
            for (int i = 0; i < text.length(); ) {
                int cp = text.codePointAt(i);
                i += Character.charCount(cp);
                if (cp == FORMAT) {
                    if (i >= text.length()) {
                        break;
                    }
                    i += Character.charCount(text.codePointAt(i));
                    continue;
                }
                float[] g = t.glyphs.get(cp);
                if (g != null && g[4] > 0 && g[5] > 0) {
                    float l = x + s * (pen + g[0] * k), tp = y + s * (g[1] * k - 3);
                    CardDraw.blit(l, tp, l + s * g[4] * k, tp + s * g[5] * k,
                            g[2] / t.texW, g[3] / t.texH, (g[2] + g[4]) / t.texW, (g[3] + g[5]) / t.texH, rgb, a);
                }
                pen += face.advance(cp, f);
            }
            CardDraw.flush();
        } finally {
            cut.restore();
            env.restore();
        }
    }

    /** 图集读上了没有；没读上整张卡退原版字体 */
    static boolean available() {
        return ensureLoaded();
    }

    /** 这串字是不是都在卡字体（常规字重）里 */
    static boolean covers(String text) {
        return covers(text, false);
    }

    static boolean covers(String text, boolean b) {
        if (!ensureLoaded()) {
            return false;
        }
        Face face = face(b);
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == FORMAT) {
                if (i >= text.length()) {
                    break;
                }
                i += Character.charCount(text.codePointAt(i));
                continue;
            }
            if (!face.has(cp)) {
                return false;
            }
        }
        return true;
    }

    static int width(String text, int f, boolean bold, boolean fallback) {
        if (fallback || !covers(text, bold)) {
            return Math.round(vanillaWidth(text) * Math.max(1, Math.round(f / 9.0F)));
        }
        int af = Math.min(f, MAX_SIZE);
        float w = advanceSum(face(bold), text, af);
        return (int) Math.ceil(w * f / (float) af);
    }

    // ---------------------------------------------------------------- 均匀折行

    private static boolean isCjk(char c) {
        Character.UnicodeBlock b = Character.UnicodeBlock.of(c);
        return b == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || b == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                || b == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS
                || b == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
                || b == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
                || b == Character.UnicodeBlock.HIRAGANA
                || b == Character.UnicodeBlock.KATAKANA;
    }

    /** 可断开的位置：空格后、连字符后、汉字前后。拉丁字母和数字连在一起不拆。 */
    private static List<Integer> breakPoints(String s) {
        List<Integer> out = new ArrayList<>();
        for (int i = 1; i < s.length(); i++) {
            char a = s.charAt(i - 1), b = s.charAt(i);
            if (a == ' ' || a == '-' || isCjk(a) || isCjk(b)) {
                if (b != ' ' && !isClosingPunct(b)) {
                    out.add(i);
                }
            }
        }
        return out;
    }

    private static boolean isClosingPunct(char c) {
        return "，。、；：！？）」』】,.;:!?)%".indexOf(c) >= 0;
    }

    /**
     * 先试一行；放不下就试两行、三行……在可断开处分配，使最长一行最短。
     * 单个词本身比可用宽度还宽时照样放（会超出），不拆词。
     */
    static List<String> wrapEven(String text, int maxW, int f, boolean bold, boolean fallback) {
        List<String> one = new ArrayList<>(1);
        String t = text.trim();
        if (t.isEmpty() || width(t, f, bold, fallback) <= maxW) {
            one.add(t);
            return one;
        }
        List<Integer> bp = breakPoints(t);
        int m = bp.size() + 2;
        int[] cut = new int[m];
        cut[0] = 0;
        for (int i = 0; i < bp.size(); i++) {
            cut[i + 1] = bp.get(i);
        }
        cut[m - 1] = t.length();
        // seg[i][j]：从第 i 个断点到第 j 个断点这一段的宽度
        int[][] seg = new int[m][m];
        for (int i = 0; i < m; i++) {
            for (int j = i + 1; j < m; j++) {
                seg[i][j] = width(t.substring(cut[i], cut[j]).trim(), f, bold, fallback);
            }
        }
        List<String> best = null;
        int maxLines = Math.min(m - 1, 12);
        for (int n = 2; n <= maxLines; n++) {
            // dp[k][j]：前 j 个断点分成 k 行时最长一行的最小值
            int[][] dp = new int[n + 1][m];
            int[][] from = new int[n + 1][m];
            for (int[] row : dp) {
                java.util.Arrays.fill(row, Integer.MAX_VALUE);
            }
            dp[0][0] = 0;
            for (int k = 1; k <= n; k++) {
                for (int j = 1; j < m; j++) {
                    for (int i = k - 1; i < j; i++) {
                        if (dp[k - 1][i] == Integer.MAX_VALUE) {
                            continue;
                        }
                        int v = Math.max(dp[k - 1][i], seg[i][j]);
                        if (v < dp[k][j]) {
                            dp[k][j] = v;
                            from[k][j] = i;
                        }
                    }
                }
            }
            List<String> lines = new ArrayList<>(n);
            int j = m - 1;
            for (int k = n; k >= 1; k--) {
                int i = from[k][j];
                lines.add(0, t.substring(cut[i], cut[j]).trim());
                j = i;
            }
            best = lines;
            if (dp[n][m - 1] <= maxW) {
                break;
            }
        }
        return best != null ? best : one;
    }
}
