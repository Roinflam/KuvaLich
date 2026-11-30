package pers.roinflam.kuvalich.mc112.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.FormattedCharSequence;
import pers.roinflam.kuvalich.mc112.text.FormattedText;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.text.Style;
import pers.roinflam.kuvalich.mc112.text.TextColor;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * 1.20.1 {@code Font} 的同名替身，包住原版 {@link FontRenderer}。
 * <p>
 * 富文本按「段」画：同一样式的连续字符一段，颜色取样式里的 RGB（自己画时不就近取 16 色），粗斜体、下划线、删除线、
 * 乱码转成 § 码交给原版；段宽用原版的 {@code getStringWidth} 累加。
 * </p>
 * <p>
 * 1.12.2：选中文等语言时原版会强制所有字都用 Unicode 字形，连数字和字母的宽度都变。这里每次量宽、画字都临时把
 * Unicode 开关设成玩家「强制 Unicode 字体」那一项：数字字母走默认字形，汉字照样落到 Unicode 字形，和 1.20.1 一样，
 * 像素对齐的常量不用重定。用完原样还原，原版控件里的字不受影响。
 * </p>
 */
public final class Font {

    private static final ResourceLocation PIXEL_FONT = new ResourceLocation("kuvalich", "hud");

    private static Font instance;

    public final int lineHeight;
    private final Minecraft mc;
    private final FontRenderer renderer;
    private final StringSplitter splitter = new StringSplitter();

    private Font(Minecraft mc, FontRenderer renderer) {
        this.mc = mc;
        this.renderer = renderer;
        this.lineHeight = renderer.FONT_HEIGHT;
    }

    /** 原版字体（{@code Minecraft.font}）。 */
    @Nonnull
    public static Font get() {
        Minecraft mc = Minecraft.getMinecraft();
        Font f = instance;
        if (f == null || f.renderer != mc.fontRenderer) {
            f = new Font(mc, mc.fontRenderer);
            instance = f;
        }
        return f;
    }

    /** 包另一个 {@link FontRenderer}（物品自带的字体等）。 */
    @Nonnull
    public static Font of(@Nonnull FontRenderer renderer) {
        return renderer == Minecraft.getMinecraft().fontRenderer ? get() : new Font(Minecraft.getMinecraft(), renderer);
    }

    @Nonnull
    public FontRenderer renderer() {
        return renderer;
    }

    public boolean isBidirectional() {
        return false;
    }

    @Nonnull
    public StringSplitter getSplitter() {
        return splitter;
    }

    // 开关

    private boolean begin() {
        boolean prev = renderer.getUnicodeFlag();
        renderer.setUnicodeFlag(mc.gameSettings.forceUnicodeFont);
        return prev;
    }

    private void end(boolean prev) {
        renderer.setUnicodeFlag(prev);
    }

    // 1.20.1 的读数字体（kuvalich:hud）只有像素字形，强制 Unicode 时也不换
    private void unicodeFor(Style style) {
        renderer.setUnicodeFlag(mc.gameSettings.forceUnicodeFont && !PIXEL_FONT.equals(style.getFont()));
    }

    // 宽度

    public int width(@Nullable String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        boolean prev = begin();
        try {
            return renderer.getStringWidth(text);
        } finally {
            end(prev);
        }
    }

    public int width(@Nonnull FormattedText text) {
        return widthOf(runs(text));
    }

    public int width(@Nonnull FormattedCharSequence text) {
        return widthOf(runs(text));
    }

    private int widthOf(List<Run> runs) {
        if (runs.isEmpty()) {
            return 0;
        }
        boolean prev = begin();
        try {
            int w = 0;
            for (Run r : runs) {
                unicodeFor(r.style);
                w += renderer.getStringWidth(r.legacy());
            }
            return w;
        } finally {
            end(prev);
        }
    }

    /** 一个码位的宽度（带粗体时加 1，同原版）。 */
    int charWidth(int codepoint, boolean bold) {
        int w;
        if (codepoint < 0x10000) {
            w = renderer.getCharWidth((char) codepoint);
        } else {
            w = renderer.getStringWidth(new String(Character.toChars(codepoint)));
        }
        if (w < 0) {
            return 0;
        }
        return bold && w > 0 ? w + 1 : w;
    }

    // 截断、换行

    public String plainSubstrByWidth(@Nonnull String text, int maxWidth) {
        return plainSubstrByWidth(text, maxWidth, false);
    }

    public String plainSubstrByWidth(@Nonnull String text, int maxWidth, boolean tail) {
        boolean prev = begin();
        try {
            return renderer.trimStringToWidth(text, maxWidth, tail);
        } finally {
            end(prev);
        }
    }

    @Nonnull
    public FormattedText substrByWidth(@Nonnull FormattedText text, int maxWidth) {
        return splitter.headByWidth(text, maxWidth);
    }

    /** 按宽度换行（在最后一个空格处断，没有空格就在字中间断；{@code \n} 强制换行），同 1.20.1。 */
    @Nonnull
    public List<FormattedCharSequence> split(@Nonnull FormattedText text, int maxWidth) {
        List<List<Glyph>> lines = splitter.wrap(glyphs(text), maxWidth);
        List<FormattedCharSequence> out = new ArrayList<>(lines.size());
        for (List<Glyph> line : lines) {
            out.add(sequence(line));
        }
        return out;
    }

    public int wordWrapHeight(@Nonnull String text, int maxWidth) {
        return lineHeight * splitter.wrap(glyphs(FormattedText.of(text)), maxWidth).size();
    }

    public int wordWrapHeight(@Nonnull FormattedText text, int maxWidth) {
        return lineHeight * splitter.wrap(glyphs(text), maxWidth).size();
    }

    // 画

    /** 用当前 GL 矩阵画，返回结束 x（带阴影再加 1，同 1.20.1）。不改混合以外的状态。 */
    public int draw(@Nullable String text, float x, float y, int color, boolean shadow) {
        if (text == null || text.isEmpty()) {
            return (int) x + (shadow ? 1 : 0);
        }
        return drawRuns(Collections.singletonList(new Run(text, Style.EMPTY)), x, y, color, shadow);
    }

    public int draw(@Nonnull FormattedCharSequence text, float x, float y, int color, boolean shadow) {
        return drawRuns(runs(text), x, y, color, shadow);
    }

    public int draw(@Nonnull FormattedText text, float x, float y, int color, boolean shadow) {
        return drawRuns(runs(text), x, y, color, shadow);
    }

    /**
     * 1.20.1 {@code drawInBatch}：乘上 {@code matrix} 当场画（1.12.2 没有字体的批，{@code buffers} 不用）。
     * {@link DisplayMode#SEE_THROUGH} 关深度测试，{@link DisplayMode#POLYGON_OFFSET} 开多边形偏移；
     * {@code backgroundColor} 不为 0 时先画底色块；{@code packedLight} 不用（字一律全亮）。
     */
    public int drawInBatch(@Nullable String text, float x, float y, int color, boolean shadow, @Nonnull Matrix4f matrix,
                           @Nullable MultiBufferSource buffers, @Nonnull DisplayMode mode, int backgroundColor, int packedLight) {
        List<Run> runs = text == null || text.isEmpty() ? Collections.emptyList()
                : Collections.singletonList(new Run(text, Style.EMPTY));
        return drawInBatchRuns(runs, x, y, color, shadow, matrix, mode, backgroundColor);
    }

    public int drawInBatch(@Nonnull Component text, float x, float y, int color, boolean shadow, @Nonnull Matrix4f matrix,
                           @Nullable MultiBufferSource buffers, @Nonnull DisplayMode mode, int backgroundColor, int packedLight) {
        return drawInBatchRuns(runs(text), x, y, color, shadow, matrix, mode, backgroundColor);
    }

    public int drawInBatch(@Nonnull FormattedCharSequence text, float x, float y, int color, boolean shadow,
                           @Nonnull Matrix4f matrix, @Nullable MultiBufferSource buffers, @Nonnull DisplayMode mode,
                           int backgroundColor, int packedLight) {
        return drawInBatchRuns(runs(text), x, y, color, shadow, matrix, mode, backgroundColor);
    }

    private int drawInBatchRuns(List<Run> runs, float x, float y, int color, boolean shadow, Matrix4f matrix,
                                DisplayMode mode, int backgroundColor) {
        GuiGraphics.flushPending();
        PoseStack.glPush(matrix);
        boolean depthOff = mode == DisplayMode.SEE_THROUGH;
        boolean offset = mode == DisplayMode.POLYGON_OFFSET;
        try {
            if (depthOff) {
                GlStateManager.disableDepth();
            }
            if (offset) {
                GlStateManager.enablePolygonOffset();
                GlStateManager.doPolygonOffset(-1.0F, -10.0F);
            }
            if (backgroundColor != 0 && !runs.isEmpty()) {
                int w = widthOf(runs);
                GuiGraphics.fillRaw(x - 1, y - 1, x + w + 1, y + lineHeight, 0.01F, backgroundColor);
            }
            return drawRuns(runs, x, y, color, shadow);
        } finally {
            if (offset) {
                GlStateManager.doPolygonOffset(0.0F, 0.0F);
                GlStateManager.disablePolygonOffset();
            }
            if (depthOff) {
                GlStateManager.enableDepth();
            }
            PoseStack.glPop();
        }
    }

    /**
     * 逐段画。1.20.1 的字走半透明混合，画完关混合；这里照做，不然半透明的字在没开混合的地方画成实心。
     */
    private int drawRuns(List<Run> runs, float x, float y, int color, boolean shadow) {
        int base = adjustColor(color);
        if (runs.isEmpty()) {
            return (int) x + (shadow ? 1 : 0);
        }
        GuiGraphics.flushPending();
        boolean prev = begin();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        // 1.12.2：同一 z 的底色是 CPU 上乘好矩阵再画的，字走 GL 矩阵，两条路算出的深度能差一两个精度单位，
        // LEQUAL 也会把字判到底色后面（整段字不见）。往镜头挪几个单位，比界面上 1 个 z 小几个数量级
        boolean offset = !GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_FILL);
        if (offset) {
            GlStateManager.enablePolygonOffset();
            GlStateManager.doPolygonOffset(0.0F, -4.0F);
        }
        try {
            float cx = x;
            for (Run r : runs) {
                int c = base;
                TextColor tc = r.style.getColor();
                if (tc != null) {
                    c = (base & 0xFF000000) | (tc.getValue() & 0xFFFFFF);
                }
                c = RenderSystem.modulate(c);
                unicodeFor(r.style);
                String s = r.legacy();
                renderer.drawString(s, cx, y, c, shadow);
                cx += renderer.getStringWidth(s);
            }
            return (int) cx + (shadow ? 1 : 0);
        } finally {
            if (offset) {
                GlStateManager.doPolygonOffset(0.0F, 0.0F);
                GlStateManager.disablePolygonOffset();
            }
            GlStateManager.disableBlend();
            end(prev);
            RenderSystem.restoreGlColor();
        }
    }

    /** 透明度位全 0 的颜色当不透明（1.20.1、1.12.2 都这么做）。 */
    static int adjustColor(int color) {
        return (color & 0xFC000000) == 0 ? color | 0xFF000000 : color;
    }

    // 段

    static final class Run {
        final String text;
        final Style style;

        Run(String text, Style style) {
            this.text = text;
            this.style = style;
        }

        String legacy() {
            Style s = style;
            if (!s.isBold() && !s.isItalic() && !s.isUnderlined() && !s.isStrikethrough() && !s.isObfuscated()) {
                return text;
            }
            StringBuilder sb = new StringBuilder(text.length() + 10);
            if (s.isObfuscated()) {
                sb.append("§k");
            }
            if (s.isBold()) {
                sb.append("§l");
            }
            if (s.isStrikethrough()) {
                sb.append("§m");
            }
            if (s.isUnderlined()) {
                sb.append("§n");
            }
            if (s.isItalic()) {
                sb.append("§o");
            }
            return sb.append(text).toString();
        }
    }

    static final class Glyph {
        final int codepoint;
        final Style style;

        Glyph(int codepoint, Style style) {
            this.codepoint = codepoint;
            this.style = style;
        }
    }

    static List<Run> runs(FormattedText text) {
        List<Run> out = new ArrayList<>();
        text.visit((style, s) -> {
            if (!s.isEmpty()) {
                append(out, s, style);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    static List<Run> runs(FormattedCharSequence text) {
        List<Run> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        Style[] cur = {null};
        text.accept((index, style, cp) -> {
            if (cur[0] != null && !cur[0].equals(style)) {
                out.add(new Run(sb.toString(), cur[0]));
                sb.setLength(0);
            }
            cur[0] = style;
            sb.appendCodePoint(cp);
            return true;
        });
        if (cur[0] != null && sb.length() > 0) {
            out.add(new Run(sb.toString(), cur[0]));
        }
        return out;
    }

    private static void append(List<Run> out, String s, Style style) {
        if (!out.isEmpty()) {
            Run last = out.get(out.size() - 1);
            if (last.style.equals(style)) {
                out.set(out.size() - 1, new Run(last.text + s, style));
                return;
            }
        }
        out.add(new Run(s, style));
    }

    static List<Glyph> glyphs(FormattedText text) {
        List<Glyph> out = new ArrayList<>();
        text.visit((style, s) -> {
            s.codePoints().forEach(cp -> out.add(new Glyph(cp, style)));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    static List<Glyph> glyphs(FormattedCharSequence text) {
        List<Glyph> out = new ArrayList<>();
        text.accept((index, style, cp) -> {
            out.add(new Glyph(cp, style));
            return true;
        });
        return out;
    }

    static FormattedCharSequence sequence(List<Glyph> line) {
        List<FormattedCharSequence> parts = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        Style cur = null;
        for (Glyph g : line) {
            if (cur != null && !cur.equals(g.style)) {
                parts.add(FormattedCharSequence.forward(sb.toString(), cur));
                sb.setLength(0);
            }
            cur = g.style;
            sb.appendCodePoint(g.codepoint);
        }
        if (cur != null && sb.length() > 0) {
            parts.add(FormattedCharSequence.forward(sb.toString(), cur));
        }
        return FormattedCharSequence.composite(parts);
    }

    static FormattedText text(List<Glyph> line) {
        List<FormattedText> parts = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        Style cur = null;
        for (Glyph g : line) {
            if (cur != null && !cur.equals(g.style)) {
                parts.add(FormattedText.of(sb.toString(), cur));
                sb.setLength(0);
            }
            cur = g.style;
            sb.appendCodePoint(g.codepoint);
        }
        if (cur != null && sb.length() > 0) {
            parts.add(FormattedText.of(sb.toString(), cur));
        }
        return parts.isEmpty() ? FormattedText.EMPTY : FormattedText.composite(parts);
    }

    public enum DisplayMode {
        NORMAL,
        SEE_THROUGH,
        POLYGON_OFFSET
    }

    /** 1.20.1 {@code StringSplitter} 里本模组用到的几个。 */
    public final class StringSplitter {

        public float stringWidth(@Nullable String text) {
            return width(text);
        }

        public float stringWidth(@Nonnull FormattedText text) {
            return width(text);
        }

        public float stringWidth(@Nonnull FormattedCharSequence text) {
            return width(text);
        }

        @Nonnull
        public List<FormattedText> splitLines(@Nonnull FormattedText text, int maxWidth, @Nonnull Style style) {
            List<List<Glyph>> lines = wrap(glyphs(FormattedText.composite(Collections.singletonList(
                    styled(text, style)))), maxWidth);
            List<FormattedText> out = new ArrayList<>(lines.size());
            for (List<Glyph> line : lines) {
                out.add(text(line));
            }
            return out;
        }

        @Nonnull
        public List<FormattedText> splitLines(@Nonnull String text, int maxWidth, @Nonnull Style style) {
            return splitLines(FormattedText.of(text, style), maxWidth, Style.EMPTY);
        }

        @Nonnull
        public String plainHeadByWidth(@Nonnull String text, int maxWidth, @Nonnull Style style) {
            return plainSubstrByWidth(text, maxWidth);
        }

        @Nonnull
        public FormattedText headByWidth(@Nonnull FormattedText text, int maxWidth) {
            List<Glyph> all = glyphs(text);
            boolean prev = begin();
            try {
                int w = 0;
                int n = 0;
                for (Glyph g : all) {
                    int cw = charWidth(g.codepoint, g.style.isBold());
                    if (w + cw > maxWidth) {
                        break;
                    }
                    w += cw;
                    n++;
                }
                return n == all.size() ? text : text(all.subList(0, n));
            } finally {
                end(prev);
            }
        }

        /** 1.20.1 {@code StringSplitter.LineBreakFinder} 的断行规则。 */
        List<List<Glyph>> wrap(List<Glyph> all, int maxWidth) {
            List<List<Glyph>> lines = new ArrayList<>();
            boolean prev = begin();
            try {
                int start = 0;
                int width = 0;
                int lastSpace = -1;
                int i = 0;
                while (i < all.size()) {
                    Glyph g = all.get(i);
                    if (g.codepoint == '\n') {
                        lines.add(new ArrayList<>(all.subList(start, i)));
                        start = i + 1;
                        width = 0;
                        lastSpace = -1;
                        i++;
                        continue;
                    }
                    int cw = charWidth(g.codepoint, g.style.isBold());
                    if (width + cw > maxWidth && i > start) {
                        if (lastSpace >= start) {
                            lines.add(new ArrayList<>(all.subList(start, lastSpace)));
                            start = lastSpace + 1;
                        } else {
                            lines.add(new ArrayList<>(all.subList(start, i)));
                            start = i;
                        }
                        width = 0;
                        lastSpace = -1;
                        i = start;
                        continue;
                    }
                    if (g.codepoint == ' ') {
                        lastSpace = i;
                    }
                    width += cw;
                    i++;
                }
                lines.add(new ArrayList<>(all.subList(start, all.size())));
                return lines;
            } finally {
                end(prev);
            }
        }
    }

    private static FormattedText styled(FormattedText text, Style style) {
        if (style.isEmpty()) {
            return text;
        }
        return new FormattedText() {
            @Override
            public <T> Optional<T> visit(ContentConsumer<T> consumer) {
                return text.visit(consumer);
            }

            @Override
            public <T> Optional<T> visit(StyledContentConsumer<T> consumer, Style parent) {
                return text.visit(consumer, style.applyTo(parent));
            }
        };
    }
}
