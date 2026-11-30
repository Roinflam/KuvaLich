package pers.roinflam.kuvalich.mc112.util;

import net.minecraftforge.fml.common.event.FMLEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

// 1.12.2 的 FML 生命周期事件（开服、停服等）只发给主类的 @Mod.EventHandler，普通订阅收不到。
// 主类收到后调 post，想听的地方在这里登记。
public final class ServerLifecycle {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");
    private static final Map<Class<?>, List<Consumer<? super FMLEvent>>> LISTENERS = new ConcurrentHashMap<>();

    private ServerLifecycle() {
    }

    @SuppressWarnings("unchecked")
    public static <E extends FMLEvent> void listen(@Nonnull Class<E> type, @Nonnull Consumer<? super E> listener) {
        LISTENERS.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>())
                .add((Consumer<? super FMLEvent>) (Consumer<?>) listener);
    }

    public static void post(@Nonnull FMLEvent event) {
        List<Consumer<? super FMLEvent>> list = LISTENERS.get(event.getClass());
        if (list == null) {
            return;
        }
        for (Consumer<? super FMLEvent> listener : list) {
            try {
                listener.accept(event);
            } catch (Throwable t) {
                // 停服清理里一个出错不能拦住后面的
                LOGGER.error("处理 " + event.getEventType() + " 出错", t);
            }
        }
    }
}
