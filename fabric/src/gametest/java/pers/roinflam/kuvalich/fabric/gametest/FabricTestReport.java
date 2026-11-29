package pers.roinflam.kuvalich.fabric.gametest;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestTimeoutException;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.LogTestReporter;
import net.minecraft.gametest.framework.TestReporter;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// Fabric API 的无头测试服把原版的报告器整个换成写 JUnit 报告的那个，日志里就不再有「failed!」，
// 而且报告里只有消息、分不出是断言还是崩了。开服后把它包一层：日志照写，旁边再放一份 gametest-errors.tsv，
// 记每条失败的异常类型和栈顶几帧
final class FabricTestReport implements TestReporter {
    private final List<TestReporter> delegates;
    private final Path errors;
    private final List<String> rows = new ArrayList<>();

    private FabricTestReport(List<TestReporter> delegates, Path errors) {
        this.delegates = delegates;
        this.errors = errors;
    }

    static void install() {
        String path = System.getProperty("fabric-api.gametest.report-file");
        if (path == null || path.isBlank()) {
            return;
        }
        // Fabric API 在建服之前换的报告器，测试从第一个 tick 才开始跑，开服时包上来得及
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            TestReporter current = current();
            if (current instanceof FabricTestReport) {
                return;
            }
            GlobalTestReporter.replaceWith(new FabricTestReport(List.of(new LogTestReporter(), current),
                    Path.of(path).resolveSibling("gametest-errors.tsv")));
        });
    }

    private static TestReporter current() {
        try {
            Field f = GlobalTestReporter.class.getDeclaredField("DELEGATE");
            f.setAccessible(true);
            return (TestReporter) f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("读不到 GlobalTestReporter.DELEGATE", e);
        }
    }

    @Override
    public void onTestFailed(GameTestInfo info) {
        delegates.forEach(d -> d.onTestFailed(info));
        rows.add(row(info));
    }

    @Override
    public void onTestSuccess(GameTestInfo info) {
        delegates.forEach(d -> d.onTestSuccess(info));
    }

    @Override
    public void finish() {
        delegates.forEach(TestReporter::finish);
        StringBuilder sb = new StringBuilder("test\trequired\tkind\terror\tmessage\tframes\n");
        rows.forEach(r -> sb.append(r).append('\n'));
        try {
            Files.writeString(errors, sb, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写不了 " + errors, e);
        }
    }

    private static String row(GameTestInfo info) {
        Throwable error = info.getError();
        Throwable root = error;
        while (root != null && root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        List<String> frames = new ArrayList<>();
        boolean inLambda = false;
        if (root != null) {
            for (StackTraceElement f : root.getStackTrace()) {
                if (f.getClassName().startsWith("pers.roinflam.")) {
                    if (f.getClassName().startsWith("pers.roinflam.kuvalich.gametest.")
                            && f.getMethodName().startsWith("lambda$")) {
                        inLambda = true;
                    }
                    if (frames.size() < 4) {
                        frames.add(f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1)
                                + "." + f.getMethodName() + ":" + f.getLineNumber());
                    }
                }
            }
        }
        String kind;
        if (root instanceof GameTestTimeoutException) {
            kind = "timeout";
        } else if (root instanceof GameTestAssertException) {
            kind = "assert";
        } else {
            // 测试方法自己那一帧（不是 runAfterDelay 之类排进去的 lambda）抛的，算开测就崩
            kind = inLambda ? "exception" : "exception-start";
        }
        String message = root == null ? "" : String.valueOf(root.getMessage());
        return String.join("\t", info.getTestName(), String.valueOf(info.isRequired()), kind,
                root == null ? "" : root.getClass().getName(), clean(message), String.join(" < ", frames));
    }

    private static String clean(String s) {
        String one = s.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ');
        return one.length() > 400 ? one.substring(0, 400) + "…" : one;
    }
}
