package pers.roinflam.kuvalich.forge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 注入点计数，验正式环境用：每处注入被调到几次、可以落空的那几处挂没挂上。
 * 只在启动参数带 {@code -Dkuvalich.dev.mixinProbe=true} 时数，默认关；关着时各处只多读一个常量。
 * 每 15 秒把计数写进日志和游戏目录下的 {@code kuvalich-mixinprobe.txt}。
 */
public final class MixinProbe {

    public static final boolean ENABLED = Boolean.getBoolean("kuvalich.dev.mixinProbe");

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");
    private static final Map<String, AtomicLong> HITS = new ConcurrentSkipListMap<>();
    private static final Map<String, String> STATUS = new ConcurrentHashMap<>();
    private static volatile String lastDump = "";

    static {
        if (ENABLED) {
            Thread t = new Thread(MixinProbe::loop, "kuvalich-mixinprobe");
            t.setDaemon(true);
            t.start();
            Runtime.getRuntime().addShutdownHook(new Thread(MixinProbe::dump, "kuvalich-mixinprobe-exit"));
        }
    }

    private MixinProbe() {
    }

    public static void hit(String point) {
        AtomicLong n = HITS.get(point);
        if (n == null) {
            n = HITS.computeIfAbsent(point, k -> new AtomicLong());
        }
        if (n.incrementAndGet() == 1L) {
            LOGGER.info("注入计数：{} 第一次被调到", point);
        }
    }

    static void status(String point, String status) {
        STATUS.put(point, status);
    }

    private static void loop() {
        while (true) {
            try {
                Thread.sleep(15_000L);
            } catch (InterruptedException e) {
                return;
            }
            dump();
        }
    }

    private static synchronized void dump() {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, AtomicLong> e : HITS.entrySet()) {
            lines.add(e.getKey() + "\t" + e.getValue().get());
        }
        for (Map.Entry<String, String> e : new ConcurrentSkipListMap<>(STATUS).entrySet()) {
            lines.add("status\t" + e.getKey() + "\t" + e.getValue());
        }
        String text = String.join("\n", lines);
        if (text.equals(lastDump)) {
            return;
        }
        lastDump = text;
        LOGGER.info("注入计数：{}", text.replace('\n', ';').replace('\t', ' '));
        try {
            Files.write(new File("kuvalich-mixinprobe.txt").toPath(), (text + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }
}
