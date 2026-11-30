package pers.roinflam.kuvalich.client.gui.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 指南折行对拍的用例和输出格式。不依赖 JUnit，1.20.1 那边用同一份代码算出期望值。
 * 字宽用固定表，不走字体：比的是折行规则本身，字形宽度另在游戏里核。
 */
final class GuideTextLayoutParityCases {

    /** 语言、分类、第几个条目：这两个分类的四种语言内容和 1.20.1 一字不差 */
    static final String[][] CASES = {
            {"zh_cn", "requiem", "0"},
            {"zh_cn", "requiem", "1"},
            {"zh_cn", "enemies", "0"},
            {"en_us", "requiem", "0"},
            {"en_us", "requiem", "1"},
            {"en_us", "enemies", "0"},
    };

    static final int[] WIDTHS = {96, 180, 292};

    private static final GuideMarkup.Resolver RESOLVER = new GuideMarkup.Resolver() {
        @Override
        public GuideValues.Resolved placeholder(String token) {
            return new GuideValues.Resolved(token.startsWith("cfg:") ? "12.5" : "Forma", false);
        }

        @Override
        public GuideMarkup.LinkTarget link(String target) {
            return new GuideMarkup.LinkTarget(target, "Link " + target);
        }
    };

    private GuideTextLayoutParityCases() {
    }

    static float width(int cp, boolean bold) {
        float w;
        if (cp == ' ') {
            w = 4f;
        } else if (cp >= 0x2E80) {
            // Unifont 的中文前进量是半像素的倍数
            w = 8.5f;
        } else if ("il!|.,:;'".indexOf(cp) >= 0) {
            w = 2f;
        } else if ("It[]()".indexOf(cp) >= 0) {
            w = 4f;
        } else if (cp < 128) {
            w = 6f;
        } else {
            w = 7.5f;
        }
        return bold ? w + 1f : w;
    }

    static String dump(List<String> texts, int width) {
        GuideTextLayout layout = new GuideTextLayout(null, (cp, style) -> width(cp, style.isBold()));
        StringBuilder sb = new StringBuilder();
        for (String t : texts) {
            GuideMarkup.Rich rich = GuideMarkup.parse(t, RESOLVER, GuideTheme.BODY, false);
            sb.append("P ").append(layout.naturalWidth(rich)).append(' ').append(layout.minWidth(rich)).append('\n');
            for (GuideMarkup.Span sp : rich.spans) {
                sb.append("S ").append(Integer.toHexString(sp.color)).append(sp.bold ? "B" : "").append(sp.glitch ? "G" : "")
                        .append(sp.link != null ? "L" : "").append(' ').append(sp.text).append('\n');
            }
            for (GuideTextLayout.Line line : layout.wrap(rich, width)) {
                sb.append(line.width).append(line.glitch ? "!" : "").append(':');
                for (GuideTextLayout.Piece p : line.pieces) {
                    sb.append(" [").append(p.x).append(',').append(p.w).append(',').append(p.jx)
                            .append(p.link != null ? ",L" : "").append(p.style.isBold() ? ",B" : "").append(']')
                            .append(p.text);
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    static String sha1(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : d) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static List<String> texts(String root, String lang, String cat, int entry) throws Exception {
        try (Reader r = new InputStreamReader(Files.newInputStream(Paths.get(root, lang, cat + ".json")), StandardCharsets.UTF_8)) {
            JsonObject o = new JsonParser().parse(r).getAsJsonObject();
            JsonObject e = o.getAsJsonArray("entries").get(entry).getAsJsonObject();
            List<String> texts = new ArrayList<>();
            collect(e.get("blocks"), texts);
            return texts;
        }
    }

    private static void collect(JsonElement el, List<String> out) {
        if (el == null || el.isJsonNull()) {
            return;
        }
        if (el.isJsonArray()) {
            for (JsonElement c : (JsonArray) el) {
                collect(c, out);
            }
        } else if (el.isJsonObject()) {
            for (Map.Entry<String, JsonElement> m : el.getAsJsonObject().entrySet()) {
                String k = m.getKey();
                if (k.startsWith("_") || k.equals("type") || k.equals("who") || k.equals("id") || k.equals("icon")
                        || k.equals("if") || k.equals("cond") || k.equals("style") || k.equals("item") || k.equals("recipe")) {
                    continue;
                }
                collect(m.getValue(), out);
            }
        } else if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            out.add(el.getAsString());
        }
    }
}
