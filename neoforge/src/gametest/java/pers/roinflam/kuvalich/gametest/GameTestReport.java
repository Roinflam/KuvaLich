package pers.roinflam.kuvalich.gametest;

import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestTimeoutException;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.JUnitLikeTestReporter;
import net.minecraft.gametest.framework.LogTestReporter;
import net.minecraft.gametest.framework.TestReporter;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// 原版的无头测试服只往日志里写结果；给了 kuvalich.gametest.report 就照 Fabric API 那样另写一份 JUnit 格式的报告，
// 旁边再放一份 gametest-errors.tsv，记每条失败的异常类型和栈顶几帧（JUnit 报告里只有消息，分不出是断言还是崩了）
@EventBusSubscriber(modid = "kuvalich", bus = EventBusSubscriber.Bus.MOD)
public final class GameTestReport implements TestReporter {
    private final List<TestReporter> delegates;
    private final Path errors;
    private final List<String> rows = new ArrayList<>();

    private GameTestReport(List<TestReporter> delegates, Path errors) {
        this.delegates = delegates;
        this.errors = errors;
    }

    @SubscribeEvent
    public static void onRegister(RegisterGameTestsEvent event) {
        String path = System.getProperty("kuvalich.gametest.report");
        if (path == null || path.isBlank()) {
            return;
        }
        File report = new File(path);
        try {
            // 换掉报告器后原版就不在日志里写「failed!」了，LogTestReporter 留着一起报
            GlobalTestReporter.replaceWith(new GameTestReport(
                    List.of(new LogTestReporter(), new JUnitLikeTestReporter(report)),
                    report.toPath().resolveSibling("gametest-errors.tsv")));
        } catch (Exception e) {
            throw new IllegalStateException("建不了测试报告：" + path, e);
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
