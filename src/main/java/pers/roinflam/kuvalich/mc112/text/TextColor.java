package pers.roinflam.kuvalich.mc112.text;

import net.minecraft.util.text.TextFormatting;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

// 1.20.1 TextColor：任意 RGB。自己画字时照原值画；发给玩家转 ITextComponent 时只能落到 16 色里最近的一个。
public final class TextColor {

    // 1.12.2 的 TextFormatting 不带 RGB，按颜色序号 0～15 排，数值和 1.20.1 ChatFormatting 的一样
    static final int[] LEGACY_RGB = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };

    private static final Map<TextFormatting, TextColor> LEGACY_FORMAT_TO_COLOR = new EnumMap<>(TextFormatting.class);
    private static final Map<String, TextColor> NAMED_COLORS = new HashMap<>();

    static {
        for (TextFormatting f : TextFormatting.values()) {
            if (f.isColor()) {
                TextColor c = new TextColor(LEGACY_RGB[f.getColorIndex()], f.getFriendlyName());
                LEGACY_FORMAT_TO_COLOR.put(f, c);
                NAMED_COLORS.put(c.name, c);
            }
        }
    }

    private final int value;
    @Nullable
    private final String name;

    private TextColor(int value, @Nullable String name) {
        this.value = value;
        this.name = name;
    }

    public int getValue() {
        return value;
    }

    @Nonnull
    public String serialize() {
        return name != null ? name : formatValue();
    }

    private String formatValue() {
        return String.format(Locale.ROOT, "#%06X", value);
    }

    // 就近落到 16 色。距离按红色均值加权（redmean），纯欧氏距离会把暗金这类颜色落到红色上；一样近取序号小的
    @Nonnull
    public TextFormatting toLegacy() {
        return nearestLegacy(value);
    }

    @Nonnull
    public static TextFormatting nearestLegacy(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int best = 0;
        long bestDist = Long.MAX_VALUE;
        for (int i = 0; i < LEGACY_RGB.length; i++) {
            int c = LEGACY_RGB[i];
            int cr = (c >> 16) & 0xFF;
            long rmean = (r + cr) / 2;
            long dr = r - cr;
            long dg = g - ((c >> 8) & 0xFF);
            long db = b - (c & 0xFF);
            long d = (512 + rmean) * dr * dr + 1024 * dg * dg + (767 - rmean) * db * db;
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return TextFormatting.fromColorIndex(best);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        return value == ((TextColor) o).value;
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, name);
    }

    @Override
    public String toString() {
        return serialize();
    }

    @Nullable
    public static TextColor fromLegacyFormat(@Nonnull TextFormatting format) {
        return LEGACY_FORMAT_TO_COLOR.get(format);
    }

    @Nonnull
    public static TextColor fromRgb(int rgb) {
        return new TextColor(rgb, null);
    }

    @Nullable
    public static TextColor parseColor(@Nonnull String s) {
        if (s.startsWith("#")) {
            try {
                return fromRgb(Integer.parseInt(s.substring(1), 16));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return NAMED_COLORS.get(s);
    }
}
