package pers.roinflam.kuvalich.mc112.config;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 照 Forge 1.20.1 {@code ForgeConfigSpec} 的写法：定义代码、取值、默认值、范围、说明、纠错都和那边一样，
 * 只是底下的文件换成 1.12.2 自带的 {@code .cfg}（读写在 {@link ModConfig}）。
 * <p>
 * 分类就是 {@code push} 的路径，键名不变。越界的数夹到边界、类型不对的回默认值、列表里不合格的元素剔掉，
 * 都照 1.20.1 的 {@code Range.correct} / {@code ValueSpec.correct}。
 */
public final class ForgeConfigSpec {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");

    private final List<ConfigValue<?>> values;
    private final List<List<String>> categories;
    private final Map<List<String>, String> levelComments;
    private final UnmodifiableConfig valueTree;

    @Nullable
    volatile ModConfig owner;

    private ForgeConfigSpec(List<ConfigValue<?>> values, Map<List<String>, String> levelComments) {
        this.values = Collections.unmodifiableList(new ArrayList<>(values));
        this.levelComments = levelComments;
        List<List<String>> cats = new ArrayList<>();
        Tree root = new Tree();
        for (ConfigValue<?> value : this.values) {
            List<String> cat = value.path.subList(0, value.path.size() - 1);
            if (!cats.contains(cat)) {
                cats.add(Collections.unmodifiableList(new ArrayList<>(cat)));
            }
            Tree node = root;
            for (String part : cat) {
                Object child = node.map.get(part);
                if (!(child instanceof Tree)) {
                    child = new Tree();
                    node.map.put(part, child);
                }
                node = (Tree) child;
            }
            node.map.put(value.path.get(value.path.size() - 1), value);
        }
        this.categories = Collections.unmodifiableList(cats);
        this.valueTree = root;
    }

    public boolean isLoaded() {
        ModConfig config = owner;
        return config != null && config.isLoaded();
    }

    public UnmodifiableConfig getValues() {
        return valueTree;
    }

    @Nullable
    public String getLevelComment(List<String> path) {
        return levelComments.get(path);
    }

    public void save() {
        ModConfig config = owner;
        Objects.requireNonNull(config, "Cannot save config value without assigned Config object present");
        config.save();
    }

    /** 全部配置项，按定义先后 */
    public List<ConfigValue<?>> allValues() {
        return values;
    }

    /** 出现过的分类路径，按第一次出现的先后 */
    public List<List<String>> categories() {
        return categories;
    }

    @Nullable
    public ConfigValue<?> find(List<String> path) {
        for (ConfigValue<?> value : values) {
            if (value.path.equals(path)) {
                return value;
            }
        }
        return null;
    }

    private static final class Tree implements UnmodifiableConfig {
        private final Map<String, Object> map = new LinkedHashMap<>();

        @Override
        public Map<String, Object> valueMap() {
            return Collections.unmodifiableMap(map);
        }
    }

    /** 文件里存的是哪种值；决定读写 {@code .cfg} 时怎么解析 */
    public enum Kind {
        BOOLEAN, INT, LONG, DOUBLE, STRING, ENUM, LIST
    }

    public static class Builder {
        private final List<ConfigValue<?>> values = new ArrayList<>();
        private final Map<List<String>, String> levelComments = new HashMap<>();
        private final List<String> currentPath = new ArrayList<>();
        private BuilderContext context = new BuilderContext();

        //Object
        public <T> ConfigValue<T> define(String path, T defaultValue) {
            return define(split(path), defaultValue);
        }

        public <T> ConfigValue<T> define(List<String> path, T defaultValue) {
            return define(path, defaultValue, o -> o != null && defaultValue.getClass().isAssignableFrom(o.getClass()));
        }

        public <T> ConfigValue<T> define(String path, T defaultValue, Predicate<Object> validator) {
            return define(split(path), defaultValue, validator);
        }

        public <T> ConfigValue<T> define(List<String> path, T defaultValue, Predicate<Object> validator) {
            Objects.requireNonNull(defaultValue, "Default value can not be null");
            return define(path, () -> defaultValue, validator);
        }

        public <T> ConfigValue<T> define(String path, Supplier<T> defaultSupplier, Predicate<Object> validator) {
            return define(split(path), defaultSupplier, validator);
        }

        public <T> ConfigValue<T> define(List<String> path, Supplier<T> defaultSupplier, Predicate<Object> validator) {
            return define(path, defaultSupplier, validator, Object.class);
        }

        public <T> ConfigValue<T> define(List<String> path, Supplier<T> defaultSupplier, Predicate<Object> validator, Class<?> clazz) {
            context.setClazz(clazz);
            List<String> full = fullPath(path);
            ValueSpec spec = new ValueSpec(defaultSupplier, validator, context, full, kindOf(clazz, defaultSupplier.get()));
            context = new BuilderContext();
            return new ConfigValue<>(this, full, defaultSupplier, spec);
        }

        public <V extends Comparable<? super V>> ConfigValue<V> defineInRange(String path, V defaultValue, V min, V max, Class<V> clazz) {
            return defineInRange(split(path), defaultValue, min, max, clazz);
        }

        public <V extends Comparable<? super V>> ConfigValue<V> defineInRange(List<String> path, V defaultValue, V min, V max, Class<V> clazz) {
            return defineInRange(path, (Supplier<V>) () -> defaultValue, min, max, clazz);
        }

        public <V extends Comparable<? super V>> ConfigValue<V> defineInRange(String path, Supplier<V> defaultSupplier, V min, V max, Class<V> clazz) {
            return defineInRange(split(path), defaultSupplier, min, max, clazz);
        }

        public <V extends Comparable<? super V>> ConfigValue<V> defineInRange(List<String> path, Supplier<V> defaultSupplier, V min, V max, Class<V> clazz) {
            Range<V> range = new Range<>(clazz, min, max);
            context.setRange(range);
            comment("Range: " + range);
            if (min.compareTo(max) > 0) {
                throw new IllegalArgumentException("Range min most be less then max.");
            }
            return define(path, defaultSupplier, range, clazz);
        }

        public <T> ConfigValue<T> defineInList(String path, T defaultValue, Collection<? extends T> acceptableValues) {
            return defineInList(split(path), defaultValue, acceptableValues);
        }

        public <T> ConfigValue<T> defineInList(List<String> path, T defaultValue, Collection<? extends T> acceptableValues) {
            return define(path, () -> defaultValue, o -> o != null && acceptableValues.contains(o));
        }

        public <T> ConfigValue<List<? extends T>> defineList(String path, List<? extends T> defaultValue, Predicate<Object> elementValidator) {
            return defineList(split(path), defaultValue, elementValidator);
        }

        public <T> ConfigValue<List<? extends T>> defineList(String path, Supplier<List<? extends T>> defaultSupplier, Predicate<Object> elementValidator) {
            return defineList(split(path), defaultSupplier, elementValidator);
        }

        public <T> ConfigValue<List<? extends T>> defineList(List<String> path, List<? extends T> defaultValue, Predicate<Object> elementValidator) {
            return defineList(path, () -> defaultValue, elementValidator);
        }

        public <T> ConfigValue<List<? extends T>> defineList(List<String> path, Supplier<List<? extends T>> defaultSupplier, Predicate<Object> elementValidator) {
            return list(path, defaultSupplier, elementValidator, false);
        }

        public <T> ConfigValue<List<? extends T>> defineListAllowEmpty(String path, List<? extends T> defaultValue, Predicate<Object> elementValidator) {
            return defineListAllowEmpty(split(path), defaultValue, elementValidator);
        }

        public <T> ConfigValue<List<? extends T>> defineListAllowEmpty(List<String> path, List<? extends T> defaultValue, Predicate<Object> elementValidator) {
            return list(path, () -> defaultValue, elementValidator, true);
        }

        private <T> ConfigValue<List<? extends T>> list(List<String> path, Supplier<List<? extends T>> defaultSupplier,
                                                        Predicate<Object> elementValidator, boolean allowEmpty) {
            context.setClazz(List.class);
            List<String> full = fullPath(path);
            Predicate<Object> validator = x -> x instanceof List && ((List<?>) x).stream().allMatch(elementValidator);
            ValueSpec spec = new ValueSpec(defaultSupplier, validator, context, full, Kind.LIST) {
                @Override
                public Object correct(Object value) {
                    if (!(value instanceof List) || (!allowEmpty && ((List<?>) value).isEmpty())) {
                        return getDefault();
                    }
                    List<?> list = new ArrayList<>((List<?>) value);
                    list.removeIf(elementValidator.negate());
                    if (list.isEmpty()) {
                        return getDefault();
                    }
                    return list;
                }
            };
            context = new BuilderContext();
            return new ConfigValue<>(this, full, defaultSupplier, spec);
        }

        //Enum
        public <V extends Enum<V>> EnumValue<V> defineEnum(String path, V defaultValue) {
            return defineEnum(split(path), defaultValue);
        }

        public <V extends Enum<V>> EnumValue<V> defineEnum(List<String> path, V defaultValue) {
            return defineEnum(path, defaultValue, defaultValue.getDeclaringClass().getEnumConstants());
        }

        @SafeVarargs
        public final <V extends Enum<V>> EnumValue<V> defineEnum(String path, V defaultValue, V... acceptableValues) {
            return defineEnum(split(path), defaultValue, Arrays.asList(acceptableValues));
        }

        @SafeVarargs
        public final <V extends Enum<V>> EnumValue<V> defineEnum(List<String> path, V defaultValue, V... acceptableValues) {
            return defineEnum(path, defaultValue, Arrays.asList(acceptableValues));
        }

        public <V extends Enum<V>> EnumValue<V> defineEnum(String path, V defaultValue, Collection<V> acceptableValues) {
            return defineEnum(split(path), defaultValue, acceptableValues);
        }

        public <V extends Enum<V>> EnumValue<V> defineEnum(List<String> path, V defaultValue, Collection<V> acceptableValues) {
            Class<V> clazz = defaultValue.getDeclaringClass();
            return defineEnum(path, () -> defaultValue, obj -> {
                if (obj instanceof Enum) {
                    return acceptableValues.contains(obj);
                }
                if (obj == null) {
                    return false;
                }
                V v = byName(clazz, obj);
                return v != null && acceptableValues.contains(v);
            }, clazz);
        }

        public <V extends Enum<V>> EnumValue<V> defineEnum(String path, V defaultValue, Predicate<Object> validator) {
            return defineEnum(split(path), () -> defaultValue, validator, defaultValue.getDeclaringClass());
        }

        public <V extends Enum<V>> EnumValue<V> defineEnum(List<String> path, Supplier<V> defaultSupplier, Predicate<Object> validator, Class<V> clazz) {
            context.setClazz(clazz);
            V[] allowedValues = clazz.getEnumConstants();
            comment("Allowed Values: " + Arrays.stream(allowedValues).filter(validator).map(Enum::name).collect(Collectors.joining(", ")));
            List<String> full = fullPath(path);
            ValueSpec spec = new ValueSpec(defaultSupplier, validator, context, full, Kind.ENUM);
            context = new BuilderContext();
            return new EnumValue<>(this, full, defaultSupplier, spec, clazz);
        }

        //boolean
        public BooleanValue define(String path, boolean defaultValue) {
            return define(split(path), defaultValue);
        }

        public BooleanValue define(List<String> path, boolean defaultValue) {
            return define(path, (Supplier<Boolean>) () -> defaultValue);
        }

        public BooleanValue define(String path, Supplier<Boolean> defaultSupplier) {
            return define(split(path), defaultSupplier);
        }

        public BooleanValue define(List<String> path, Supplier<Boolean> defaultSupplier) {
            context.setClazz(Boolean.class);
            List<String> full = fullPath(path);
            ValueSpec spec = new ValueSpec(defaultSupplier, o -> {
                if (o instanceof String) {
                    return ((String) o).equalsIgnoreCase("true") || ((String) o).equalsIgnoreCase("false");
                }
                return o instanceof Boolean;
            }, context, full, Kind.BOOLEAN);
            context = new BuilderContext();
            return new BooleanValue(this, full, defaultSupplier, spec);
        }

        //Double
        public DoubleValue defineInRange(String path, double defaultValue, double min, double max) {
            return defineInRange(split(path), defaultValue, min, max);
        }

        public DoubleValue defineInRange(List<String> path, double defaultValue, double min, double max) {
            return defineInRange(path, (Supplier<Double>) () -> defaultValue, min, max);
        }

        public DoubleValue defineInRange(String path, Supplier<Double> defaultSupplier, double min, double max) {
            return defineInRange(split(path), defaultSupplier, min, max);
        }

        public DoubleValue defineInRange(List<String> path, Supplier<Double> defaultSupplier, double min, double max) {
            ConfigValue<Double> raw = defineInRange(path, defaultSupplier, min, max, Double.class);
            return new DoubleValue(this, raw.path, defaultSupplier, values.remove(values.size() - 1).valueSpec);
        }

        //Ints
        public IntValue defineInRange(String path, int defaultValue, int min, int max) {
            return defineInRange(split(path), defaultValue, min, max);
        }

        public IntValue defineInRange(List<String> path, int defaultValue, int min, int max) {
            return defineInRange(path, (Supplier<Integer>) () -> defaultValue, min, max);
        }

        public IntValue defineInRange(String path, Supplier<Integer> defaultSupplier, int min, int max) {
            return defineInRange(split(path), defaultSupplier, min, max);
        }

        public IntValue defineInRange(List<String> path, Supplier<Integer> defaultSupplier, int min, int max) {
            ConfigValue<Integer> raw = defineInRange(path, defaultSupplier, min, max, Integer.class);
            return new IntValue(this, raw.path, defaultSupplier, values.remove(values.size() - 1).valueSpec);
        }

        //Longs
        public LongValue defineInRange(String path, long defaultValue, long min, long max) {
            return defineInRange(split(path), defaultValue, min, max);
        }

        public LongValue defineInRange(List<String> path, long defaultValue, long min, long max) {
            return defineInRange(path, (Supplier<Long>) () -> defaultValue, min, max);
        }

        public LongValue defineInRange(String path, Supplier<Long> defaultSupplier, long min, long max) {
            return defineInRange(split(path), defaultSupplier, min, max);
        }

        public LongValue defineInRange(List<String> path, Supplier<Long> defaultSupplier, long min, long max) {
            ConfigValue<Long> raw = defineInRange(path, defaultSupplier, min, max, Long.class);
            return new LongValue(this, raw.path, defaultSupplier, values.remove(values.size() - 1).valueSpec);
        }

        public Builder comment(String comment) {
            context.addComment(comment);
            return this;
        }

        public Builder comment(String... comment) {
            for (int i = 0; i < comment.length; i++) {
                Objects.requireNonNull(comment[i], "Comment string at " + i + " is null.");
            }
            for (String s : comment) {
                context.addComment(s);
            }
            return this;
        }

        // 1.12.2 的配置界面不读这个，留着是为了定义代码原样能编
        public Builder translation(String translationKey) {
            return this;
        }

        public Builder worldRestart() {
            return this;
        }

        public Builder push(String path) {
            return push(split(path));
        }

        public Builder push(List<String> path) {
            currentPath.addAll(path);
            if (context.hasComment()) {
                levelComments.put(new ArrayList<>(currentPath), context.buildComment());
                context.clearComment();
            }
            context.ensureEmpty();
            return this;
        }

        public Builder pop() {
            return pop(1);
        }

        public Builder pop(int count) {
            if (count > currentPath.size()) {
                throw new IllegalArgumentException("Attempted to pop " + count + " elements when we only had: " + currentPath);
            }
            for (int x = 0; x < count; x++) {
                currentPath.remove(currentPath.size() - 1);
            }
            return this;
        }

        public ForgeConfigSpec build() {
            context.ensureEmpty();
            ForgeConfigSpec ret = new ForgeConfigSpec(values, levelComments);
            values.forEach(v -> v.spec = ret);
            return ret;
        }

        private List<String> fullPath(List<String> path) {
            List<String> tmp = new ArrayList<>(currentPath.size() + path.size());
            tmp.addAll(currentPath);
            tmp.addAll(path);
            // .cfg 的属性必须落在某个分类里
            if (tmp.size() < 2) {
                throw new IllegalArgumentException("1.12.2 的 .cfg 不支持不在分类里的配置项: " + tmp);
            }
            for (ConfigValue<?> v : values) {
                if (v.path.equals(tmp)) {
                    throw new IllegalArgumentException("配置项重复定义: " + String.join(".", tmp));
                }
            }
            return Collections.unmodifiableList(tmp);
        }

        private static Kind kindOf(Class<?> clazz, Object def) {
            Class<?> c = clazz == Object.class && def != null ? def.getClass() : clazz;
            if (c == Boolean.class) {
                return Kind.BOOLEAN;
            }
            if (c == Integer.class) {
                return Kind.INT;
            }
            if (c == Long.class) {
                return Kind.LONG;
            }
            if (c == Double.class) {
                return Kind.DOUBLE;
            }
            if (c == String.class) {
                return Kind.STRING;
            }
            if (c != null && c.isEnum()) {
                return Kind.ENUM;
            }
            if (c != null && List.class.isAssignableFrom(c)) {
                return Kind.LIST;
            }
            throw new IllegalArgumentException("1.12.2 的 .cfg 存不了这种配置值: " + c);
        }
    }

    private static final class BuilderContext {
        private final List<String> comment = new ArrayList<>();
        private Range<?> range;
        private Class<?> clazz;

        void addComment(String value) {
            Objects.requireNonNull(value, "Passed in null value for comment");
            comment.add(value);
        }

        void clearComment() {
            comment.clear();
        }

        boolean hasComment() {
            return !comment.isEmpty();
        }

        String buildComment() {
            return String.join("\n", comment);
        }

        void setRange(Range<?> value) {
            this.range = value;
            this.clazz = value.getClazz();
        }

        void setClazz(Class<?> clazz) {
            this.clazz = clazz;
        }

        void ensureEmpty() {
            if (hasComment()) {
                throw new IllegalStateException("Non-empty comment when empty expected");
            }
            if (range != null) {
                throw new IllegalStateException("Non-null range when null expected");
            }
        }
    }

    public static class Range<V extends Comparable<? super V>> implements Predicate<Object> {
        private final Class<? extends V> clazz;
        private final V min;
        private final V max;

        private Range(Class<V> clazz, V min, V max) {
            this.clazz = clazz;
            this.min = min;
            this.max = max;
        }

        public Class<? extends V> getClazz() {
            return clazz;
        }

        public V getMin() {
            return min;
        }

        public V getMax() {
            return max;
        }

        private boolean isNumber(Object other) {
            return Number.class.isAssignableFrom(clazz) && other instanceof Number;
        }

        @Override
        public boolean test(Object t) {
            if (isNumber(t)) {
                double n = ((Number) t).doubleValue();
                return ((Number) min).doubleValue() <= n && n <= ((Number) max).doubleValue();
            }
            if (!clazz.isInstance(t)) {
                return false;
            }
            V c = clazz.cast(t);
            return c.compareTo(min) >= 0 && c.compareTo(max) <= 0;
        }

        public Object correct(Object value, Object def) {
            if (isNumber(value)) {
                double n = ((Number) value).doubleValue();
                return n < ((Number) min).doubleValue() ? min : n > ((Number) max).doubleValue() ? max : value;
            }
            if (!clazz.isInstance(value)) {
                return def;
            }
            V c = clazz.cast(value);
            return c.compareTo(min) < 0 ? min : c.compareTo(max) > 0 ? max : value;
        }

        @Override
        public String toString() {
            if (clazz == Integer.class) {
                if (max.equals(Integer.MAX_VALUE)) {
                    return "> " + min;
                } else if (min.equals(Integer.MIN_VALUE)) {
                    return "< " + max;
                }
            }
            return min + " ~ " + max;
        }
    }

    public static class ValueSpec {
        @Nullable
        private final String comment;
        @Nullable
        private final Range<?> range;
        private final Class<?> clazz;
        private final Supplier<?> supplier;
        private final Predicate<Object> validator;
        private final Kind kind;

        private ValueSpec(Supplier<?> supplier, Predicate<Object> validator, BuilderContext context, List<String> path, Kind kind) {
            Objects.requireNonNull(supplier, "Default supplier can not be null");
            Objects.requireNonNull(validator, "Validator can not be null");
            String text = context.hasComment() ? context.buildComment() : null;
            if (text != null && context.comment.stream().allMatch(s -> s.trim().isEmpty())) {
                // 照 1.20.1 正式环境：记一条警告，换成固定的提示
                LOGGER.warn("Detected a comment that is all whitespace for config option {}", String.join(".", path));
                text = "A developer of this mod has defined this config option with a blank comment, which causes obscure bugs in Forge's config system and will cause a crash in the future. Please report this to the mod author.";
            }
            this.comment = text;
            this.range = context.range;
            this.clazz = context.clazz;
            this.supplier = supplier;
            this.validator = validator;
            this.kind = kind;
        }

        @Nullable
        public String getComment() {
            return comment;
        }

        @Nullable
        public Range<?> getRange() {
            return range;
        }

        public Class<?> getClazz() {
            return clazz;
        }

        public Kind getKind() {
            return kind;
        }

        public boolean test(Object value) {
            return validator.test(value);
        }

        public Object correct(Object value) {
            return range == null ? getDefault() : range.correct(value, getDefault());
        }

        public Object getDefault() {
            return supplier.get();
        }
    }

    public static class ConfigValue<T> implements Supplier<T> {
        private final Builder parent;
        private final List<String> path;
        private final Supplier<T> defaultSupplier;
        final ValueSpec valueSpec;

        ForgeConfigSpec spec;

        // ModConfig 每次读完文件把纠过错的值放进来；get 只读这一份
        private volatile Object current;

        ConfigValue(Builder parent, List<String> path, Supplier<T> defaultSupplier, ValueSpec valueSpec) {
            this.parent = parent;
            this.path = path;
            this.defaultSupplier = defaultSupplier;
            this.valueSpec = valueSpec;
            this.parent.values.add(this);
        }

        public List<String> getPath() {
            return new ArrayList<>(path);
        }

        public ValueSpec getSpec() {
            return valueSpec;
        }

        /**
         * 1.20.1 正式环境的行为：配置文件还没读进来时返回默认值。
         */
        @Override
        @SuppressWarnings("unchecked")
        public T get() {
            Objects.requireNonNull(spec, "Cannot get config value before spec is built");
            Object value = current;
            if (value == null || !spec.isLoaded()) {
                return defaultSupplier.get();
            }
            return (T) value;
        }

        public T getDefault() {
            return defaultSupplier.get();
        }

        public Builder next() {
            return parent;
        }

        public void save() {
            Objects.requireNonNull(spec, "Cannot save config value before spec is built");
            spec.save();
        }

        public void set(T value) {
            Objects.requireNonNull(spec, "Cannot set config value before spec is built");
            ModConfig config = spec.owner;
            if (config == null || !config.isLoaded()) {
                throw new NullPointerException("Cannot set config value without assigned Config object present");
            }
            config.write(this, value);
            this.current = value;
        }

        public void clearCache() {
        }

        /** 文件里读出、纠过错的值转成调用方拿到的类型 */
        Object convert(Object stored) {
            return stored;
        }

        void accept(Object stored) {
            this.current = convert(stored);
        }
    }

    public static class BooleanValue extends ConfigValue<Boolean> {
        BooleanValue(Builder parent, List<String> path, Supplier<Boolean> defaultSupplier, ValueSpec spec) {
            super(parent, path, defaultSupplier, spec);
        }

        @Override
        Object convert(Object stored) {
            return stored instanceof String ? Boolean.valueOf((String) stored) : stored;
        }
    }

    public static class IntValue extends ConfigValue<Integer> {
        IntValue(Builder parent, List<String> path, Supplier<Integer> defaultSupplier, ValueSpec spec) {
            super(parent, path, defaultSupplier, spec);
        }

        @Override
        Object convert(Object stored) {
            return stored instanceof Number ? ((Number) stored).intValue() : stored;
        }
    }

    public static class LongValue extends ConfigValue<Long> {
        LongValue(Builder parent, List<String> path, Supplier<Long> defaultSupplier, ValueSpec spec) {
            super(parent, path, defaultSupplier, spec);
        }

        @Override
        Object convert(Object stored) {
            return stored instanceof Number ? ((Number) stored).longValue() : stored;
        }
    }

    public static class DoubleValue extends ConfigValue<Double> {
        DoubleValue(Builder parent, List<String> path, Supplier<Double> defaultSupplier, ValueSpec spec) {
            super(parent, path, defaultSupplier, spec);
        }

        @Override
        Object convert(Object stored) {
            return stored instanceof Number ? ((Number) stored).doubleValue() : stored;
        }
    }

    public static class EnumValue<T extends Enum<T>> extends ConfigValue<T> {
        private final Class<T> clazz;

        EnumValue(Builder parent, List<String> path, Supplier<T> defaultSupplier, ValueSpec spec, Class<T> clazz) {
            super(parent, path, defaultSupplier, spec);
            this.clazz = clazz;
        }

        public Class<T> getEnumClass() {
            return clazz;
        }

        @Override
        Object convert(Object stored) {
            if (stored instanceof Enum || stored == null) {
                return stored;
            }
            T v = byName(clazz, stored);
            return v != null ? v : getDefault();
        }
    }

    // 1.20.1 默认的 EnumGetMethod.NAME_IGNORECASE
    @Nullable
    static <V extends Enum<V>> V byName(Class<V> clazz, Object name) {
        String s = String.valueOf(name);
        for (V v : clazz.getEnumConstants()) {
            if (v.name().equalsIgnoreCase(s)) {
                return v;
            }
        }
        return null;
    }

    private static List<String> split(String path) {
        return new ArrayList<>(Arrays.asList(path.split("\\.", -1)));
    }

}
