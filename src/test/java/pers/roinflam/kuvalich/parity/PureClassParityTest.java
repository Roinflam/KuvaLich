package pers.roinflam.kuvalich.parity;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 1.20.1 编得出来的每个纯 Java 类（不依赖 Minecraft 的）各扫一遍，和本工程的同名类逐项比。
 * 跳过的类和方法写在 skip.txt 里，每行「类全名、方法名或签名（空表示整个类）、原因」，用制表符隔开。
 */
class PureClassParityTest {

    @TestFactory
    Stream<DynamicTest> sweepEveryPureClass() throws IOException {
        assumeTrue(CrossVersion.unavailable() == null, String.valueOf(CrossVersion.unavailable()));
        Map<String, Set<String>> skips = readSkips();
        return CrossVersion.baseClasses().stream()
                .filter(n -> !(skips.containsKey(n) && skips.get(n).contains("")))
                .map(n -> dynamicTest(n, () -> CrossVersion.assertSweepParity(n, skips.getOrDefault(n, new HashSet<>()))));
    }

    static Map<String, Set<String>> readSkips() throws IOException {
        Map<String, Set<String>> out = new HashMap<>();
        try (InputStream in = PureClassParityTest.class.getResourceAsStream("skip.txt")) {
            if (in == null) {
                return out;
            }
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] f = line.split("\t", -1);
                out.computeIfAbsent(f[0], k -> new HashSet<>()).add(f.length > 1 ? f[1] : "");
            }
        }
        return out;
    }
}
