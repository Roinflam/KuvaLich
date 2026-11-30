package pers.roinflam.kuvalich.platform;

import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 客户端收到的包交给谁处理。包类在 common、只有数据和编解码；处理函数用到客户端类，由客户端入口在初始化时登记，
 * 专用服上这张表一直是空的。平台的网络实现收到包、切到客户端主线程后调 {@link #dispatch}。
 */
public final class ClientPacketRoutes {

    private static final Logger LOGGER = LogManager.getLogger("KuvaLich/ClientPacketRoutes");
    private static final Map<Class<?>, Consumer<Object>> ROUTES = new ConcurrentHashMap<>();
    private static final Set<Class<?>> WARNED = ConcurrentHashMap.newKeySet();

    private ClientPacketRoutes() {
    }

    @SuppressWarnings("unchecked")
    public static <T> void register(Class<T> type, Consumer<? super T> handler) {
        Consumer<Object> raw = (Consumer<Object>) handler;
        if (ROUTES.putIfAbsent(type, raw) != null) {
            throw new IllegalStateException("客户端包处理函数登记了两次：" + type.getName());
        }
    }

    public static void dispatch(Object packet) {
        Consumer<Object> handler = ROUTES.get(packet.getClass());
        if (handler == null) {
            // 漏登记只报一次，别每个包刷一行
            if (WARNED.add(packet.getClass())) {
                LOGGER.error("收到的包没有登记客户端处理函数，丢掉：{}", packet.getClass().getName());
            }
            return;
        }
        handler.accept(packet);
    }
}
