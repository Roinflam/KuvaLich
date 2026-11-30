package pers.roinflam.kuvalich.mc112.config;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.ConfigValue;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.Kind;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.Range;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.ValueSpec;

import javax.annotation.Nullable;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 一份登记过的配置文件：{@link ForgeConfigSpec} 加文件名，读写落到 Forge 1.12.2 的 {@link Configuration}。
 * <p>
 * 每次读都新建一个 {@link Configuration}：它的 {@code load()} 不清旧条目，复用的话文件里删掉的键还留在内存里，
 * 和 1.20.1「删掉的键回默认值」对不上。纠过错、补了缺的键、删了多余的键之后，文件内容和读进来的不一样才写回。
 */
public final class ModConfig {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");

    public enum Type {
        COMMON, CLIENT, SERVER;

        public String extension() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** 新文件第一次生成前从旧版文件里取值 */
    public interface LegacyImport {
        /**
         * @return 新路径 → 旧值（标量是 String，列表是 String[]）；没有旧文件时返回 null
         */
        @Nullable
        Map<List<String>, Object> read(File configDir) throws IOException;

        /** 新文件写好之后调，给旧文件改名留底 */
        void done(File configDir);
    }

    private final Type type;
    private final ForgeConfigSpec spec;
    private final String fileName;
    @Nullable
    private final LegacyImport legacy;

    private File file;
    private Configuration cfg;
    private volatile boolean loaded;
    private long stampTime;
    private long stampSize;

    public ModConfig(Type type, ForgeConfigSpec spec, String fileName) {
        this(type, spec, fileName, null);
    }

    public ModConfig(Type type, ForgeConfigSpec spec, String fileName, @Nullable LegacyImport legacy) {
        if (spec.owner != null) {
            throw new IllegalStateException("同一份配置登记了两次: " + fileName);
        }
        this.type = type;
        this.spec = spec;
        this.fileName = fileName;
        this.legacy = legacy;
        spec.owner = this;
    }

    public Type getType() {
        return type;
    }

    public ForgeConfigSpec getSpec() {
        return spec;
    }

    public String getFileName() {
        return fileName;
    }

    @Nullable
    public File getFullPath() {
        return file;
    }

    public boolean isLoaded() {
        return loaded;
    }

    /** 配置界面要直接改的那份；每次重读都会换成新的，别留着 */
    synchronized Configuration configuration() {
        return cfg;
    }

    synchronized void load(File configDir) {
        File target = new File(configDir, fileName);
        Map<List<String>, Object> imported = null;
        if (!target.exists() && legacy != null) {
            try {
                imported = legacy.read(configDir);
            } catch (IOException | RuntimeException e) {
                // 旧文件不动、不改名，留给服主自己看
                LOGGER.error("读取旧版配置失败，{} 用默认值生成", fileName, e);
            }
        }
        this.file = target;
        Configuration c = open(target);
        readAll(c);
        if (imported != null) {
            for (Map.Entry<List<String>, Object> e : imported.entrySet()) {
                importValue(c, e.getKey(), e.getValue());
            }
        }
        writeIfChanged(c, true);
        this.cfg = c;
        this.loaded = true;
        // 新文件确实写出来了才动旧文件
        if (imported != null && target.isFile() && target.length() > 0) {
            legacy.done(configDir);
        }
    }

    /** 文件的修改时间或大小变了就重读 */
    synchronized boolean reloadIfChanged() {
        if (!loaded) {
            return false;
        }
        if (file.lastModified() == stampTime && file.length() == stampSize) {
            return false;
        }
        reload();
        return true;
    }

    synchronized void reload() {
        Configuration c = open(file);
        readAll(c);
        writeIfChanged(c, true);
        this.cfg = c;
    }

    /** 配置界面改完：内存里的条目被界面直接改过，照同样的规矩过一遍再写回 */
    synchronized boolean applyEdits() {
        if (!loaded || !propertiesChanged(cfg)) {
            return false;
        }
        readAll(cfg);
        writeIfChanged(cfg, true);
        return true;
    }

    // 1.20.1 存完由文件监视发重载；这里不记修改时间，下一次轮询照样会重读并发 Reloading
    synchronized void save() {
        if (!loaded) {
            throw new NullPointerException("Cannot save config value without assigned Config object present");
        }
        writeIfChanged(cfg, false);
    }

    synchronized void write(ConfigValue<?> value, Object v) {
        Property p = property(cfg, value);
        if (value.getSpec().getKind() == Kind.LIST) {
            p.set(toArray(v));
        } else {
            p.set(stringify(v));
        }
    }

    private static Configuration open(File target) {
        return new Configuration(target);
    }

    private void readAll(Configuration c) {
        for (List<String> cat : spec.categories()) {
            String name = category(cat);
            c.getCategory(name);
            c.setCategoryComment(name, spec.getLevelComment(cat));
        }
        for (ConfigValue<?> value : spec.allValues()) {
            ValueSpec vs = value.getSpec();
            Slot slot = slot(c, value);
            Property p = slot.property;
            Object raw = rawOf(slot, vs.getKind());
            Object v = raw;
            if (!vs.test(raw)) {
                v = vs.correct(raw);
                LOGGER.warn("Incorrect key {} was corrected from {} to its default, {}.",
                        String.join(".", value.getPath()), describe(raw), describe(v));
                if (vs.getKind() == Kind.LIST) {
                    p.set(toArray(v));
                } else {
                    p.set(stringify(v));
                }
            }
            value.accept(v);
        }
        tidy(c);
    }

    private void importValue(Configuration c, List<String> path, Object old) {
        ConfigValue<?> value = spec.find(path);
        if (value == null) {
            LOGGER.warn("旧版配置项 {} 在新版里没有，丢弃", String.join(".", path));
            return;
        }
        ValueSpec vs = value.getSpec();
        Object parsed = vs.getKind() == Kind.LIST
                ? (old instanceof String[] ? new ArrayList<Object>(Arrays.asList((String[]) old)) : old)
                : (old instanceof String ? parse((String) old, vs.getKind()) : old);
        if (!vs.test(parsed)) {
            LOGGER.warn("旧版配置项 {} 的值 {} 不在新版的范围里，丢弃，用新默认值 {}",
                    String.join(".", path), describe(parsed), describe(vs.getDefault()));
            return;
        }
        Property p = property(c, value);
        if (vs.getKind() == Kind.LIST) {
            p.set(toArray(parsed));
        } else {
            p.set(stringify(parsed));
        }
        value.accept(parsed);
        LOGGER.info("旧版配置项 {} 改过，沿用 {}", String.join(".", path), describe(parsed));
    }

    private static final class Slot {
        final Property property;
        // 文件里的值和定义形状不同（列表 / 标量）时，拿原值去校验；toml 里这两种本来就是不同的类型，校验必然不过
        final boolean reshaped;
        final Object original;

        Slot(Property property, boolean reshaped, Object original) {
            this.property = property;
            this.reshaped = reshaped;
            this.original = original;
        }
    }

    private static Property property(Configuration c, ConfigValue<?> value) {
        return slot(c, value).property;
    }

    private static Slot slot(Configuration c, ConfigValue<?> value) {
        List<String> path = value.getPath();
        String cat = category(path.subList(0, path.size() - 1));
        String key = path.get(path.size() - 1);
        ValueSpec vs = value.getSpec();
        Kind kind = vs.getKind();
        Property.Type ptype = propertyType(kind);
        ConfigCategory category = c.getCategory(cat);
        Property existing = category.get(key);
        boolean reshaped = false;
        Object original = null;
        String sameShape = null;
        String[] sameShapeList = null;
        if (existing != null && (existing.isList() != (kind == Kind.LIST) || existing.getType() != ptype)) {
            if (existing.isList() != (kind == Kind.LIST)) {
                reshaped = true;
                original = existing.isList() ? new ArrayList<Object>(Arrays.asList(existing.getStringList())) : existing.getString();
            } else if (existing.isList()) {
                sameShapeList = existing.getStringList();
            } else {
                sameShape = existing.getString();
            }
            category.remove(key);
        }
        Property p;
        if (kind == Kind.LIST) {
            p = c.get(cat, key, toArray(vs.getDefault()), vs.getComment(), ptype);
            if (sameShapeList != null) {
                p.set(sameShapeList);
            }
        } else {
            p = c.get(cat, key, stringify(vs.getDefault()), vs.getComment(), ptype);
            if (sameShape != null) {
                p.set(sameShape);
            }
        }
        Range<?> range = vs.getRange();
        if (range != null) {
            if (range.getMin() instanceof Integer) {
                p.setMinValue((Integer) range.getMin());
                p.setMaxValue((Integer) range.getMax());
            } else if (range.getMin() instanceof Double) {
                p.setMinValue((Double) range.getMin());
                p.setMaxValue((Double) range.getMax());
            }
        }
        if (kind == Kind.ENUM && value instanceof ForgeConfigSpec.EnumValue) {
            List<String> allowed = new ArrayList<>();
            for (Enum<?> e : ((ForgeConfigSpec.EnumValue<?>) value).getEnumClass().getEnumConstants()) {
                if (vs.test(e)) {
                    allowed.add(e.name());
                }
            }
            p.setValidValues(allowed.toArray(new String[0]));
        }
        return new Slot(p, reshaped, original);
    }

    private static Object rawOf(Slot slot, Kind kind) {
        if (slot.reshaped) {
            return slot.original;
        }
        Property p = slot.property;
        if (kind == Kind.LIST) {
            return new ArrayList<Object>(Arrays.asList(p.getStringList()));
        }
        return parse(p.getString(), kind);
    }

    static Object parse(String s, Kind kind) {
        if (s == null) {
            return null;
        }
        switch (kind) {
            case BOOLEAN:
                if (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false")) {
                    return Boolean.valueOf(s);
                }
                return s;
            case INT:
            case LONG:
            case DOUBLE:
                return number(s);
            default:
                return s;
        }
    }

    private static Object number(String s) {
        String t = s.trim();
        try {
            long l = Long.parseLong(t);
            if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) {
                return (int) l;
            }
            return l;
        } catch (NumberFormatException ignored) {
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException ignored) {
        }
        return s;
    }

    static String stringify(Object v) {
        if (v instanceof Enum) {
            return ((Enum<?>) v).name();
        }
        return String.valueOf(v);
    }

    static String[] toArray(Object v) {
        if (v instanceof List) {
            List<?> list = (List<?>) v;
            String[] out = new String[list.size()];
            for (int i = 0; i < out.length; i++) {
                out[i] = String.valueOf(list.get(i));
            }
            return out;
        }
        return new String[0];
    }

    private static String describe(Object v) {
        return v instanceof Object[] ? Arrays.toString((Object[]) v) : String.valueOf(v);
    }

    private static Property.Type propertyType(Kind kind) {
        switch (kind) {
            case BOOLEAN:
                return Property.Type.BOOLEAN;
            case INT:
            case LONG:
                return Property.Type.INTEGER;
            case DOUBLE:
                return Property.Type.DOUBLE;
            default:
                return Property.Type.STRING;
        }
    }

    static String category(List<String> path) {
        return String.join(".", path);
    }

    // 1.20.1 纠错时会删掉定义里没有的键和小节
    private void tidy(Configuration c) {
        Set<String> known = new HashSet<>();
        for (List<String> cat : spec.categories()) {
            for (int i = 1; i <= cat.size(); i++) {
                known.add(category(cat.subList(0, i)).toLowerCase(Locale.ENGLISH));
            }
        }
        for (String name : c.getCategoryNames()) {
            if (!known.contains(name) && c.hasCategory(name)) {
                c.removeCategory(c.getCategory(name));
            }
        }
        for (List<String> cat : spec.categories()) {
            String name = category(cat);
            List<String> order = new ArrayList<>();
            for (ConfigValue<?> value : spec.allValues()) {
                List<String> p = value.getPath();
                if (p.subList(0, p.size() - 1).equals(cat)) {
                    order.add(p.get(p.size() - 1));
                }
            }
            ConfigCategory category = c.getCategory(name);
            for (String key : new ArrayList<>(category.keySet())) {
                if (!order.contains(key)) {
                    category.remove(key);
                }
            }
            c.setCategoryPropertyOrder(name, order);
        }
    }

    private static boolean propertiesChanged(Configuration c) {
        for (String name : c.getCategoryNames()) {
            for (Property p : c.getCategory(name).values()) {
                if (p.hasChanged()) {
                    return true;
                }
            }
        }
        return false;
    }

    private void writeIfChanged(Configuration c, boolean stamp) {
        try {
            String text = render(c);
            String old = file.exists() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : null;
            if (!text.equals(old)) {
                File parent = file.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            LOGGER.error("写配置文件 {} 失败", file, e);
        }
        if (stamp) {
            stampTime = file.lastModified();
            stampSize = file.length();
        }
    }

    // 和 Configuration.save() 写出来的一字不差，只是先落到字符串里好比较
    static String render(Configuration c) throws IOException {
        StringWriter sw = new StringWriter();
        BufferedWriter out = new BufferedWriter(sw);
        out.write("# Configuration file" + Configuration.NEW_LINE + Configuration.NEW_LINE);
        for (String name : c.getCategoryNames()) {
            ConfigCategory cat = c.getCategory(name);
            if (!cat.isChild()) {
                cat.write(out, 0);
                out.newLine();
            }
        }
        out.flush();
        return sw.toString();
    }
}
