package pers.roinflam.kuvalich.mc112.text;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TextColorLegacyTest {

    private static final TextFormatting[] BY_INDEX = {
            TextFormatting.BLACK, TextFormatting.DARK_BLUE, TextFormatting.DARK_GREEN, TextFormatting.DARK_AQUA,
            TextFormatting.DARK_RED, TextFormatting.DARK_PURPLE, TextFormatting.GOLD, TextFormatting.GRAY,
            TextFormatting.DARK_GRAY, TextFormatting.BLUE, TextFormatting.GREEN, TextFormatting.AQUA,
            TextFormatting.RED, TextFormatting.LIGHT_PURPLE, TextFormatting.YELLOW, TextFormatting.WHITE
    };

    private static final int[] RGB = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };

    @Test
    void sixteenColorsMapToThemselves() {
        for (int i = 0; i < 16; i++) {
            assertEquals(BY_INDEX[i], TextColor.nearestLegacy(RGB[i]), String.format("#%06X", RGB[i]));
            assertEquals(BY_INDEX[i], TextColor.fromLegacyFormat(BY_INDEX[i]).toLegacy());
            assertEquals(RGB[i], TextColor.fromLegacyFormat(BY_INDEX[i]).getValue());
        }
    }

    @Test
    void nearestByRgbDistance() {
        assertEquals(TextFormatting.DARK_RED, TextColor.nearestLegacy(0x8B0000));
        assertEquals(TextFormatting.GOLD, TextColor.nearestLegacy(0xC09846));
        assertEquals(TextFormatting.DARK_GRAY, TextColor.nearestLegacy(0x35363F));
        assertEquals(TextFormatting.AQUA, TextColor.nearestLegacy(0x66CCFF));
        assertEquals(TextFormatting.WHITE, TextColor.nearestLegacy(0xF0F0F0));
        // 高位不算颜色
        assertEquals(TextFormatting.RED, TextColor.nearestLegacy(0xFFFF5555));
    }

    @Test
    void weightedNotPlainEuclidean() {
        // 纯欧氏距离下暗金离亮红（8683）比离金色（9193）近
        assertEquals(TextFormatting.GOLD, TextColor.nearestLegacy(0xC09846));
        // 到黑和深红的欧氏距离一样，加权后黑更近
        assertEquals(TextFormatting.BLACK, TextColor.nearestLegacy(0x550000));
    }

    @Test
    void componentColorLandsOnLegacy() {
        ITextComponent plain = Component.literal("a").toVanilla();
        assertNull(plain.getStyle().getColor());

        ITextComponent rgb = Component.literal("a").withStyle(s -> s.withColor(0xC09846)).toVanilla();
        assertEquals(TextFormatting.GOLD, rgb.getStyle().getColor());

        ITextComponent legacy = Component.literal("a").withStyle(TextFormatting.LIGHT_PURPLE).toVanilla();
        assertEquals(TextFormatting.LIGHT_PURPLE, legacy.getStyle().getColor());

        MutableComponent parent = Component.literal("a").withStyle(s -> s.withColor(0x8B0000));
        parent.append(Component.literal("b").withStyle(s -> s.withColor(0x55FF55)));
        ITextComponent out = parent.toVanilla();
        assertEquals(TextFormatting.DARK_RED, out.getStyle().getColor());
        assertEquals(TextFormatting.GREEN, out.getSiblings().get(0).getStyle().getColor());
    }
}
