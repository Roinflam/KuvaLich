package pers.roinflam.kuvalich.mc112.config;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 登记的配置文件和它们的读、重读。1.12.2 没有 1.20.1 那样的文件监视，改成两侧 tick 里定时看修改时间（{@link #poll}）。
 */
public final class ConfigTracker {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");
    private static final List<ModConfig> CONFIGS = new CopyOnWriteArrayList<>();
    private static volatile Consumer<ModConfigEvent> listener = e -> {
    };

    private ConfigTracker() {
    }

    public static void setListener(Consumer<ModConfigEvent> value) {
        listener = Objects.requireNonNull(value);
    }

    public static ModConfig register(ModConfig config) {
        for (ModConfig c : CONFIGS) {
            if (c.getFileName().equals(config.getFileName())) {
                throw new IllegalStateException("配置文件名重复: " + config.getFileName());
            }
        }
        CONFIGS.add(config);
        return config;
    }

    public static List<ModConfig> configs() {
        return Collections.unmodifiableList(CONFIGS);
    }

    /**
     * 读进所有还没读的配置，全部读完再按登记先后发 Loading。监听抛的异常等都发完再抛第一个。
     */
    public static void loadAll(File configDir) {
        List<ModConfig> fresh = new ArrayList<>();
        for (ModConfig c : CONFIGS) {
            if (!c.isLoaded()) {
                c.load(configDir);
                fresh.add(c);
            }
        }
        RuntimeException failure = null;
        for (ModConfig c : fresh) {
            failure = fire(new ModConfigEvent.Loading(c), failure);
        }
        if (failure != null) {
            throw failure;
        }
    }

    /** 这一类里文件改过的重读一遍、发 Reloading；出错只记日志，旧值照用 */
    public static void poll(ModConfig.Type type) {
        for (ModConfig c : CONFIGS) {
            if (c.getType() != type || !c.isLoaded()) {
                continue;
            }
            try {
                if (c.reloadIfChanged()) {
                    LOGGER.info("配置文件 {} 有改动，已重新读取", c.getFileName());
                    rethrowLogged(fire(new ModConfigEvent.Reloading(c), null), c);
                }
            } catch (RuntimeException e) {
                LOGGER.error("重新读取配置文件 {} 失败", c.getFileName(), e);
            }
        }
    }

    /** 不看修改时间，全部重读 */
    public static void reloadAll() {
        for (ModConfig c : CONFIGS) {
            if (!c.isLoaded()) {
                continue;
            }
            try {
                c.reload();
                rethrowLogged(fire(new ModConfigEvent.Reloading(c), null), c);
            } catch (RuntimeException e) {
                LOGGER.error("重新读取配置文件 {} 失败", c.getFileName(), e);
            }
        }
    }

    /** 配置界面点完成之后：改过的那几份校验、写回、发 Reloading */
    public static void applyEdits() {
        for (ModConfig c : CONFIGS) {
            try {
                if (c.applyEdits()) {
                    rethrowLogged(fire(new ModConfigEvent.Reloading(c), null), c);
                }
            } catch (RuntimeException e) {
                LOGGER.error("保存配置文件 {} 失败", c.getFileName(), e);
            }
        }
    }

    private static RuntimeException fire(ModConfigEvent event, RuntimeException failure) {
        try {
            listener.accept(event);
        } catch (RuntimeException e) {
            if (failure == null) {
                return e;
            }
            failure.addSuppressed(e);
        }
        return failure;
    }

    private static void rethrowLogged(RuntimeException failure, ModConfig c) {
        if (failure != null) {
            LOGGER.error("配置文件 {} 重读后的处理出错", c.getFileName(), failure);
        }
    }
}
