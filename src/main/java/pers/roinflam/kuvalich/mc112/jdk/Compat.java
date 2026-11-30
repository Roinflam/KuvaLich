package pers.roinflam.kuvalich.mc112.jdk;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Function;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Java 9 以上库方法在 Java 8 上的替身，名字和行为照 JDK 原方法（空元素、重复键照样抛异常）。
 * 调用处只把 {@code List.of(...)} 换成 {@code Compat.listOf(...)}、{@code s.strip()} 换成 {@code Compat.strip(s)} 这样，
 * 别的不动，以后和 1.20.1 对着合并时一眼能看出来。
 */
public final class Compat {

    private Compat() {
    }

    @SafeVarargs
    public static <E> List<E> listOf(E... elements) {
        List<E> list = new ArrayList<>(elements.length);
        for (E e : elements) {
            list.add(Objects.requireNonNull(e));
        }
        return Collections.unmodifiableList(list);
    }

    @SafeVarargs
    public static <E> Set<E> setOf(E... elements) {
        Set<E> set = new LinkedHashSet<>(elements.length * 2);
        for (E e : elements) {
            if (!set.add(Objects.requireNonNull(e))) {
                throw new IllegalArgumentException("duplicate element: " + e);
            }
        }
        return Collections.unmodifiableSet(set);
    }

    public static <K, V> Map<K, V> mapOf() {
        return Collections.emptyMap();
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1) {
        return mapOfPairs(k1, v1);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2) {
        return mapOfPairs(k1, v1, k2, v2);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3) {
        return mapOfPairs(k1, v1, k2, v2, k3, v3);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4) {
        return mapOfPairs(k1, v1, k2, v2, k3, v3, k4, v4);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5) {
        return mapOfPairs(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
                                         K k6, V v6) {
        return mapOfPairs(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
                                         K k6, V v6, K k7, V v7) {
        return mapOfPairs(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
                                         K k6, V v6, K k7, V v7, K k8, V v8) {
        return mapOfPairs(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
                                         K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9) {
        return mapOfPairs(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8, k9, v9);
    }

    public static <K, V> Map<K, V> mapOf(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5,
                                         K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9, K k10, V v10) {
        return mapOfPairs(k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8, k9, v9, k10, v10);
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> mapOfPairs(Object... kv) {
        Map<K, V> map = new LinkedHashMap<>(kv.length);
        for (int i = 0; i < kv.length; i += 2) {
            K k = (K) Objects.requireNonNull(kv[i]);
            V v = (V) Objects.requireNonNull(kv[i + 1]);
            if (map.put(k, v) != null) {
                throw new IllegalArgumentException("duplicate key: " + k);
            }
        }
        return Collections.unmodifiableMap(map);
    }

    public static <E> List<E> listCopyOf(Collection<? extends E> coll) {
        List<E> list = new ArrayList<>(coll.size());
        for (E e : coll) {
            list.add(Objects.requireNonNull(e));
        }
        return Collections.unmodifiableList(list);
    }

    public static <E> Set<E> setCopyOf(Collection<? extends E> coll) {
        Set<E> set = new LinkedHashSet<>(coll.size() * 2);
        for (E e : coll) {
            set.add(Objects.requireNonNull(e));
        }
        return Collections.unmodifiableSet(set);
    }

    public static <K, V> Map<K, V> mapCopyOf(Map<? extends K, ? extends V> map) {
        Map<K, V> copy = new LinkedHashMap<>(map.size() * 2);
        for (Map.Entry<? extends K, ? extends V> e : map.entrySet()) {
            copy.put(Objects.requireNonNull(e.getKey()), Objects.requireNonNull(e.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    /** {@code Stream.toList()}：不可改、允许空元素，所以不能用 {@code Collectors.toList()} 直接顶 */
    public static <T> Collector<T, ?, List<T>> toList() {
        return Collectors.collectingAndThen(Collectors.toList(), Collections::unmodifiableList);
    }

    // String.strip / isBlank 认的是 Character.isWhitespace，和 trim() 的「<= 空格」不一样
    public static String strip(String s) {
        return stripTrailing(stripLeading(s));
    }

    public static String stripLeading(String s) {
        int i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            if (!Character.isWhitespace(cp)) {
                break;
            }
            i += Character.charCount(cp);
        }
        return s.substring(i);
    }

    public static String stripTrailing(String s) {
        int end = s.length();
        while (end > 0) {
            int cp = s.codePointBefore(end);
            if (!Character.isWhitespace(cp)) {
                break;
            }
            end -= Character.charCount(cp);
        }
        return s.substring(0, end);
    }

    public static boolean isBlank(String s) {
        return stripLeading(s).isEmpty();
    }

    /** 和 {@code String.lines()} 一样按 \n、\r、\r\n 断行，末尾的空行不算 */
    public static Stream<String> lines(String s) {
        return new BufferedReader(new StringReader(s)).lines();
    }

    public static String codePointToString(int codePoint) {
        return new String(Character.toChars(codePoint));
    }

    public static int compare(CharSequence a, CharSequence b) {
        int n = Math.min(a.length(), b.length());
        for (int i = 0; i < n; i++) {
            char x = a.charAt(i);
            char y = b.charAt(i);
            if (x != y) {
                return x - y;
            }
        }
        return a.length() - b.length();
    }

    public static <T> boolean isEmpty(Optional<T> optional) {
        return !optional.isPresent();
    }

    public static Path pathOf(String first, String... more) {
        return Paths.get(first, more);
    }

    public static Path pathOf(URI uri) {
        return Paths.get(uri);
    }

    /** 照 {@code Files.readString}：严格解码，坏字节抛异常，不悄悄换成问号 */
    public static String readString(Path path) throws IOException {
        return readString(path, StandardCharsets.UTF_8);
    }

    public static String readString(Path path, Charset charset) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        return charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
    }

    public static Path writeString(Path path, CharSequence csq, OpenOption... options) throws IOException {
        return writeString(path, csq, StandardCharsets.UTF_8, options);
    }

    public static Path writeString(Path path, CharSequence csq, Charset charset, OpenOption... options)
            throws IOException {
        ByteBuffer buf = charset.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(csq));
        byte[] bytes = new byte[buf.remaining()];
        buf.get(bytes);
        return Files.write(path, bytes, options);
    }

    /**
     * Java 17 的 {@code SplittableRandom.nextFloat()} 是 RandomGenerator 的默认实现：取 nextInt() 的高 24 位。
     * 玄骸的名字、性格按种子出，这里要和 1.20.1 出同一串数。
     */
    public static float nextFloat(SplittableRandom random) {
        return (random.nextInt() >>> 8) * 0x1.0p-24f;
    }

    /** Java 8 没有 {@code MethodHandles.privateLookupIn}；新 JDK 上照用原方法，Java 8 上用 Lookup 的私有构造器拿全权限 */
    public static MethodHandles.Lookup privateLookupIn(Class<?> target, MethodHandles.Lookup caller)
            throws IllegalAccessException {
        try {
            Method m = MethodHandles.class.getMethod("privateLookupIn", Class.class, MethodHandles.Lookup.class);
            return (MethodHandles.Lookup) m.invoke(null, target, caller);
        } catch (NoSuchMethodException e) {
            try {
                Constructor<MethodHandles.Lookup> c = MethodHandles.Lookup.class.getDeclaredConstructor(Class.class);
                c.setAccessible(true);
                return c.newInstance(target);
            } catch (ReflectiveOperationException ex) {
                IllegalAccessException iae = new IllegalAccessException(ex.toString());
                iae.initCause(ex);
                throw iae;
            }
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof IllegalAccessException) {
                throw (IllegalAccessException) e.getCause();
            }
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@code Files.mismatch}：内容相同返回 -1，否则返回第一个不同字节的位置 */
    public static long mismatch(Path a, Path b) throws IOException {
        if (Files.isSameFile(a, b)) {
            return -1L;
        }
        byte[] x = Files.readAllBytes(a);
        byte[] y = Files.readAllBytes(b);
        int n = Math.min(x.length, y.length);
        for (int i = 0; i < n; i++) {
            if (x[i] != y[i]) {
                return i;
            }
        }
        return x.length == y.length ? -1L : n;
    }

    public static byte[] readAllBytes(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        transferTo(in, out);
        return out.toByteArray();
    }

    public static long transferTo(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[8192];
        long total = 0;
        int n;
        while ((n = in.read(buf)) >= 0) {
            out.write(buf, 0, n);
            total += n;
        }
        return total;
    }

    /**
     * {@code java.lang.StackWalker} 只用到 {@code getInstance().walk(...)} 和帧的类名这一点。
     * 原版默认不给反射帧，这里也把反射那几层滤掉，免得 {@code limit(n)} 看到的范围变短。
     */
    public static final class StackWalker {

        private static final StackWalker INSTANCE = new StackWalker();

        private StackWalker() {
        }

        public static StackWalker getInstance() {
            return INSTANCE;
        }

        public <T> T walk(Function<? super Stream<StackFrame>, ? extends T> function) {
            StackTraceElement[] trace = new Throwable().getStackTrace();
            List<StackFrame> frames = new ArrayList<>(trace.length);
            // 第 0 帧是 walk 自己；原版从调用 walk 的那一帧开始
            for (int i = 1; i < trace.length; i++) {
                String cls = trace[i].getClassName();
                if (cls.startsWith("java.lang.reflect.") || cls.startsWith("sun.reflect.")
                        || cls.startsWith("jdk.internal.reflect.")) {
                    continue;
                }
                frames.add(new StackFrame(trace[i]));
            }
            return function.apply(frames.stream());
        }

        public static final class StackFrame {
            private final StackTraceElement element;

            private StackFrame(StackTraceElement element) {
                this.element = element;
            }

            public String getClassName() {
                return element.getClassName();
            }

            public String getMethodName() {
                return element.getMethodName();
            }

            public int getLineNumber() {
                return element.getLineNumber();
            }

            @Override
            public String toString() {
                return element.toString();
            }
        }
    }
}
