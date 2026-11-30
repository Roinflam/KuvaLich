package pers.roinflam.kuvalich.bus;

import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import java.lang.invoke.CallSite;
import java.lang.invoke.LambdaMetafactory;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 自带事件总线的实现。正式代码只用 {@link KuvaBus} 上那一个实例，单测各自 new。
 * <p>
 * 语义照 Forge 的总线，换总线之后监听的行为不变：
 * </p>
 * <ul>
 *     <li>五档优先级；同一档内先按 {@link SubscribeEvent#order()}，再按登记先后（全局递增的序号），
 *     运行期才登记的排在同档已登记的之后。</li>
 *     <li>取消：某个监听取消后，后面 {@code receiveCanceled = false} 的跳过，每个监听调用前查。</li>
 *     <li>父类上的监听收得到子类事件。</li>
 *     <li>同一个登记目标（类对象或实例，按身份）第二次 {@code register} 什么都不做，和 Forge 一样，
 *     「注解自动登记 + 手动 register」的类每次事件只跑一次。</li>
 * </ul>
 * <p>
 * 和卡利亚那份比多三处：
 * </p>
 * <ol>
 *     <li>每个监听单独接异常：记日志后接着跑同档后面的监听，这一档跑完再把第一个异常原样抛出去（后面的挂 suppressed），
 *     {@link VirtualMachineError} 原样立刻抛。部分服务端模组把 Forge 总线上每个监听的调用单独包住，
 *     某个监听抛了只跳过它；改成转发后它只包得住整条转发，不这样做，本模组同档排在后面的监听会被一起跳过
 *     （死亡 LOWEST 里的关军械库、处决收尾，登出 NORMAL 里的终结落定）。</li>
 *     <li>按监听计时的口子 {@link #setListenerProbe}，默认空，留给 外部服务端模组 反射打开。</li>
 *     <li>分阶段的事件：{@link #provideStages} 报平台发哪几个阶段，监听在注解上写自己要哪几个，{@link #verifyProvided()} 一起核。</li>
 * </ol>
 * <p>
 * 并发：登记 / 注销在锁里改，监听表写时复制；分发不加锁，读不可变数组。分发途中登记的监听只影响之后的分发。
 * </p>
 */
public final class KuvaEventBus {

    private static final Logger LOGGER = LogManager.getLogger("KuvaLich/EventBus");
    private static final EventPriority[] PRIORITIES = EventPriority.values();
    private static final Listener[][] EMPTY = new Listener[PRIORITIES.length][0];
    private static final String CLIENT_EVENT_PACKAGE = "pers.roinflam.kuvalich.bus.event.client.";
    /** 同一监听同一种异常前几次带堆栈全量记，之后每隔多少次记一行 */
    static final int FULL_LOGS = 3;
    static final int LOG_EVERY = 500;

    private final Object lock = new Object();
    private volatile Listener[] all = new Listener[0];
    /** 已登记的目标（类对象、实例、{@link #on} 的句柄），按身份去重。只在锁里读写。 */
    private final Map<Object, Boolean> targets = new IdentityHashMap<>();
    /** 按事件的实际类缓存的分档监听表；监听有变化就整张换掉。 */
    private volatile Map<Class<?>, Listener[][]> tables = new ConcurrentHashMap<>();
    /** 监听表每换一次加一，在换掉 {@link #tables} 之后写：读到新代号的线程一定也读得到新表。 */
    private volatile int generation;
    private long nextSeq;

    /** 平台声明会发的事件类 -> 会发的阶段（空 = 不分阶段）。只在锁里读写。 */
    private final Map<Class<?>, Set<EventStage>> provided = new LinkedHashMap<>();
    private volatile boolean strict;

    private volatile ListenerProbe probe;
    private final ConcurrentHashMap<String, AtomicLong> failures = new ConcurrentHashMap<>();
    private volatile BiConsumer<String, Throwable> failureLog = (message, t) -> {
        if (t == null) {
            LOGGER.error(message);
        } else {
            LOGGER.error(message, t);
        }
    };

    // ==================== 登记 ====================

    /** 登记一个类里全部带 {@link SubscribeEvent} 的 public static 方法。同一个类第二次登记什么都不做。 */
    public void register(Class<?> type) {
        Objects.requireNonNull(type, "type");
        synchronized (lock) {
            if (targets.containsKey(type)) {
                return;
            }
            commit(type, scan(type, null));
        }
    }

    /**
     * 登记一个实例上全部带 {@link SubscribeEvent} 的 public 实例方法（只看实例的类自己声明的，父类型上有监听直接报错）。
     * 传进来的是 {@link Class} 时按 {@link #register(Class)} 处理。
     */
    public void register(Object instance) {
        Objects.requireNonNull(instance, "instance");
        if (instance instanceof Class<?> c) {
            register(c);
            return;
        }
        synchronized (lock) {
            if (targets.containsKey(instance)) {
                return;
            }
            commit(instance, scan(instance.getClass(), instance));
        }
    }

    /** 按事件类挂一个监听，返回的句柄 {@code run()} 即摘掉。测试台、运行期临时挂的监听用这个。 */
    public <T extends Event> Handle on(Class<T> eventType, EventPriority priority, boolean receiveCanceled,
                                       Consumer<? super T> handler) {
        return on(eventType, priority, receiveCanceled, 0, handler);
    }

    @SuppressWarnings("unchecked")
    public <T extends Event> Handle on(Class<T> eventType, EventPriority priority, boolean receiveCanceled, int order,
                                       Consumer<? super T> handler) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(priority, "priority");
        Objects.requireNonNull(handler, "handler");
        if (!Event.class.isAssignableFrom(eventType)) {
            throw new IllegalArgumentException("不是本模组总线的事件类：" + eventType.getName());
        }
        Handle handle = new Handle(this);
        synchronized (lock) {
            Listener l = new Listener(eventType, priority, receiveCanceled, order, Compat.setOf(), false, nextSeq++,
                    (Consumer<Object>) handler, handle, "on:" + handler.getClass().getName());
            commit(handle, Compat.listOf(l));
        }
        return handle;
    }

    /** 摘掉某个登记目标（类对象、实例、{@link #on} 的句柄）下的全部监听；没登记过的什么都不做。 */
    public void unregister(Object target) {
        Objects.requireNonNull(target, "target");
        synchronized (lock) {
            if (targets.remove(target) == null) {
                return;
            }
            List<Listener> keep = new ArrayList<>(all.length);
            for (Listener l : all) {
                if (l.target != target) {
                    keep.add(l);
                }
            }
            all = keep.toArray(new Listener[0]);
            tables = new ConcurrentHashMap<>();
            generation++;
        }
    }

    private void commit(Object target, List<Listener> found) {
        if (strict) {
            List<String> missing = new ArrayList<>();
            for (Listener l : found) {
                String p = problemOf(l);
                if (p != null) {
                    missing.add(p);
                }
            }
            if (!missing.isEmpty()) {
                throw new IllegalStateException(missingMessage(missing));
            }
        }
        targets.put(target, Boolean.TRUE);
        if (found.isEmpty()) {
            return;
        }
        Listener[] next = Arrays.copyOf(all, all.length + found.size());
        for (int i = 0; i < found.size(); i++) {
            next[all.length + i] = found.get(i);
        }
        all = next;
        tables = new ConcurrentHashMap<>();
        generation++;
    }

    private List<Listener> scan(Class<?> type, Object instance) {
        boolean wantStatic = instance == null;
        EventBusSubscriber sub = type.getAnnotation(EventBusSubscriber.class);
        boolean bothSides = sub == null || sub.side() == EventBusSubscriber.Side.BOTH;

        // 只看这个类自己声明的方法，父类、接口上不许有监听：否则父类的 public static 监听会跟着每个子类再登记一遍
        checkSupertypes(type, type.getSuperclass());
        for (Class<?> i : type.getInterfaces()) {
            checkSupertypes(type, i);
        }
        Method[] methods = type.getDeclaredMethods();
        for (Method m : methods) {
            if (m.isAnnotationPresent(SubscribeEvent.class) && !Modifier.isPublic(m.getModifiers())) {
                throw new IllegalArgumentException("监听方法必须是 public：" + m);
            }
        }
        // getDeclaredMethods() 的顺序 JVM 不保证，排了序登记顺序才确定
        Arrays.sort(methods, Comparator.comparing(Method::getName).thenComparing(KuvaEventBus::descriptor));
        List<Listener> out = new ArrayList<>();
        for (Method m : methods) {
            SubscribeEvent s = m.getAnnotation(SubscribeEvent.class);
            if (s == null) {
                continue;
            }
            boolean isStatic = Modifier.isStatic(m.getModifiers());
            if (wantStatic && !isStatic) {
                throw new IllegalArgumentException("用类对象登记时监听方法必须是 static：" + m
                        + "（要么改成 static，要么用实例登记）");
            }
            if (!wantStatic && isStatic) {
                throw new IllegalArgumentException("用实例登记时监听方法不能是 static：" + m
                        + "（要么改成实例方法，要么用 register(" + type.getSimpleName() + ".class)）");
            }
            if (m.getParameterCount() != 1 || !Event.class.isAssignableFrom(m.getParameterTypes()[0])) {
                throw new IllegalArgumentException("监听方法必须只有一个参数、类型是本模组总线的事件：" + m);
            }
            Class<?> eventType = m.getParameterTypes()[0];
            if (bothSides && eventType.getName().startsWith(CLIENT_EVENT_PACKAGE)) {
                // 客户端事件类的成员是客户端类型，双端订阅类引用它，专用服上取签名就 NoClassDefFoundError
                throw new IllegalArgumentException("双端订阅类不能监听客户端事件，改成 @EventBusSubscriber(side = CLIENT) 的类：" + m);
            }
            Set<EventStage> stages = s.stage().length == 0
                    ? Compat.setOf() : Collections.unmodifiableSet(EnumSet.copyOf(Arrays.asList(s.stage())));
            out.add(new Listener(eventType, s.priority(), s.receiveCanceled(), s.order(), stages, true, nextSeq++,
                    makeInvoker(m, instance), instance == null ? type : instance,
                    m.getDeclaringClass().getName() + "#" + m.getName() + descriptor(m)));
        }
        if (out.isEmpty()) {
            throw new IllegalArgumentException(type.getName() + " 没有带 @SubscribeEvent 的"
                    + (wantStatic ? " static " : "实例") + "方法，却被登记到了总线上");
        }
        return out;
    }

    private static void checkSupertypes(Class<?> registered, Class<?> type) {
        if (type == null || type == Object.class) {
            return;
        }
        for (Method m : type.getDeclaredMethods()) {
            if (m.isAnnotationPresent(SubscribeEvent.class)) {
                throw new IllegalArgumentException("登记的是 " + registered.getName() + "，但它的父类型 " + type.getName()
                        + " 上有监听方法 " + m + "；监听只能写在被登记的类自己身上");
            }
        }
        checkSupertypes(registered, type.getSuperclass());
        for (Class<?> i : type.getInterfaces()) {
            checkSupertypes(registered, i);
        }
    }

    private static String descriptor(Method m) {
        return MethodType.methodType(m.getReturnType(), m.getParameterTypes()).toMethodDescriptorString();
    }

    @SuppressWarnings("unchecked")
    private static Consumer<Object> makeInvoker(Method m, Object instance) {
        try {
            MethodHandles.Lookup lookup = Compat.privateLookupIn(m.getDeclaringClass(), MethodHandles.lookup());
            MethodHandle mh = lookup.unreflect(m);
            MethodType erased = MethodType.methodType(void.class, Object.class);
            MethodType actual = MethodType.methodType(void.class, m.getParameterTypes()[0]);
            if (instance == null) {
                CallSite cs = LambdaMetafactory.metafactory(lookup, "accept",
                        MethodType.methodType(Consumer.class), erased, mh, actual);
                return (Consumer<Object>) cs.getTarget().invoke();
            }
            CallSite cs = LambdaMetafactory.metafactory(lookup, "accept",
                    MethodType.methodType(Consumer.class, m.getDeclaringClass()), erased, mh, actual);
            return (Consumer<Object>) cs.getTarget().invoke(instance);
        } catch (Throwable t) {
            // 生成不了调用点（类加载器、模块可见性之类）就退回反射：慢，但行为一样
            m.setAccessible(true);
            return e -> {
                try {
                    m.invoke(instance, e);
                } catch (InvocationTargetException ex) {
                    throw sneaky(ex.getCause());
                } catch (IllegalAccessException ex) {
                    throw new IllegalStateException(ex);
                }
            };
        }
    }

    @SuppressWarnings("unchecked")
    private static <X extends Throwable> RuntimeException sneaky(Throwable t) throws X {
        throw (X) t;
    }

    // ==================== 转发登记 ====================

    /**
     * 平台声明这些事件类在这个平台上有人转发或发出（不分阶段）。可以多次调用、重复声明。
     * 监听某个已声明事件类本身或它的父类都算有人发；只监听某个子类的不算。
     */
    public void provide(Class<?>... eventTypes) {
        synchronized (lock) {
            for (Class<?> c : eventTypes) {
                checkEventType(c);
                provided.computeIfAbsent(c, k -> EnumSet.noneOf(EventStage.class));
            }
        }
    }

    /** 平台声明这个事件类会发，并且只发这几个阶段。 */
    public void provideStages(Class<?> eventType, EventStage... stages) {
        if (stages.length == 0) {
            throw new IllegalArgumentException("分阶段的事件至少要报一个阶段：" + eventType.getName());
        }
        synchronized (lock) {
            checkEventType(eventType);
            provided.computeIfAbsent(eventType, k -> EnumSet.noneOf(EventStage.class)).addAll(Arrays.asList(stages));
        }
    }

    private static void checkEventType(Class<?> c) {
        if (!Event.class.isAssignableFrom(c)) {
            throw new IllegalArgumentException("不是本模组总线的事件类：" + c.getName());
        }
    }

    /**
     * 检查现有的全部监听都收得到事件（事件类有平台在发，要的阶段平台也发），有缺的一次列全抛 {@link IllegalStateException}。
     * 调过之后（不论有没有抛）进入严格模式，之后登记的监听当场检查。
     */
    public void verifyProvided() {
        synchronized (lock) {
            strict = true;
            List<String> missing = new ArrayList<>();
            for (Listener l : all) {
                String p = problemOf(l);
                if (p != null) {
                    missing.add(p);
                }
            }
            if (!missing.isEmpty()) {
                throw new IllegalStateException(missingMessage(missing));
            }
        }
    }

    /** 这个事件类有没有平台在发：监听的参数类型是某个已声明事件类本身或它的父类。 */
    public boolean isProvided(Class<?> listenedType) {
        synchronized (lock) {
            for (Class<?> p : provided.keySet()) {
                if (listenedType.isAssignableFrom(p)) {
                    return true;
                }
            }
            return false;
        }
    }

    /** 这个监听在当前平台上收不收得到；收得到返回 null。调用方持锁。 */
    private String problemOf(Listener l) {
        boolean any = false;
        boolean staged = false;
        Set<EventStage> offered = EnumSet.noneOf(EventStage.class);
        for (Map.Entry<Class<?>, Set<EventStage>> e : provided.entrySet()) {
            if (l.eventType.isAssignableFrom(e.getKey())) {
                any = true;
                if (!e.getValue().isEmpty()) {
                    staged = true;
                    offered.addAll(e.getValue());
                }
            }
        }
        String who = l.name + " 监听的 " + l.eventType.getName();
        if (!any) {
            return who + "：这个平台没有转发";
        }
        if (l.stages.isEmpty()) {
            // on() 挂的临时监听没有注解可写，不要求
            return staged && l.annotated ? who + "：这个事件分阶段发，注解上要写 stage" : null;
        }
        if (!staged) {
            return who + "：注解写了 stage " + l.stages + "，但平台发的这个事件不分阶段";
        }
        Set<EventStage> lacking = EnumSet.copyOf(l.stages);
        lacking.removeAll(offered);
        return lacking.isEmpty() ? null : who + "：要的阶段 " + lacking + " 平台不发（平台发 " + offered + "）";
    }

    private static String missingMessage(List<String> missing) {
        return "这些监听在当前平台上收不到事件，永远不会被调用（平台转发层漏登记了事件或阶段，或这个平台没有）：\n  "
                + String.join("\n  ", missing);
    }

    // ==================== 计时、出错日志 ====================

    /** 按监听计时的探针，参数：监听的「类#方法(描述符)」、事件的实际类、这一次的耗时（纳秒）。 */
    @FunctionalInterface
    public interface ListenerProbe {
        void record(String listener, Class<?> eventClass, long nanos);
    }

    /** 装上或摘掉（传 null）探针。默认没有，没有时分发循环不取时间。 */
    public void setListenerProbe(ListenerProbe probe) {
        this.probe = probe;
    }

    /** 测试用：出错日志改写到别处。参数是日志文字和要打堆栈的异常（只记一行时为 null）。 */
    void setFailureLog(BiConsumer<String, Throwable> log) {
        this.failureLog = Objects.requireNonNull(log);
    }

    private void reportFailure(Listener l, Event event, EventPriority phase, Throwable t) {
        long n = failures.computeIfAbsent(l.name + '|' + t.getClass().getName(), k -> new AtomicLong()).incrementAndGet();
        if (n > FULL_LOGS && n % LOG_EVERY != 0) {
            return;
        }
        String message = "事件监听抛出异常：" + l.name + "，事件 " + event.getClass().getName() + "，" + phase
                + "档（同档后面的监听照常执行，这一档跑完再抛出）";
        if (n <= FULL_LOGS) {
            failureLog.accept(message, t);
        } else {
            failureLog.accept(message + "；同一监听同一种异常第 " + n + " 次（" + t + "），之后每 " + LOG_EVERY + " 次记一行", null);
        }
    }

    private void record(ListenerProbe p, Listener l, Event event, long nanos) {
        try {
            p.record(l.name, event.getClass(), nanos);
        } catch (RuntimeException e) {
            // 探针是外面装进来的，它出错不能拖垮分发：摘掉，记一次
            if (probe == p) {
                probe = null;
                failureLog.accept("监听计时探针出错，已摘掉：" + p, e);
            }
        }
    }

    // ==================== 分发 ====================

    /** 五档依次分发。返回传进来的事件，方便链式读结果。 */
    public <T extends Event> T post(T event) {
        Listener[][] t = table(event.getClass());
        if (t == EMPTY) {
            return event;
        }
        ICancellableEvent c = event instanceof ICancellableEvent cc ? cc : null;
        for (int i = 0; i < t.length; i++) {
            if (t[i].length != 0) {
                dispatch(t[i], event, c, PRIORITIES[i]);
            }
        }
        return event;
    }

    /**
     * 只分发一档。Forge 的转发层在平台事件的同一档里调它，
     * 本模组监听和别的模组监听之间的先后、改值、取消就和直接挂在平台总线上一样。
     */
    public void postPhase(Event event, EventPriority priority) {
        Listener[] ls = table(event.getClass())[priority.ordinal()];
        if (ls.length != 0) {
            dispatch(ls, event, event instanceof ICancellableEvent cc ? cc : null, priority);
        }
    }

    /**
     * 取某个事件类（实际分发时的类）此刻的分档监听表，之后的登记 / 注销不影响拿到的这份。
     * 转发层在最高档取一次、五档都按它分发：平台总线也是整次分发用同一份表。
     */
    public Snapshot snapshot(Class<? extends Event> eventClass) {
        Listener[][] t = table(eventClass);
        return t == EMPTY ? Snapshot.NONE : new Snapshot(t);
    }

    /** 按 {@link #snapshot} 取到的那份表分发一档。 */
    public void postPhase(Event event, EventPriority priority, Snapshot snapshot) {
        Listener[] ls = snapshot.table[priority.ordinal()];
        if (ls.length != 0) {
            dispatch(ls, event, event instanceof ICancellableEvent cc ? cc : null, priority);
        }
    }

    /** 只有一档有监听时返回那一档的序号；没有监听返回 {@link #NO_PHASE}，不止一档返回 {@link #MANY_PHASES}。 */
    public int onlyPhase(Class<? extends Event> eventClass) {
        return onlyPhase(table(eventClass));
    }

    private static int onlyPhase(Listener[][] t) {
        if (t == EMPTY) {
            return NO_PHASE;
        }
        int only = NO_PHASE;
        for (int i = 0; i < t.length; i++) {
            if (t[i].length != 0) {
                if (only != NO_PHASE) {
                    return MANY_PHASES;
                }
                only = i;
            }
        }
        return only;
    }

    public static final int NO_PHASE = -1;
    public static final int MANY_PHASES = -2;

    /** 监听表的代号：每次登记 / 注销有变化就变。拿它和 {@link Phases#generation()} 比，就知道缓存的分档情况还能不能用。 */
    public int generation() {
        return generation;
    }

    /**
     * 某个事件类（实际分发时的类）此刻的分档情况，带取的时候的代号。不可变，可以在线程间随手共用。
     * 先读代号再取表：中间有人登记的话拿到的表比代号新，下次一比代号对不上就重取，不会把旧表当新的用。
     */
    public Phases phases(Class<? extends Event> eventClass) {
        int g = generation;
        Listener[][] t = table(eventClass);
        int mask = 0;
        for (int i = 0; i < t.length; i++) {
            if (t[i].length != 0) {
                mask |= 1 << i;
            }
        }
        return new Phases(g, t == EMPTY ? Snapshot.NONE : new Snapshot(t), mask, onlyPhase(t));
    }

    /** 按此刻的监听表分发一档；这一档没有监听就不调 {@code wrap}。 */
    public <P> void postPhase(Class<? extends Event> eventClass, EventPriority priority, P source,
                              Function<P, ? extends Event> wrap) {
        Listener[] ls = table(eventClass)[priority.ordinal()];
        if (ls.length != 0) {
            Event event = wrap.apply(source);
            dispatch(ls, event, event instanceof ICancellableEvent cc ? cc : null, priority);
        }
    }

    /** 有没有任何监听会收到这个类的事件。 */
    public boolean hasListeners(Class<? extends Event> eventClass) {
        return table(eventClass) != EMPTY;
    }

    private void dispatch(Listener[] ls, Event event, ICancellableEvent c, EventPriority phase) {
        ListenerProbe p = probe;
        Throwable first = null;
        for (Listener l : ls) {
            if (c != null && !l.receiveCanceled && c.isCanceled()) {
                continue;
            }
            long start = p == null ? 0L : System.nanoTime();
            try {
                l.invoker.accept(event);
            } catch (VirtualMachineError e) {
                throw e;
            } catch (Throwable t) {
                reportFailure(l, event, phase, t);
                if (first == null) {
                    first = t;
                } else if (t != first) {
                    first.addSuppressed(t);
                }
            }
            if (p != null) {
                record(p, l, event, System.nanoTime() - start);
            }
        }
        if (first != null) {
            throw sneaky(first);
        }
    }

    private Listener[][] table(Class<?> eventClass) {
        Listener[][] t = tables.get(eventClass);
        if (t != null) {
            return t;
        }
        synchronized (lock) {
            // 在锁里建表并放进当前这张缓存：登记也在锁里换缓存，所以不会把旧表放进新缓存
            Map<Class<?>, Listener[][]> cache = tables;
            t = cache.get(eventClass);
            if (t != null) {
                return t;
            }
            int n = PRIORITIES.length;
            List<List<Listener>> buckets = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                buckets.add(new ArrayList<>());
            }
            boolean any = false;
            for (Listener l : all) {
                if (l.eventType.isAssignableFrom(eventClass)) {
                    buckets.get(l.priority.ordinal()).add(l);
                    any = true;
                }
            }
            if (!any) {
                t = EMPTY;
            } else {
                t = new Listener[n][];
                for (int i = 0; i < n; i++) {
                    List<Listener> b = buckets.get(i);
                    b.sort(ORDER);
                    t[i] = b.toArray(new Listener[0]);
                }
            }
            cache.put(eventClass, t);
            return t;
        }
    }

    private static final Comparator<Listener> ORDER =
            Comparator.comparingInt((Listener l) -> l.order).thenComparingLong(l -> l.seq);

    // ==================== 导出 ====================

    /**
     * 按执行顺序列出某个事件类（实际分发时的类）会经过的监听，每行
     * {@code 档位序号-档位名 \t 同档内序号(三位) \t 类全名#方法(描述符) \t receiveCanceled \t order}，
     * 注解上写了阶段的再加一列阶段（逗号隔开）。前几列和从 Forge 总线导出的基准格式一致，可以逐档对比。
     */
    public List<String> dump(Class<?> eventClass) {
        List<String> out = new ArrayList<>();
        Listener[][] t = table(eventClass);
        for (int i = 0; i < t.length; i++) {
            for (int j = 0; j < t[i].length; j++) {
                Listener l = t[i][j];
                String line = i + "-" + PRIORITIES[i] + "\t" + String.format("%03d", j) + "\t" + l.name + "\t"
                        + l.receiveCanceled + "\t" + l.order;
                if (!l.stages.isEmpty()) {
                    line += "\t" + String.join(",", l.stages.stream().map(Enum::name).collect(Compat.toList()));
                }
                out.add(line);
            }
        }
        return out;
    }

    /** 所有被监听的事件类（监听参数上写的类）按类名排好，每类前面一行 {@code == 类全名}，后面是 {@link #dump(Class)} 的行。 */
    public List<String> dump() {
        Map<String, Class<?>> types = new TreeMap<>();
        for (Listener l : all) {
            types.put(l.eventType.getName(), l.eventType);
        }
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Class<?>> e : types.entrySet()) {
            out.add("== " + e.getKey());
            out.addAll(dump(e.getValue()));
        }
        return out;
    }

    // ==================== 内部类型 ====================

    private @Desugar record Listener(Class<?> eventType, EventPriority priority, boolean receiveCanceled, int order,
                            Set<EventStage> stages, boolean annotated, long seq,
                            Consumer<Object> invoker, Object target, String name) {
    }

    /** {@link #snapshot} 取到的分档监听表，不可变；只能交回给 {@link #postPhase(Event, EventPriority, Snapshot)}。 */
    public static final class Snapshot {
        static final Snapshot NONE = new Snapshot(EMPTY);
        private final Listener[][] table;

        private Snapshot(Listener[][] table) {
            this.table = table;
        }

        public boolean isEmpty() {
            return this == NONE;
        }
    }

    /** {@link #phases} 取到的结果。{@code only} 同 {@link #onlyPhase}。 */
    public static final class Phases {
        private final int generation;
        private final Snapshot snapshot;
        private final int mask;
        private final int only;

        private Phases(int generation, Snapshot snapshot, int mask, int only) {
            this.generation = generation;
            this.snapshot = snapshot;
            this.mask = mask;
            this.only = only;
        }

        public int generation() {
            return generation;
        }

        public Snapshot snapshot() {
            return snapshot;
        }

        public boolean has(EventPriority priority) {
            return (mask & 1 << priority.ordinal()) != 0;
        }

        public int only() {
            return only;
        }
    }

    /** {@link #on} 返回的句柄：{@code run()} 或 {@code unregister(handle)} 都能摘掉那个监听，摘多次无害。 */
    public static final class Handle implements Runnable {
        private final KuvaEventBus bus;

        private Handle(KuvaEventBus bus) {
            this.bus = bus;
        }

        @Override
        public void run() {
            bus.unregister(this);
        }
    }
}
