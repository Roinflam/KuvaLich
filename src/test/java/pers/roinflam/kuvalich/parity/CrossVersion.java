package pers.roinflam.kuvalich.parity;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * 纯函数对拍的夹具：一个 JVM 里同时加载 1.20.1 编出来的类和本工程的同名类，同一份输入比输出。
 *
 * <p>1.20.1 一侧用 {@code -Dkuvalich.parity.base=<类目录>}（脚本 build-base-pure.sh 编出来的，Java 17 字节码）
 * 和 {@code -Dkuvalich.parity.baselibs=<库，路径分隔符隔开>} 指定，所以整个 JUnit 要在 JDK 17 上跑；
 * 没有指定或 JVM 低于 17 时 {@link #unavailable()} 给出原因，测试用 {@code assumeTrue} 跳过。
 * 本工程一侧就是当前类路径。</p>
 */
public final class CrossVersion {

    public static final String PROP_BASE = "kuvalich.parity.base";
    public static final String PROP_LIBS = "kuvalich.parity.baselibs";
    /** 为 true 时，类名里带 .client. 而 1.12.2 一侧没有的类跳过 */
    public static final String PROP_SERVER_ONLY = "kuvalich.parity.serverOnly";
    /** 指定一个目录，扫描结果按类各写一份到 base/ 和 now/ 下，方便自己 diff */
    public static final String PROP_DUMP = "kuvalich.parity.dump";

    private static Side base;
    private static Side now;

    private CrossVersion() {
    }

    /** 不能对拍的原因；可以对拍时是 null */
    public static String unavailable() {
        String dir = System.getProperty(PROP_BASE);
        if (dir == null || !new File(dir).isDirectory()) {
            return "没有 1.20.1 的类目录（-D" + PROP_BASE + "），先跑 build-base-pure.sh";
        }
        double v = Double.parseDouble(System.getProperty("java.class.version", "0"));
        if (v < 61.0D) {
            return "1.20.1 的类是 Java 17 字节码，当前 JVM（class version " + v + "）加载不了，对拍要在 JDK 17 上跑";
        }
        return null;
    }

    public static synchronized Side base() {
        if (base == null) {
            String why = unavailable();
            if (why != null) {
                throw new IllegalStateException(why);
            }
            List<URL> urls = new ArrayList<>();
            try {
                urls.add(new File(System.getProperty(PROP_BASE)).toURI().toURL());
                String libs = System.getProperty(PROP_LIBS, "");
                for (String lib : libs.split(File.pathSeparator)) {
                    if (!lib.isEmpty()) {
                        urls.add(new File(lib).toURI().toURL());
                    }
                }
            } catch (MalformedURLException e) {
                throw new IllegalStateException(e);
            }
            // 父加载器取系统加载器的父亲：看得见 JDK，看不见测试类路径，两个版本的类才不会串
            base = new Side("1.20.1", new URLClassLoader(urls.toArray(new URL[0]), ClassLoader.getSystemClassLoader().getParent()));
        }
        return base;
    }

    public static synchronized Side now() {
        if (now == null) {
            now = new Side("1.12.2", CrossVersion.class.getClassLoader());
        }
        return now;
    }

    /** 1.20.1 类目录里所有的顶层类和具名的嵌套类（匿名类、局部类、lambda 不要），按名字排序 */
    public static List<String> baseClasses() {
        Path root = Paths.get(System.getProperty(PROP_BASE));
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(p -> p.toString().endsWith(".class"))
                    .map(p -> root.relativize(p).toString().replace(File.separatorChar, '.'))
                    .map(n -> n.substring(0, n.length() - ".class".length()))
                    .filter(n -> !n.endsWith("package-info") && !n.endsWith("module-info"))
                    .filter(n -> !n.matches(".*\\$\\d.*"))
                    .sorted().collect(Collectors.toList());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 同一段代码在两个版本上各跑一遍，结果转成文本逐字比；抛出的异常也当结果比 */
    public static void assertParity(String title, Function<Side, Object> scenario) {
        String a = run(base(), scenario);
        String b = run(now(), scenario);
        if (!a.equals(b)) {
            int i = 0;
            while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i)) {
                i++;
            }
            int from = Math.max(0, i - 80);
            fail(title + "：两个版本的结果不一致，第 " + i + " 个字符起\n  1.20.1: ..."
                    + a.substring(from, Math.min(a.length(), i + 120)) + "\n  1.12.2: ..."
                    + b.substring(from, Math.min(b.length(), i + 120)));
        }
    }

    private static String run(Side side, Function<Side, Object> scenario) {
        try {
            return Dump.of(scenario.apply(side));
        } catch (RuntimeException e) {
            return Dump.ofThrown(e);
        }
    }

    /** 对一个类做 {@link Sweep}，两个版本的结果比一遍；不一致时列出前几处 */
    public static void assertSweepParity(String className, Set<String> skipMethods) {
        Side b = base();
        Side n = now();
        if (!n.has(className)) {
            // 只编服务端的源码集里没有客户端的包，这些类对不了，不算失败
            assumeFalse(Boolean.getBoolean(PROP_SERVER_ONLY) && className.contains(".client."),
                    "只编服务端，没有 " + className);
            fail("1.12.2 里没有 " + className + "（1.20.1 有）");
        }
        Map<String, List<String>> want = Sweep.run(b, className, skipMethods);
        Map<String, List<String>> got = Sweep.run(n, className, skipMethods);
        dump(className, want, got);
        List<String> diffs = new ArrayList<>();
        Set<String> keys = new TreeSet<>(want.keySet());
        keys.addAll(got.keySet());
        for (String k : keys) {
            List<String> x = want.get(k);
            List<String> y = got.get(k);
            if (x == null || y == null) {
                diffs.add(k + "：只在 " + (x == null ? "1.12.2" : "1.20.1") + " 里有");
                continue;
            }
            int len = Math.min(x.size(), y.size());
            for (int i = 0; i < len; i++) {
                if (!x.get(i).equals(y.get(i))) {
                    diffs.add(k + " 第 " + (i + 1) + " 行\n    1.20.1: " + x.get(i) + "\n    1.12.2: " + y.get(i));
                    break;
                }
            }
            if (x.size() != y.size()) {
                diffs.add(k + "：行数 " + x.size() + " 对 " + y.size());
            }
        }
        if (!diffs.isEmpty()) {
            List<String> shown = diffs.size() > 12 ? diffs.subList(0, 12) : diffs;
            fail(className + " 有 " + diffs.size() + " 处不一致：\n  " + String.join("\n  ", shown));
        }
    }

    private static void dump(String className, Map<String, List<String>> want, Map<String, List<String>> got) {
        String dir = System.getProperty(PROP_DUMP);
        if (dir == null) {
            return;
        }
        try {
            for (int i = 0; i < 2; i++) {
                Path f = Paths.get(dir, i == 0 ? "base" : "now", className + ".txt");
                Files.createDirectories(f.getParent());
                StringBuilder sb = new StringBuilder();
                for (Map.Entry<String, List<String>> e : new java.util.TreeMap<>(i == 0 ? want : got).entrySet()) {
                    sb.append("## ").append(e.getKey()).append('\n');
                    for (String line : e.getValue()) {
                        sb.append(line).append('\n');
                    }
                }
                Files.write(f, sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 一个类的完整扫描文本（键排好序），要存基准文件时用 */
    public static String sweepText(Side side, String className, Set<String> skipMethods) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<String>> e : new java.util.TreeMap<>(Sweep.run(side, className, skipMethods)).entrySet()) {
            sb.append("## ").append(e.getKey()).append('\n');
            for (String line : e.getValue()) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    public static Set<String> noSkip() {
        return Collections.emptySet();
    }
}
