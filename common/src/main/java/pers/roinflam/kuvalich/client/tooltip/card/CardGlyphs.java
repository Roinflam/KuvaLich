package pers.roinflam.kuvalich.client.tooltip.card;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

// 部分安卓渲染器能画出卡框，却画不出离屏画布里的字体。用和卡框相同的着色器画字。
final class CardGlyphs {
    static final boolean MOBILE = System.getenv("POJAV_RENDERER") != null
            || (System.getenv("ANDROID_ROOT") != null && System.getenv("ANDROID_DATA") != null);
    private static CardGlyphs[] pages;

    private final int px;
    private final float[] units = new float[CardFonts.MAX_SIZE + 1];
    private final int width;
    private final int height;
    private final ResourceLocation texture;
    private final Map<Integer, Glyph> letters = new HashMap<>();
    private record Glyph(float advance, float x, float y, int u, int v, int w, int h) {}

    private CardGlyphs(String prefix, int px) throws IOException {
        this.px = px;
        String name = "glyph/" + prefix + px;
        texture = CardTextures.rl(name + ".png");
        var manager = Minecraft.getInstance().getResourceManager();
        manager.getResourceOrThrow(texture);
        try (var reader = manager.getResourceOrThrow(CardTextures.rl(name + ".json")).openAsReader()) {
            var data = JsonParser.parseReader(reader).getAsJsonObject();
            width = data.get("width").getAsInt();
            height = data.get("height").getAsInt();
            int min = data.get("minSize").getAsInt();
            var sizes = data.getAsJsonArray("sizes");
            float heightUnits = data.get("unitsHeight").getAsFloat();
            // 和卡面字体按同一份字号表量宽。按图集宽度二次缩放会让临界位置多换一行。
            for (int i = CardFonts.MIN_SIZE; i <= CardFonts.MAX_SIZE; i++) {
                units[i] = sizes.get(i - min).getAsFloat() / heightUnits;
            }
            for (var entry : data.getAsJsonArray("glyphs")) {
                var g = entry.getAsJsonArray();
                letters.put(g.get(0).getAsInt(), new Glyph(g.get(1).getAsFloat(),
                        g.get(3).getAsFloat(), g.get(4).getAsFloat(), g.get(5).getAsInt(),
                        g.get(6).getAsInt(), g.get(7).getAsInt(), g.get(8).getAsInt()));
            }
        }
    }

    static void reset() {
        pages = null;
    }

    static boolean active() {
        if (!MOBILE) return false;
        if (pages == null) {
            try {
                pages = new CardGlyphs[] {new CardGlyphs("r", 20), new CardGlyphs("r", 40),
                        new CardGlyphs("b", 20), new CardGlyphs("b", 40)};
            } catch (IOException | RuntimeException e) {
                com.mojang.logging.LogUtils.getLogger().warn("Cannot load the hover card glyph atlas", e);
                pages = new CardGlyphs[0];
            }
        }
        return pages.length != 0;
    }

    static CardGlyphs page(boolean bold, int size) {
        return pages[(bold ? 2 : 0) + (size > 20 ? 1 : 0)];
    }

    private float unit(int size) {
        int base = Math.max(CardFonts.MIN_SIZE, Math.min(size, CardFonts.MAX_SIZE));
        return units[base] * (size / (float) base);
    }

    float width(String text, int size) {
        float unit = unit(size);
        float pen = 0;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\u00a7' && i < text.length()) {
                i += Character.charCount(text.codePointAt(i));
                continue;
            }
            Glyph g = letters.get(cp);
            if (g == null) return -1;
            pen += g.advance * unit;
        }
        return pen;
    }

    static void draw(String text, int size, boolean bold, int x, int top, int rgb, float alpha) {
        CardGlyphs atlas = page(bold, size * CardFonts.ss);
        float scale = size / (float) atlas.px;
        float pen = x;
        float unit = atlas.unit(size);
        float y = top + (size - 1) / 2.0F - 0.73F * size;
        CardDraw.blendNormal();
        // 已经按字号分两档，不依赖移动驱动生成多级纹理。
        CardDraw.texture(atlas.texture, false);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\u00a7' && i < text.length()) {
                i += Character.charCount(text.codePointAt(i));
                continue;
            }
            Glyph g = atlas.letters.get(cp);
            if (g == null) continue;
            if (g.w > 0 && g.h > 0) {
                float left = pen + g.x * scale;
                float up = y + g.y * scale;
                float tw = atlas.width, th = atlas.height;
                CardDraw.blit(left, up, left + g.w * scale, up + g.h * scale,
                        g.u / tw, g.v / th, (g.u + g.w) / tw, (g.v + g.h) / th, rgb, alpha);
            }
            pen += g.advance * unit;
        }
        CardDraw.flush();
    }
}
