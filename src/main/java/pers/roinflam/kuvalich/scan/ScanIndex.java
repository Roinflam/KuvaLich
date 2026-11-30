package pers.roinflam.kuvalich.scan;

import pers.roinflam.kuvalich.platform.Services;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 构建时生成的事件订阅类清单。
 * <p>
 * Forge 能在运行期拿到加载器扫好的注解表，Fabric 没有。两边都改成构建时用 ASM 扫一遍编译输出，把结果写成资源打进 jar，
 * 运行期只读文件、按类名加载，两个平台发现的类和先后就完全一样。
 * </p>
 * <p>
 * 格式：{@code META-INF/kuvalich/subscribers.idx}，UTF-8，换行一律 {@code \n}。第一行固定是 {@link #HEADER}
 * （格式变了就改版本号，旧代码读新格式直接报错）；之后每行 {@code BOTH} 或 {@code CLIENT}、一个制表符、订阅类的二进制名；
 * 按类名的 {@link String#compareTo} 排序、不重复。登记顺序就是清单顺序，所以排序是格式的一部分，读的时候也核。
 * </p>
 * <p>
 * 不会用到过期清单：清单由 Gradle 任务从编译输出生成，生成前先清空；IDE 自己编译时输出里根本没有清单，读的时候直接报错；
 * 开发环境第一次读清单时用同一套扫描代码重扫一遍、逐行比，不一致直接抛异常。正式包不扫。
 * 缺失、为空、首行不对、行格式不对、没排序都抛异常：少登记一个订阅类就有一批监听静默不跑，宁可开不起来。
 * </p>
 */
public final class ScanIndex {

    public static final String HEADER = "# kuvalich scan index v1";
    /** 清单所在目录（资源路径，不带开头的斜杠） */
    public static final String DIR = "META-INF/kuvalich/";
    public static final String SUBSCRIBERS = "subscribers.idx";

    private static final Pattern BINARY_NAME = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*");

    /** 清单的一行 */
    public @Desugar record Subscriber(SubscriberSide side, String className) {
        public Subscriber {
            Objects.requireNonNull(side, "side");
            Objects.requireNonNull(className, "className");
        }
    }

    private static List<Subscriber> subscribers;
    private static boolean devChecked;

    private ScanIndex() {
    }

    /** 全部订阅类（两端的都在），按清单顺序。第一次调用时读清单，开发环境顺带重扫比对。 */
    public static synchronized List<Subscriber> subscribers() {
        if (subscribers == null) {
            List<String> lines = readResource(SUBSCRIBERS);
            List<Subscriber> parsed = parseSubscribers(SUBSCRIBERS, lines);
            // 自检通过才缓存：调用方吞掉异常再来取，也拿不到没核过的清单
            checkFreshInDevelopment(lines);
            subscribers = parsed;
        }
        return subscribers;
    }

    // ==================== 读 ====================

    static List<String> readResource(String name) {
        InputStream found = ScanIndex.class.getResourceAsStream("/" + DIR + name);
        if (found == null) {
            // 开发环境里资源目录和类目录是分开的，按类相对找不到时再问类加载器
            found = ScanIndex.class.getClassLoader().getResourceAsStream(DIR + name);
        }
        try (InputStream in = found) {
            if (in == null) {
                throw new IllegalStateException("找不到类清单 " + DIR + name + "：构建没有生成，或者打包漏了");
            }
            return readLines(in);
        } catch (IOException e) {
            throw new IllegalStateException("读类清单 " + DIR + name + " 出错", e);
        }
    }

    static List<String> readLines(InputStream in) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        return lines;
    }

    /** 解析订阅清单；{@code source} 只用在报错信息里。 */
    static List<Subscriber> parseSubscribers(String source, List<String> lines) {
        List<String> body = body(source, lines);
        List<Subscriber> result = new ArrayList<>(body.size());
        List<String> names = new ArrayList<>(body.size());
        for (int i = 0; i < body.size(); i++) {
            int lineNo = i + 2;
            String line = body.get(i);
            int tab = line.indexOf('\t');
            if (tab < 0 || line.indexOf('\t', tab + 1) >= 0) {
                throw bad(source, lineNo, "应为「端<TAB>类名」", line);
            }
            SubscriberSide side;
            try {
                side = SubscriberSide.valueOf(line.substring(0, tab));
            } catch (IllegalArgumentException e) {
                throw bad(source, lineNo, "端只能是 BOTH 或 CLIENT", line);
            }
            String name = checkName(source, lineNo, line.substring(tab + 1));
            result.add(new Subscriber(side, name));
            names.add(name);
        }
        checkSorted(source, names);
        return Collections.unmodifiableList(result);
    }

    /** 核首行、去掉首行，返回内容行；空清单也算错。 */
    private static List<String> body(String source, List<String> lines) {
        if (lines.isEmpty()) {
            throw new IllegalStateException("类清单 " + source + " 是空文件");
        }
        if (!HEADER.equals(stripCr(lines.get(0)))) {
            throw bad(source, 1, "首行应为「" + HEADER + "」", lines.get(0));
        }
        if (lines.size() == 1) {
            throw new IllegalStateException("类清单 " + source + " 只有首行、一个类都没有");
        }
        List<String> body = new ArrayList<>(lines.size() - 1);
        for (int i = 1; i < lines.size(); i++) {
            String line = stripCr(lines.get(i));
            if (line.isEmpty()) {
                throw bad(source, i + 1, "不许有空行", line);
            }
            body.add(line);
        }
        return body;
    }

    private static String checkName(String source, int lineNo, String name) {
        if (!BINARY_NAME.matcher(name).matches()) {
            throw bad(source, lineNo, "不是合法的类名", name);
        }
        return name;
    }

    private static void checkSorted(String source, List<String> names) {
        for (int i = 1; i < names.size(); i++) {
            int c = names.get(i - 1).compareTo(names.get(i));
            if (c >= 0) {
                throw bad(source, i + 2, c == 0 ? "类名重复" : "没有按类名排序", names.get(i));
            }
        }
    }

    private static String stripCr(String line) {
        // 被人在 Windows 上手改过、换行变成 CRLF 时照样认
        return line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
    }

    private static IllegalStateException bad(String source, int lineNo, String why, String line) {
        return new IllegalStateException("类清单 " + source + " 第 " + lineNo + " 行" + why + "：「" + line + "」");
    }

    // ==================== 写（构建时用） ====================

    /** 清单的文件内容（按类名排序）。 */
    static String renderSubscribers(List<Subscriber> entries) {
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        entries.stream()
                .sorted((a, b) -> a.className().compareTo(b.className()))
                .forEach(s -> sb.append(s.side().name()).append('\t').append(s.className()).append('\n'));
        return sb.toString();
    }

    // ==================== 开发环境重扫比对 ====================

    private static void checkFreshInDevelopment(List<String> lines) {
        if (devChecked || !Services.platform().isDevEnv()) {
            return;
        }
        verifyFreshLines(developmentRoots(lines), lines);
        devChecked = true;
    }

    /**
     * 本类所在的根，加上清单里每个类所在的根：业务代码挪进 common 之前订阅类在平台模块里，和本类不在同一个根。
     * 找不到类文件的跳过，重扫时自然报出来。
     */
    private static List<Path> developmentRoots(List<String> lines) {
        Set<Path> roots = new LinkedHashSet<>();
        roots.add(locateRoot(ScanIndex.class));
        ClassLoader loader = ScanIndex.class.getClassLoader();
        for (String line : lines) {
            String s = stripCr(line);
            if (s.isEmpty() || s.startsWith("#")) {
                continue;
            }
            String entry = s.substring(s.indexOf('\t') + 1).replace('.', '/') + ".class";
            URL url = loader.getResource(entry);
            if (url != null) {
                roots.add(rootOf(entry, url));
            }
        }
        return new ArrayList<>(roots);
    }

    /** 把 {@code root} 下的类重扫一遍，和给定的清单内容比，不一致就抛异常并列出差在哪。 */
    static void verifyFresh(Path root, List<Subscriber> subscribers) {
        verifyFreshLines(Compat.listOf(root), Compat.lines(renderSubscribers(subscribers)).collect(Compat.toList()));
    }

    static void verifyFreshLines(List<Path> roots, List<String> lines) {
        ScanIndexScanner.Result actual;
        String where = roots.stream().map(p -> p.toUri().toString()).collect(Collectors.joining("、"));
        try {
            actual = ScanIndexScanner.scan(roots);
        } catch (IOException e) {
            throw new IllegalStateException("开发环境重扫模组目录 " + where + " 出错", e);
        }
        List<String> listed = lines.stream().map(ScanIndex::stripCr).collect(Compat.toList());
        List<String> expected = Compat.lines(renderSubscribers(actual.subscribers())).collect(Compat.toList());
        if (listed.equals(expected)) {
            return;
        }
        List<String> problems = new ArrayList<>();
        for (String s : expected) {
            if (!listed.contains(s)) {
                problems.add(SUBSCRIBERS + " 少了：" + s);
            }
        }
        for (String s : listed) {
            if (!expected.contains(s)) {
                problems.add(SUBSCRIBERS + " 多了：" + s);
            }
        }
        if (problems.isEmpty()) {
            problems.add(SUBSCRIBERS + " 内容相同但顺序或重复行不对");
        }
        throw new IllegalStateException("类清单过期（和 " + where + " 下的类对不上），重新经 Gradle 构建：\n  "
                + String.join("\n  ", problems));
    }

    /** 由一个模组类所在的位置倒推模组根目录（开发环境里是编译输出目录）。 */
    static Path locateRoot(Class<?> anchor) {
        String entry = anchor.getName().replace('.', '/') + ".class";
        URL url = anchor.getResource("/" + entry);
        if (url == null) {
            throw new IllegalStateException("开发环境自检找不到 " + entry + " 所在位置");
        }
        return rootOf(entry, url);
    }

    private static Path rootOf(String entry, URL url) {
        Path classFile;
        try {
            URI uri = url.toURI();
            try {
                classFile = Compat.pathOf(uri);
            } catch (FileSystemNotFoundException e) {
                // jar: 要先开文件系统。开出来的不关：返回的路径要用它，而且只在开发环境开一次
                classFile = FileSystems.newFileSystem(uri, Compat.mapOf()).provider().getPath(uri);
            }
        } catch (URISyntaxException | IOException | RuntimeException e) {
            throw new IllegalStateException("开发环境自检认不出 " + url + " 这种位置", e);
        }
        Path root = classFile;
        for (int i = entry.split("/").length; i > 0; i--) {
            root = root.getParent();
            if (root == null) {
                throw new IllegalStateException("开发环境自检从 " + classFile + " 倒推不出模组根目录");
            }
        }
        return root;
    }
}
