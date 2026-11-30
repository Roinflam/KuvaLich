package pers.roinflam.kuvalich.client.tooltip.card;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 展开卡版式和 1.20.1 对拍：card-layout-1201.tsv 是 1.20.1 的 CardLayout 原文件在 1.20.1 字体度量
 * （TrueTypeGlyphProvider）上算出来的，六档品质 × 一行和多行卡名、有无词条、未揭示 × 七种卡大小 × 中英文；
 * 这边用字形图集的度量算同一批卡，每个字段逐位比。
 */
class CardLayoutTest {

    private static final String GLYPH = "/assets/kuvalich/textures/gui/hover_card/glyph/";

    @BeforeAll
    static void atlasFromClasspath() {
        CardFonts.source = file -> {
            InputStream in = CardLayoutTest.class.getResourceAsStream(GLYPH + file);
            if (in == null) {
                throw new FileNotFoundException(GLYPH + file);
            }
            return new InputStreamReader(in, StandardCharsets.UTF_8);
        };
        CardFonts.reset();
    }

    @AfterAll
    static void restore() {
        TextLanguage.setLookup(null);
        CardFonts.reset();
    }

    @Test
    void sameLayoutAs1201() throws Exception {
        Map<String, Map<String, String>> lang = new HashMap<>();
        List<String[]> cases = new ArrayList<>();
        Map<String, String> expect = new HashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                CardLayoutTest.class.getResourceAsStream("card-layout-1201.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("#") || line.isEmpty()) {
                    continue;
                }
                String[] p = line.split("\t", -1);
                switch (p[0]) {
                    case "lang":
                        lang.computeIfAbsent(p[1], k -> new HashMap<>()).put(p[2], p[3]);
                        break;
                    case "case":
                        cases.add(p);
                        break;
                    case "expect":
                        expect.put(p[1], p[2]);
                        break;
                    default:
                        throw new IllegalStateException(line);
                }
            }
        }
        assertTrue(CardFonts.available());
        assertTrue(cases.size() >= 400, "cases: " + cases.size());

        Constructor<CardModel> ctor = CardModel.class.getDeclaredConstructor(CardTier.class, boolean.class, String.class, boolean.class,
                String.class, List.class, boolean.class, int.class, int.class, int.class, List.class);
        ctor.setAccessible(true);
        List<String> diffs = new ArrayList<>();
        for (String[] c : cases) {
            Map<String, String> table = lang.get(c[2]);
            TextLanguage.setLookup(table::get);
            CardModel m = ctor.newInstance(CardTier.valueOf(c[3]), Boolean.parseBoolean(c[4]), "x", Boolean.parseBoolean(c[5]), c[10],
                    attrs(c[11]), Boolean.parseBoolean(c[6]), 0, Integer.parseInt(c[7]), 10, Collections.singletonList("melee"));
            String got = dump(new CardLayout(m, 2, Integer.parseInt(c[8]), Integer.parseInt(c[9]), false));
            String want = expect.get(c[1]);
            if (!want.equals(got)) {
                diffs.add(c[1] + "\n  1.20.1: " + want + "\n  1.12.2: " + got);
            }
        }
        assertTrue(diffs.isEmpty(), diffs.size() + " of " + cases.size() + " differ, first:\n"
                + String.join("\n", diffs.subList(0, Math.min(5, diffs.size()))));
    }

    @Test
    void uncoveredLineFallsBackWhole() {
        assertTrue(CardFonts.covers("Prime 近战伤害"));
        assertFalse(CardFonts.covers("Ж"));
        assertFalse(CardFonts.covers("近战😀"));
        assertTrue(CardFonts.covers("§a+90%"));
    }

    private static List<CardModel.Attr> attrs(String s) {
        List<CardModel.Attr> out = new ArrayList<>();
        if (s.isEmpty()) {
            return out;
        }
        for (String a : s.split("\u0002")) {
            String[] f = a.split("\u0001");
            out.add(new CardModel.Attr(f[0], f[1], Boolean.parseBoolean(f[2])));
        }
        return out;
    }

    // 和生成 tsv 那边的 dump 一字不差
    private static String dump(CardLayout l) {
        StringBuilder b = new StringBuilder();
        b.append("wp=").append(l.wp).append(" ps=").append(fb(l.ps)).append(" compact=").append(l.compact).append(" thin=").append(l.thin)
                .append(" f=").append(l.fA).append(',').append(l.fN).append(',').append(l.fP).append(',').append(l.fT)
                .append(" pill=").append(l.pillPx).append(',').append(fb(l.pillH)).append(',').append(fb(l.pillUp))
                .append(" hp=").append(l.hp).append(" hf=").append(fb(l.hf)).append(" artEnd=").append(fb(l.artEnd))
                .append(" canvas=").append(l.cw).append(',').append(l.ch).append(',').append(l.ox).append(',').append(l.oy)
                .append(" pillText=").append(run(l.pillText)).append(" cycle=").append(run(l.cycleText)).append(" tag=").append(run(l.tagText));
        for (CardLayout.Line ln : l.lines) {
            b.append(" | ").append(ln.x).append(',').append(ln.boxTop).append(',').append(Integer.toHexString(ln.color)).append(',')
                    .append(ln.name).append(',').append(fb(ln.yUnits)).append(',').append(run(ln.run));
        }
        return b.toString();
    }

    private static String run(CardFonts.Run r) {
        return r == null ? "-" : r.f + "/" + r.bold + "/" + r.fallback + "/" + r.width + "/" + r.text;
    }

    private static String fb(float v) {
        return Integer.toHexString(Float.floatToIntBits(v));
    }
}
