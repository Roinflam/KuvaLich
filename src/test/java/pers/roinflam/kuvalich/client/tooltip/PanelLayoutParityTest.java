package pers.roinflam.kuvalich.client.tooltip;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.settings.GameSettings;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.mc112.gui.Font;
import sun.misc.Unsafe;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 面板排版和 1.20.1 逐格对拍：LayoutCases 生成 60 份面板、每份 24 组宽高，写出每行每格的 x、对齐和文字，
 * 按面板算 CRC32。期望值是同一份 LayoutCases 套在 1.20.1 的 ClientPanelGridTooltip 上跑出来的。
 * 两边的字宽用同一个假字体：ASCII 按码值取 3～6，其余一律 9。
 */
class PanelLayoutParityTest {

    private static final String[] EXPECTED = {
            "35632ea1", "a4af2cf4", "0157f42c", "02d649b2", "4eb118d1", "c6ff36ef",
            "126e654a", "09c735df", "e197b6d2", "a5c28764", "9679e5c2", "30d73aaa",
            "2a8a9b45", "e49bc8a5", "a08cdc8e", "cdd1729c", "4a13aff7", "850d0164",
            "558f7f7d", "c8cce8ca", "ef7b7e3f", "59436564", "68a9bd33", "20f7f374",
            "b2f2764e", "da48844b", "29dfaeba", "77741684", "5fbd7a6c", "a6d11ce9",
            "14ebb9b7", "e5c83452", "1d052456", "151b7aa9", "68201758", "ac78c015",
            "72fef115", "32144edb", "07fa5ac4", "a7570a73", "f465d58e", "7593c26e",
            "a2f98d98", "f358ba49", "6ef2a584", "f6e9f208", "fe1476b0", "ac5a7d36",
            "23792eab", "1e9a1e95", "b551d790", "b0da88bc", "47d5f0c8", "75577fdf",
            "1f3a8cff", "957c09fe", "370696df", "fb6d7ed9", "99a1b28d", "aa37c79d"
    };

    @Test
    void cellPositionsMatch() throws Exception {
        List<String> cases = LayoutCases.run(fakeFont(), EXPECTED.length);
        int per = cases.size() / EXPECTED.length;
        assertEquals(24, per);
        List<String> bad = new ArrayList<>();
        for (int p = 0; p < EXPECTED.length; p++) {
            StringBuilder all = new StringBuilder();
            for (int i = 0; i < per; i++) {
                all.append(cases.get(p * per + i));
            }
            CRC32 crc = new CRC32();
            crc.update(all.toString().getBytes(StandardCharsets.UTF_8));
            String got = String.format("%08x", crc.getValue());
            if (!got.equals(EXPECTED[p])) {
                bad.add(cases.get(p * per));
            }
        }
        assertTrue(bad.isEmpty(), () -> bad.size() + " 份面板对不上，第一份的第一组：\n" + bad.get(0));
    }

    private static int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '§' && i + 1 < s.length()) {
                i++;
                continue;
            }
            w += c < 128 ? 3 + (c % 4) : 9;
        }
        return w;
    }

    // 不起游戏：Minecraft 和 FontRenderer 都不走构造，只填 Font 用到的那几个字段
    private static Font fakeFont() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        Minecraft mc = (Minecraft) unsafe.allocateInstance(Minecraft.class);
        mc.gameSettings = (GameSettings) unsafe.allocateInstance(GameSettings.class);
        FontRenderer renderer = (FontRenderer) unsafe.allocateInstance(FakeRenderer.class);
        renderer.FONT_HEIGHT = 9;
        Constructor<Font> ctor = Font.class.getDeclaredConstructor(Minecraft.class, FontRenderer.class);
        ctor.setAccessible(true);
        return ctor.newInstance(mc, renderer);
    }

    private static final class FakeRenderer extends FontRenderer {
        private FakeRenderer() {
            super(null, null, null, false);
        }

        @Override
        public int getStringWidth(String text) {
            return text == null ? 0 : width(text);
        }

        @Override
        public boolean getUnicodeFlag() {
            return false;
        }

        @Override
        public void setUnicodeFlag(boolean unicodeFlagIn) {
        }
    }
}
