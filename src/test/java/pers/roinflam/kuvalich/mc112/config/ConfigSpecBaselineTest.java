package pers.roinflam.kuvalich.mc112.config;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.config.ModuleConfig;
import pers.roinflam.kuvalich.config.TooltipConfig;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.ConfigValue;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.Kind;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.Range;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.ValueSpec;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 三份配置生成的键、默认值、范围、说明和 1.20.1 的逐项相同。
 * 基准 spec-1.20.1.tsv 是从 1.20.1 的配置类源码照 Forge 47.4.13 ForgeConfigSpec 的规矩抽出来的
 * （说明末尾补 "Range: …" / "Allowed Values: …"，各行用换行连起来）。
 */
class ConfigSpecBaselineTest {

    private static final String[] SPECS = {"common", "modules", "tooltip"};

    // 1.12.2 独有的键，和 1.20.1 比之前拿掉；只许放有意加的，每加一个要在预期差异表里登记来由
    private static final List<String> ONLY_112 = Arrays.asList("panel.placeholderRows");

    private static ForgeConfigSpec spec(String name) {
        switch (name) {
            case "common":
                return pers.roinflam.kuvalich.config.ModConfig.COMMON_CONFIG;
            case "modules":
                return ModuleConfig.MODULE_CONFIG;
            default:
                return TooltipConfig.CLIENT_CONFIG;
        }
    }

    @Test
    void keyCounts() {
        assertEquals(256, spec("common").allValues().size());
        assertEquals(3, spec("modules").allValues().size());
        assertEquals(62, export(spec("tooltip")).size());
    }

    @Test
    void sameAs120() throws Exception {
        Map<String, Map<String, String[]>> base = baseline();
        List<String> problems = new ArrayList<>();
        for (String name : SPECS) {
            Map<String, String[]> expected = base.get(name);
            Map<String, String[]> actual = export(spec(name));
            if (!expected.keySet().equals(actual.keySet())) {
                List<String> missing = new ArrayList<>(expected.keySet());
                missing.removeAll(actual.keySet());
                List<String> extra = new ArrayList<>(actual.keySet());
                extra.removeAll(expected.keySet());
                problems.add(name + " 键不同：缺 " + missing + "，多 " + extra);
            }
            if (!categoryOrder(expected).equals(categoryOrder(actual))) {
                problems.add(name + " 分类内的先后不同");
            }
            for (Map.Entry<String, String[]> e : expected.entrySet()) {
                String[] a = actual.get(e.getKey());
                if (a == null) {
                    continue;
                }
                String[] x = e.getValue();
                String kind = x[0];
                if (!kind.equals(a[0])) {
                    problems.add(e.getKey() + " 类型 " + x[0] + " / " + a[0]);
                }
                boolean numeric = kind.equals("INT") || kind.equals("DOUBLE");
                for (int i = 1; i <= 3; i++) {
                    if (!same(x[i], a[i], numeric || i > 1)) {
                        problems.add(e.getKey() + " 第 " + i + " 列 " + x[i] + " / " + a[i]);
                    }
                }
                if (!x[4].equals(a[4])) {
                    problems.add(e.getKey() + " 说明不同：\n  1.20.1: " + x[4] + "\n  1.12.2: " + a[4]);
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems.subList(0, Math.min(30, problems.size()))));
    }

    /** 生成出来的 .cfg 里每个键都在、值是默认值、说明照写；读回来取到的也是默认值 */
    @Test
    void generatedFilesHoldDefaults() throws Exception {
        File dir = ConfigTestSupport.newDir();
        ConfigTestSupport.loadAll(dir);
        List<String> problems = new ArrayList<>();
        for (ModConfig mc : Arrays.asList(ConfigTestSupport.COMMON, ConfigTestSupport.MODULES, ConfigTestSupport.TOOLTIP)) {
            File file = new File(dir, mc.getFileName());
            assertTrue(file.isFile(), file + " 没生成");
            Configuration c = new Configuration(file);
            for (ConfigValue<?> v : mc.getSpec().allValues()) {
                List<String> path = v.getPath();
                String cat = String.join(".", path.subList(0, path.size() - 1));
                String key = path.get(path.size() - 1);
                ConfigCategory category = c.getCategory(cat);
                Property p = category.get(key);
                if (p == null) {
                    problems.add(mc.getFileName() + " 缺 " + String.join(".", path));
                    continue;
                }
                ValueSpec vs = v.getSpec();
                String expected = vs.getKind() == Kind.LIST
                        ? String.join("|", ModConfig.toArray(vs.getDefault()))
                        : ModConfig.stringify(vs.getDefault());
                String got = p.isList() ? String.join("|", p.getStringList()) : p.getString();
                if (!expected.equals(got)) {
                    problems.add(String.join(".", path) + " 文件里是 " + got + "，默认 " + expected);
                }
                if (!Objects.equals(v.get(), v.getDefault())) {
                    problems.add(String.join(".", path) + " 取值 " + v.get() + "，默认 " + v.getDefault());
                }
            }
            String text = ConfigTestSupport.read(file);
            for (ConfigValue<?> v : mc.getSpec().allValues()) {
                String comment = v.getSpec().getComment();
                if (comment != null) {
                    String first = comment.split("\n", -1)[comment.split("\n", -1).length - 1];
                    if (!text.contains("# " + first)) {
                        problems.add(String.join(".", v.getPath()) + " 的说明没写进文件");
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems.subList(0, Math.min(30, problems.size()))));
    }

    /** 照 1.20.1：越界的数夹到边界，写坏的回默认值，删掉的键补回默认值，多出来的键删掉 */
    @Test
    void correctionFollows120() throws Exception {
        File dir = ConfigTestSupport.newDir();
        ConfigTestSupport.loadAll(dir);
        File file = new File(dir, "kuvalich-common.cfg");
        pers.roinflam.kuvalich.config.ModConfig.KuvaLichConfig lich = pers.roinflam.kuvalich.config.ModConfig.KUVA_LICH;
        String text = ConfigTestSupport.read(file);
        text = text.replace("D:confiscationChance=1.0", "D:confiscationChance=250")
                .replace("I:minDecryptionProgress=6", "I:minDecryptionProgress=abc")
                .replace("I:upgradeLimit=9999", "I:upgradeLimit=12.0");
        text = text.replaceAll("(?m)^\\s*B:enableDetailedLogging=false\\R", "");
        text = text.replace("kuva_lich {", "kuva_lich {\n        I:noSuchKey=3\n");
        ConfigTestSupport.write(file, text);
        file.setLastModified(file.lastModified() + 5000);

        assertTrue(ConfigTestSupport.COMMON.reloadIfChanged());
        assertEquals(100.0, lich.confiscationChance.get());
        assertEquals(6, lich.minDecryptionProgress.get());
        assertEquals(12, lich.upgradeLimit.get());
        assertEquals(false, lich.enableDetailedLogging.get());

        String after = ConfigTestSupport.read(file);
        assertTrue(after.contains("D:confiscationChance=100.0"), "越界值没有写回边界");
        assertTrue(after.contains("I:minDecryptionProgress=6"));
        assertTrue(after.contains("B:enableDetailedLogging=false"));
        assertTrue(!after.contains("noSuchKey"), "多余的键没删");
        // 没改动就不再重读
        assertTrue(!ConfigTestSupport.COMMON.reloadIfChanged());
    }

    @Test
    void setAndSaveWritesBack() throws Exception {
        File dir = ConfigTestSupport.newDir();
        ConfigTestSupport.loadAll(dir);
        ForgeConfigSpec.ConfigValue<Integer> scale = intValue(TooltipConfig.CLIENT_CONFIG, "guide", "gui_scale");
        scale.set(3);
        assertEquals(3, scale.get());
        scale.save();
        assertTrue(ConfigTestSupport.read(new File(dir, "kuvalich-tooltip.cfg")).contains("I:gui_scale=3"));
        // 载入和保存可能落在同一毫秒，文件大小又没变
        File file = new File(dir, "kuvalich-tooltip.cfg");
        file.setLastModified(file.lastModified() + 5000);
        // 1.20.1 存完由文件监视发重载，这里下一次轮询会重读
        assertTrue(ConfigTestSupport.TOOLTIP.reloadIfChanged());
        assertEquals(3, scale.get());
    }

    @SuppressWarnings("unchecked")
    private static ForgeConfigSpec.ConfigValue<Integer> intValue(ForgeConfigSpec spec, String... path) {
        ConfigValue<?> v = spec.find(Arrays.asList(path));
        assertNotNull(v);
        return (ForgeConfigSpec.ConfigValue<Integer>) v;
    }

    private static boolean same(String expected, String actual, boolean numeric) {
        if (expected.equals(actual)) {
            return true;
        }
        if (numeric && !expected.isEmpty() && !actual.isEmpty()) {
            try {
                return Double.parseDouble(expected) == Double.parseDouble(actual);
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return false;
    }

    private static Map<String, List<String>> categoryOrder(Map<String, String[]> rows) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String path : rows.keySet()) {
            int dot = path.lastIndexOf('.');
            out.computeIfAbsent(path.substring(0, dot), k -> new ArrayList<>()).add(path.substring(dot + 1));
        }
        return out;
    }

    private static Map<String, String[]> export(ForgeConfigSpec spec) {
        Map<String, String[]> out = new LinkedHashMap<>();
        for (ConfigValue<?> v : spec.allValues()) {
            if (ONLY_112.contains(String.join(".", v.getPath()))) {
                continue;
            }
            ValueSpec vs = v.getSpec();
            String def = vs.getKind() == Kind.LIST
                    ? "[" + String.join(", ", ModConfig.toArray(vs.getDefault())) + "]"
                    : ModConfig.stringify(vs.getDefault());
            Range<?> r = vs.getRange();
            out.put(String.join(".", v.getPath()), new String[]{
                    vs.getKind().name(), def,
                    r == null ? "" : String.valueOf(r.getMin()),
                    r == null ? "" : String.valueOf(r.getMax()),
                    vs.getComment() == null ? "" : vs.getComment()});
        }
        return out;
    }

    private static Map<String, Map<String, String[]>> baseline() throws Exception {
        Map<String, Map<String, String[]>> out = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                ConfigSpecBaselineTest.class.getResourceAsStream("spec-1.20.1.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("#") || line.isEmpty()) {
                    continue;
                }
                String[] f = line.split("\t", -1);
                String[] row = new String[5];
                for (int i = 0; i < 5; i++) {
                    row[i] = unescape(f[i + 2]);
                }
                out.computeIfAbsent(f[0], k -> new LinkedHashMap<>()).put(f[1], row);
            }
        }
        return out;
    }

    private static String unescape(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                sb.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
