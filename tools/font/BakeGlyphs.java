import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 光栅化这一步由 bake_glyphs.py 调用：用 1.20.1 运行时同一份 stb_truetype（LWJGL 3.3.1）、同样的算法
 * 把字形烘进图集，度量照 TrueTypeGlyphProvider 的算法算，1.12.2 画出来的位置才和 1.20.1 一样。
 *
 * 参数按组给，每组六个：字体文件 字表文件 字号（字体 json 里的 size） 像素档 输出前缀
 * 各号字的 size 表（逗号分隔，从 9 号起，抄 1.20.1 的字体 json）
 */
public class BakeGlyphs {

    static final int PAD = 2;

    static final class G {
        int cp, w, h, u, v, advanceUnits;
        float advance, bearingX, bearingY;
        byte[] alpha;
    }

    public static void main(String[] args) throws IOException {
        for (int i = 0; i + 5 < args.length; i += 6) {
            bake(args[i + 5], Paths.get(args[i]), Paths.get(args[i + 1]), Float.parseFloat(args[i + 2]), Integer.parseInt(args[i + 3]), args[i + 4]);
        }
    }

    static void bake(String sizeTable, Path ttf, Path chars, float size, int px, String out) throws IOException {
        byte[] bytes = Files.readAllBytes(ttf);
        ByteBuffer mem = MemoryUtil.memAlloc(bytes.length);
        mem.put(bytes).flip();
        STBTTFontinfo font = STBTTFontinfo.malloc();
        if (!STBTruetype.stbtt_InitFont(font, mem)) {
            throw new IOException("bad font " + ttf);
        }
        List<G> glyphs = new ArrayList<>();
        float pointScale = STBTruetype.stbtt_ScaleForPixelHeight(font, size);
        float ascent;
        int unitsHeight;
        try (MemoryStack st = MemoryStack.stackPush()) {
            IntBuffer a = st.mallocInt(1), d = st.mallocInt(1), g = st.mallocInt(1);
            STBTruetype.stbtt_GetFontVMetrics(font, a, d, g);
            ascent = (float) a.get(0) * pointScale;
            unitsHeight = a.get(0) - d.get(0);
        }
        for (String line : Files.readAllLines(chars, StandardCharsets.UTF_8)) {
            if (line.isEmpty()) {
                continue;
            }
            int cp = Integer.parseInt(line.trim());
            try (MemoryStack st = MemoryStack.stackPush()) {
                int index = STBTruetype.stbtt_FindGlyphIndex(font, cp);
                if (index == 0) {
                    continue;
                }
                IntBuffer x0 = st.mallocInt(1), y0 = st.mallocInt(1), x1 = st.mallocInt(1), y1 = st.mallocInt(1);
                IntBuffer adv = st.mallocInt(1), lsb = st.mallocInt(1);
                STBTruetype.stbtt_GetGlyphHMetrics(font, index, adv, lsb);
                STBTruetype.stbtt_GetGlyphBitmapBoxSubpixel(font, index, pointScale, pointScale, 0, 0, x0, y0, x1, y1);
                G gl = new G();
                gl.cp = cp;
                gl.advanceUnits = adv.get(0);
                gl.advance = (float) adv.get(0) * pointScale;
                gl.w = x1.get(0) - x0.get(0);
                gl.h = y1.get(0) - y0.get(0);
                if (gl.w > 0 && gl.h > 0) {
                    // 照 TrueTypeGlyphProvider.Glyph：bearingX 把 lsb 和 x0 都加上了（x0 本身已含 lsb），原样照搬
                    gl.bearingX = (float) lsb.get(0) * pointScale + (float) x0.get(0);
                    gl.bearingY = ascent - (float) (-y0.get(0));
                    ByteBuffer buf = MemoryUtil.memAlloc(gl.w * gl.h);
                    STBTruetype.stbtt_MakeGlyphBitmapSubpixel(font, buf, gl.w, gl.h, gl.w, pointScale, pointScale, 0, 0, index);
                    gl.alpha = new byte[gl.w * gl.h];
                    buf.get(gl.alpha);
                    MemoryUtil.memFree(buf);
                } else {
                    gl.w = 0;
                    gl.h = 0;
                }
                glyphs.add(gl);
            }
        }
        font.free();
        MemoryUtil.memFree(mem);

        List<G> order = new ArrayList<>(glyphs);
        order.sort(Comparator.<G>comparingInt(g -> -g.h).thenComparingInt(g -> g.cp));
        int aw = 0, ah = 0;
        for (int w = 128; w <= 8192; w *= 2) {
            int used = pack(order, w);
            int h = 1;
            while (h < used) {
                h *= 2;
            }
            if (h <= w) {
                aw = w;
                ah = h;
                break;
            }
        }
        if (aw == 0) {
            throw new IOException("atlas too large for " + out);
        }
        pack(order, aw);
        BufferedImage img = new BufferedImage(aw, ah, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < ah; y++) {
            for (int x = 0; x < aw; x++) {
                img.setRGB(x, y, 0x00FFFFFF);
            }
        }
        for (G g : glyphs) {
            for (int y = 0; y < g.h; y++) {
                for (int x = 0; x < g.w; x++) {
                    int a = g.alpha[y * g.w + x] & 0xFF;
                    img.setRGB(g.u + x, g.v + y, (a << 24) | 0xFFFFFF);
                }
            }
        }
        ImageIO.write(img, "png", Paths.get(out + ".png").toFile());

        try (Writer w = Files.newBufferedWriter(Paths.get(out + ".json"), StandardCharsets.UTF_8)) {
            w.write(String.format(Locale.ROOT, "{\"size\":%s,\"px\":%d,\"ascent\":%s,\"unitsHeight\":%d,\"minSize\":9,\"sizes\":[%s],\n\"width\":%d,\"height\":%d,\"glyphs\":[\n",
                    Float.toString(size), px, Float.toString(ascent), unitsHeight, sizeTable, aw, ah));
            for (int i = 0; i < glyphs.size(); i++) {
                G g = glyphs.get(i);
                w.write(String.format(Locale.ROOT, "[%d,%d,%s,%s,%s,%d,%d,%d,%d]%s\n", g.cp, g.advanceUnits, Float.toString(g.advance),
                        Float.toString(g.bearingX), Float.toString(g.bearingY), g.u, g.v, g.w, g.h, i + 1 < glyphs.size() ? "," : ""));
            }
            w.write("]}\n");
        }
        System.out.printf(Locale.ROOT, "%s: %d glyphs, %dx%d%n", out, glyphs.size(), aw, ah);
    }

    /** 按行摆，返回用到的高度 */
    static int pack(List<G> order, int width) {
        int x = PAD, y = PAD, rowH = 0;
        for (G g : order) {
            if (g.w == 0) {
                g.u = 0;
                g.v = 0;
                continue;
            }
            if (x + g.w + PAD > width) {
                x = PAD;
                y += rowH + PAD;
                rowH = 0;
            }
            g.u = x;
            g.v = y;
            x += g.w + PAD;
            rowH = Math.max(rowH, g.h);
        }
        return y + rowH + PAD;
    }
}
