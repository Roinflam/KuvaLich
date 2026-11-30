package pers.roinflam.kuvalich.bus;

import java.util.List;
import java.util.function.Consumer;

/**
 * 本模组的事件总线（全局唯一的那一个）。原来写 {@code MinecraftForge.EVENT_BUS.xxx} 的地方改成 {@code KuvaBus.xxx}。
 * <ul>
 *     <li>订阅类：类上标 {@link EventBusSubscriber}，方法标 {@link SubscribeEvent}（public static，一个事件参数）；
 *     平台入口按构建时的订阅清单逐个 {@link #register(Class)}。</li>
 *     <li>发事件：{@link #post}，一次跑完五档。Forge 的转发层在平台事件的每一档里调 {@link #postPhase}，只跑那一档。</li>
 *     <li>平台启动时 {@link #provide} / {@link #provideStages} 声明自己转发的事件和阶段，再 {@link #verifyProvided()}。</li>
 *     <li>测试台、运行期临时挂监听用 {@link #on}；{@link #dump()} 按执行顺序列出全部监听。</li>
 * </ul>
 * 语义细节见 {@link KuvaEventBus}。
 */
public final class KuvaBus {

    private static final KuvaEventBus BUS = new KuvaEventBus();

    private KuvaBus() {
    }

    /** 背后的总线实例，给转发层和测试用。 */
    public static KuvaEventBus get() {
        return BUS;
    }

    public static void register(Class<?> type) {
        BUS.register(type);
    }

    public static void register(Object instance) {
        BUS.register(instance);
    }

    public static void unregister(Object target) {
        BUS.unregister(target);
    }

    public static <T extends Event> KuvaEventBus.Handle on(Class<T> eventType, EventPriority priority,
                                                           boolean receiveCanceled, Consumer<? super T> handler) {
        return BUS.on(eventType, priority, receiveCanceled, handler);
    }

    public static <T extends Event> T post(T event) {
        return BUS.post(event);
    }

    public static void postPhase(Event event, EventPriority priority) {
        BUS.postPhase(event, priority);
    }

    public static boolean hasListeners(Class<? extends Event> eventClass) {
        return BUS.hasListeners(eventClass);
    }

    public static void provide(Class<?>... eventTypes) {
        BUS.provide(eventTypes);
    }

    public static void provideStages(Class<?> eventType, EventStage... stages) {
        BUS.provideStages(eventType, stages);
    }

    public static void verifyProvided() {
        BUS.verifyProvided();
    }

    /** 按监听计时：服务端的性能分析报告靠它把本模组的分项拆开。传 null 摘掉。 */
    public static void setListenerProbe(KuvaEventBus.ListenerProbe probe) {
        BUS.setListenerProbe(probe);
    }

    public static List<String> dump(Class<?> eventClass) {
        return BUS.dump(eventClass);
    }

    public static List<String> dump() {
        return BUS.dump();
    }
}
