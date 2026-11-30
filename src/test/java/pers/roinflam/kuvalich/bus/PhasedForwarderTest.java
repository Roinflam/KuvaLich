package pers.roinflam.kuvalich.bus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * NeoForge / Forge 式的分段转发：拿另一条总线扮平台总线，上面挂「别的模组」的监听和五档转发监听
 * （和平台模块的转发层一样都是 receiveCanceled = true），检查先后、改值、取消、包装对象身份、弱引用、并发。
 */
class PhasedForwarderTest {

    static final List<String> LOG = new ArrayList<>();

    @BeforeEach
    void clear() {
        LOG.clear();
    }

    // ---------- 本模组的事件和平台事件 ----------

    public abstract static class HealEvent extends Event implements ICancellableEvent {
        public abstract float getAmount();

        public abstract void setAmount(float a);
    }

    /** 假装的平台事件（在平台总线上发）。 */
    public static class PlatformHeal extends Event implements ICancellableEvent {
        float amount;

        PlatformHeal(float a) {
            amount = a;
        }
    }

    /** equals 永远为真的平台事件：转发表必须按身份比较，不能按 equals。 */
    public static final class EqualPlatformHeal extends PlatformHeal {
        EqualPlatformHeal() {
            super(0);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof EqualPlatformHeal;
        }

        @Override
        public int hashCode() {
            return 1;
        }
    }

    /** 直通包装，和平台模块里的写法一样：只弱引用平台事件，读写、取消都落在平台事件上。 */
    public static final class Wrapped extends HealEvent {
        final WeakEventRef<PlatformHeal> e;

        Wrapped(PlatformHeal p) {
            e = new WeakEventRef<>(p);
        }

        @Override
        public float getAmount() {
            return e.get().amount;
        }

        @Override
        public void setAmount(float a) {
            e.get().amount = a;
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean c) {
            e.get().setCanceled(c);
        }
    }

    // ---------- 本模组监听 ----------

    public static class ModListeners {
        static int highestId;
        static boolean sameObject = true;

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void first(HealEvent e) {
            highestId = System.identityHashCode(e);
            LOG.add("mod.HIGHEST amount=" + e.getAmount());
        }

        @SubscribeEvent(priority = EventPriority.HIGH)
        public static void high(HealEvent e) {
            LOG.add("mod.HIGH");
        }

        @SubscribeEvent
        public static void normal(HealEvent e) {
            LOG.add("mod.NORMAL amount=" + e.getAmount());
            e.setAmount(e.getAmount() * 2);
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void low(HealEvent e) {
            sameObject &= System.identityHashCode(e) == highestId;
            LOG.add("mod.LOW amount=" + e.getAmount() + " same=" + (System.identityHashCode(e) == highestId));
        }

        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
        public static void cleanup(HealEvent e) {
            LOG.add("mod.LOWEST(rc) canceled=" + e.isCanceled());
        }
    }

    // ---------- 别的模组（挂在平台总线上） ----------

    public static class OtherMod {
        @SubscribeEvent(priority = EventPriority.HIGH)
        public static void high(PlatformHeal e) {
            LOG.add("other.HIGH amount=" + e.amount);
            e.amount += 1;
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void low(PlatformHeal e) {
            LOG.add("other.LOW amount=" + e.amount);
        }
    }

    public static class OtherCanceler {
        @SubscribeEvent(priority = EventPriority.NORMAL)
        public static void cancel(PlatformHeal e) {
            LOG.add("other.NORMAL cancel");
            e.setCanceled(true);
        }
    }

    /** 五档转发监听挂到平台总线上，和平台模块转发层的做法一样。 */
    static PhasedForwarder<PlatformHeal, Wrapped> bridge(KuvaEventBus platform, KuvaEventBus mod) {
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, Wrapped::new);
        for (EventPriority p : EventPriority.values()) {
            platform.on(PlatformHeal.class, p, true, e -> f.phase(e, p));
        }
        return f;
    }

    // ---------- 小样原有的断言 ----------

    @Test
    void interleavesWithOtherModsAndKeepsOneWrapper() {
        KuvaEventBus mod = new KuvaEventBus();
        mod.register(ModListeners.class);
        KuvaEventBus platform = new KuvaEventBus();
        platform.register(OtherMod.class);
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        PlatformHeal pe = new PlatformHeal(3);
        platform.post(pe);
        assertEquals(Compat.listOf("mod.HIGHEST amount=3.0", "other.HIGH amount=3.0", "mod.HIGH", "mod.NORMAL amount=4.0",
                "other.LOW amount=8.0", "mod.LOW amount=8.0 same=true", "mod.LOWEST(rc) canceled=false"), LOG);
        assertEquals(8.0f, pe.amount, "结果写在平台事件上");
        assertEquals(0, f.liveSize(), "最低档之后表里清掉");
    }

    @Test
    void otherModCancelSkipsLaterModListeners() {
        KuvaEventBus mod = new KuvaEventBus();
        mod.register(ModListeners.class);
        KuvaEventBus platform = new KuvaEventBus();
        platform.register(OtherMod.class);
        bridge(platform, mod);
        platform.register(OtherCanceler.class); // 登记在转发之后，同档里排在本模组后面
        platform.post(new PlatformHeal(3));
        assertEquals(Compat.listOf("mod.HIGHEST amount=3.0", "other.HIGH amount=3.0", "mod.HIGH", "mod.NORMAL amount=4.0",
                "other.NORMAL cancel", "mod.LOWEST(rc) canceled=true"), LOG);
    }

    // ---------- 加项 ----------

    @Test
    void modCancelIsVisibleToOtherMods() {
        KuvaEventBus mod = new KuvaEventBus();
        mod.on(HealEvent.class, EventPriority.HIGHEST, false, e -> e.setCanceled(true));
        KuvaEventBus platform = new KuvaEventBus();
        bridge(platform, mod);
        platform.register(OtherMod.class);
        PlatformHeal pe = new PlatformHeal(1);
        platform.post(pe);
        assertTrue(pe.isCanceled());
        assertEquals(Compat.listOf(), LOG, "别的模组的普通监听也被本模组的取消挡掉");
    }

    @Test
    void noModListenersMeansNoWrapper() {
        KuvaEventBus mod = new KuvaEventBus();
        KuvaEventBus platform = new KuvaEventBus();
        AtomicInteger made = new AtomicInteger();
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, p -> {
            made.incrementAndGet();
            return new Wrapped(p);
        });
        for (EventPriority p : EventPriority.values()) {
            platform.on(PlatformHeal.class, p, true, e -> f.phase(e, p));
        }
        platform.register(OtherMod.class);
        PlatformHeal pe = new PlatformHeal(1);
        platform.post(pe);
        assertEquals(0, made.get());
        assertEquals(2.0f, pe.amount, "平台事件照常往下走");
    }

    @Test
    void wrapperTableIsByIdentity() {
        KuvaEventBus mod = new KuvaEventBus();
        mod.on(HealEvent.class, EventPriority.HIGHEST, false, e -> { });
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, Wrapped::new);
        EqualPlatformHeal a = new EqualPlatformHeal();
        EqualPlatformHeal b = new EqualPlatformHeal();
        f.phase(a, EventPriority.HIGHEST);
        f.phase(b, EventPriority.HIGHEST);
        assertNotSame(f.liveWrapper(a), f.liveWrapper(b), "equals 相等的两个平台事件各有各的包装");
        assertSame(a, f.liveWrapper(a).e.get());
    }

    @Test
    void highestAlwaysStartsFresh() {
        // 同一个平台事件对象被再发一次：最高档换新包装，不接着用上一次的
        KuvaEventBus mod = new KuvaEventBus();
        List<Object> seen = new ArrayList<>();
        mod.on(HealEvent.class, EventPriority.HIGHEST, false, seen::add);
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, Wrapped::new);
        PlatformHeal pe = new PlatformHeal(1);
        f.phase(pe, EventPriority.HIGHEST);
        f.phase(pe, EventPriority.HIGHEST);
        assertNotSame(seen.get(0), seen.get(1));
    }

    @Test
    void listenerThrowLeavesEntryButOnlyWeaklyHeld() throws Exception {
        // 监听抛异常，最低档跑不到，表项留着；平台事件只被弱引用，没人用之后照样能回收
        KuvaEventBus mod = new KuvaEventBus();
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> {
            throw new IllegalStateException("boom");
        });
        // 只有一档有监听时不进表，再挂一档才走表
        mod.on(HealEvent.class, EventPriority.LOW, false, e -> { });
        KuvaEventBus platform = new KuvaEventBus();
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        WeakReference<PlatformHeal> probe = postAndForget(platform);
        assertEquals(1, f.liveSize(), "抛异常后最低档没跑，表项还在");
        for (int i = 0; i < 100 && probe.get() != null; i++) {
            System.gc();
            Thread.sleep(10);
        }
        assertNull(probe.get(), "表（键和包装对象）都没有强引用平台事件");
        // 弱键表在之后的写操作里清掉失效项；写几次让各个分段都清一遍
        for (int i = 0; i < 1000 && f.liveSize() > 0; i++) {
            f.phase(new PlatformHeal(0), EventPriority.LOWEST);
        }
        assertEquals(0, f.liveSize());
    }

    private static WeakReference<PlatformHeal> postAndForget(KuvaEventBus platform) {
        PlatformHeal pe = new PlatformHeal(1);
        assertThrows(IllegalStateException.class, () -> platform.post(pe));
        return new WeakReference<>(pe);
    }

    @Test
    void wrapperUnusableAfterPlatformEventCollected() throws Exception {
        AtomicReference<Wrapped> kept = new AtomicReference<>();
        WeakReference<PlatformHeal> probe = keepWrapper(kept);
        for (int i = 0; i < 100 && probe.get() != null; i++) {
            System.gc();
            Thread.sleep(10);
        }
        assertNull(probe.get());
        assertThrows(IllegalStateException.class, () -> kept.get().getAmount(), "分发结束后再读包装对象要明确报错，而不是读到旧值");
    }

    private static WeakReference<PlatformHeal> keepWrapper(AtomicReference<Wrapped> kept) {
        PlatformHeal pe = new PlatformHeal(1);
        kept.set(new Wrapped(pe));
        assertEquals(1.0f, kept.get().getAmount());
        return new WeakReference<>(pe);
    }

    @Test
    void concurrentThreadsKeepTheirOwnWrappers() throws Exception {
        // 单人游戏里客户端线程和内置服务端线程同时经过转发层：各自的事件全程对应各自的包装，表最后清空
        KuvaEventBus mod = new KuvaEventBus();
        ThreadLocal<Object> highest = new ThreadLocal<>();
        AtomicInteger mismatch = new AtomicInteger();
        AtomicInteger lowest = new AtomicInteger();
        mod.on(HealEvent.class, EventPriority.HIGHEST, false, highest::set);
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> {
            if (highest.get() != e) {
                mismatch.incrementAndGet();
            }
            e.setAmount(e.getAmount() + 1);
        });
        mod.on(HealEvent.class, EventPriority.LOWEST, true, e -> {
            if (highest.get() != e) {
                mismatch.incrementAndGet();
            }
            lowest.incrementAndGet();
        });
        KuvaEventBus platform = new KuvaEventBus();
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        int threads = 8;
        int per = 5_000;
        Thread[] ts = new Thread[threads];
        AtomicReference<Throwable> err = new AtomicReference<>();
        AtomicInteger wrongAmount = new AtomicInteger();
        for (int i = 0; i < threads; i++) {
            ts[i] = new Thread(() -> {
                try {
                    for (int k = 0; k < per; k++) {
                        PlatformHeal pe = platform.post(new PlatformHeal(k));
                        if (pe.amount != k + 1) {
                            wrongAmount.incrementAndGet();
                        }
                    }
                } catch (Throwable t) {
                    err.set(t);
                }
            });
            ts[i].start();
        }
        for (Thread t : ts) {
            t.join();
        }
        assertNull(err.get());
        assertEquals(0, mismatch.get());
        assertEquals(0, wrongAmount.get());
        assertEquals(threads * per, lowest.get());
        assertEquals(0, f.liveSize());
    }

    // ---------- 监听全在同一档 ----------

    @Test
    void singlePhaseBuildsOneWrapperWithoutTable() {
        KuvaEventBus mod = new KuvaEventBus();
        List<Object> seen = new ArrayList<>();
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> {
            seen.add(e);
            LOG.add("mod.NORMAL amount=" + e.getAmount());
        });
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> {
            seen.add(e);
            e.setAmount(e.getAmount() * 2);
        });
        KuvaEventBus platform = new KuvaEventBus();
        AtomicInteger made = new AtomicInteger();
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, p -> {
            made.incrementAndGet();
            return new Wrapped(p);
        });
        for (EventPriority p : EventPriority.values()) {
            platform.on(PlatformHeal.class, p, true, e -> f.phase(e, p));
        }
        platform.register(OtherMod.class);
        PlatformHeal pe = new PlatformHeal(3);
        platform.post(pe);
        assertEquals(Compat.listOf("other.HIGH amount=3.0", "mod.NORMAL amount=4.0", "other.LOW amount=8.0"), LOG);
        assertEquals(1, made.get());
        assertSame(seen.get(0), seen.get(1));
        assertEquals(0, f.liveSize());
    }

    @Test
    void singlePhaseRespectsOtherModCancel() {
        KuvaEventBus mod = new KuvaEventBus();
        mod.on(HealEvent.class, EventPriority.LOW, false, e -> LOG.add("mod.LOW"));
        mod.on(HealEvent.class, EventPriority.LOW, true, e -> LOG.add("mod.LOW(rc) canceled=" + e.isCanceled()));
        KuvaEventBus platform = new KuvaEventBus();
        bridge(platform, mod);
        platform.register(OtherCanceler.class);
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf("other.NORMAL cancel", "mod.LOW(rc) canceled=true"), LOG);
    }

    @Test
    void singlePhaseReentrantPost() {
        KuvaEventBus mod = new KuvaEventBus();
        KuvaEventBus platform = new KuvaEventBus();
        List<Object> seen = new ArrayList<>();
        AtomicInteger depth = new AtomicInteger();
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> {
            seen.add(e);
            if (depth.getAndIncrement() == 0) {
                platform.post(((Wrapped) e).e.get());
            }
        });
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        platform.post(new PlatformHeal(1));
        assertEquals(2, seen.size());
        assertNotSame(seen.get(0), seen.get(1));
        assertEquals(0, f.liveSize());
    }

    @Test
    void becomingMultiPhaseUsesTableFromNextEvent() {
        KuvaEventBus mod = new KuvaEventBus();
        List<KuvaEventBus.Handle> added = new ArrayList<>();
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> {
            LOG.add("normal");
            if (added.isEmpty()) {
                added.add(mod.on(HealEvent.class, EventPriority.HIGH, false, x -> LOG.add("high")));
            }
        });
        KuvaEventBus platform = new KuvaEventBus();
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf("normal"), LOG);
        LOG.clear();
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf("high", "normal"), LOG);
        assertEquals(0, f.liveSize());
    }

    // ---------- 一次分发用同一份监听表、重入 ----------

    @Test
    void listenersAddedOrRemovedMidDispatchWaitForNextEvent() {
        // 平台总线整次分发用同一份表；转发层在最高档取快照，中途挂上 / 摘掉的监听从下一次事件才生效
        KuvaEventBus mod = new KuvaEventBus();
        List<KuvaEventBus.Handle> added = new ArrayList<>();
        KuvaEventBus.Handle normal = mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> LOG.add("normal"));
        mod.on(HealEvent.class, EventPriority.HIGH, false, e -> {
            LOG.add("high");
            if (added.isEmpty()) {
                added.add(mod.on(HealEvent.class, EventPriority.LOW, false, x -> LOG.add("late")));
                normal.run();
            }
        });
        KuvaEventBus platform = new KuvaEventBus();
        bridge(platform, mod);
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf("high", "normal"), LOG, "摘掉的这次照跑，新挂的这次不跑");
        LOG.clear();
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf("high", "late"), LOG);
    }

    @Test
    void reentrantPostOfSameEventKeepsOuterWrapper() {
        // 同一个平台事件对象在自己的分发里再发一次：内层用新包装，内层结束后外层后几档接着用外层的
        KuvaEventBus mod = new KuvaEventBus();
        KuvaEventBus platform = new KuvaEventBus();
        List<Object> highest = new ArrayList<>();
        List<Object> low = new ArrayList<>();
        AtomicInteger depth = new AtomicInteger();
        mod.on(HealEvent.class, EventPriority.HIGHEST, false, highest::add);
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> {
            if (depth.getAndIncrement() == 0) {
                platform.post(((Wrapped) e).e.get());
            }
        });
        mod.on(HealEvent.class, EventPriority.LOW, false, low::add);
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        platform.post(new PlatformHeal(1));
        assertEquals(2, highest.size());
        assertNotSame(highest.get(0), highest.get(1));
        assertEquals(Compat.listOf(highest.get(1), highest.get(0)), low, "内层先结束，外层的低档拿的还是外层的包装");
        assertEquals(0, f.liveSize());
    }

    @Test
    void reentrantPostWithNoListenersLeft() {
        // 外层分发途中把监听全摘了再重发：内层没有监听，后几档不能拿外层的包装去分发；外层照自己的快照跑完
        KuvaEventBus mod = new KuvaEventBus();
        KuvaEventBus platform = new KuvaEventBus();
        List<KuvaEventBus.Handle> hs = new ArrayList<>();
        AtomicInteger depth = new AtomicInteger();
        hs.add(mod.on(HealEvent.class, EventPriority.HIGH, false, e -> {
            if (depth.getAndIncrement() == 0) {
                hs.forEach(Runnable::run);
                platform.post(((Wrapped) e).e.get());
            }
        }));
        hs.add(mod.on(HealEvent.class, EventPriority.LOW, false, e -> LOG.add("low")));
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        platform.post(new PlatformHeal(1));
        assertEquals(1, depth.get(), "内层不能借外层的包装把高档再跑一遍");
        assertEquals(Compat.listOf("low"), LOG, "只有外层的低档跑了一次");
        assertEquals(0, f.liveSize());
    }

    // ---------- 包装对象的身份 ----------

    /** 五档各挂一个监听，按档记下拿到的包装。 */
    private static List<List<Object>> recordAllPhases(KuvaEventBus mod) {
        List<List<Object>> seen = new ArrayList<>();
        for (EventPriority p : EventPriority.values()) {
            List<Object> tier = java.util.Collections.synchronizedList(new ArrayList<>());
            seen.add(tier);
            mod.on(HealEvent.class, p, true, tier::add);
        }
        return seen;
    }

    @Test
    void oneWrapperPerPlatformEventAcrossAllPhases() {
        KuvaEventBus mod = new KuvaEventBus();
        List<List<Object>> seen = recordAllPhases(mod);
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, Wrapped::new);
        PlatformHeal a = new PlatformHeal(1);
        PlatformHeal b = new PlatformHeal(2);
        // 两个平台事件在同一个线程上逐档交替推进（像一个事件的监听里发了另一个同类事件）
        for (EventPriority p : EventPriority.values()) {
            f.phase(a, p);
            f.phase(b, p);
        }
        Object wa = seen.get(0).get(0);
        Object wb = seen.get(0).get(1);
        assertNotSame(wa, wb, "不同的原事件拿到不同的包装");
        for (List<Object> tier : seen) {
            assertEquals(2, tier.size());
            assertSame(wa, tier.get(0), "同一个原事件五档拿到同一个包装");
            assertSame(wb, tier.get(1));
        }
        assertSame(a, ((Wrapped) wa).e.get());
        assertSame(b, ((Wrapped) wb).e.get());
        assertEquals(0, f.liveSize());
    }

    @Test
    void twoThreadsInterleavingPhasesEachSeeTheirOwnEvent() throws Exception {
        interleaveTwoThreads(true);
    }

    @Test
    void twoThreadsInterleavingSinglePhaseEachSeeTheirOwnEvent() throws Exception {
        interleaveTwoThreads(false);
    }

    /**
     * 客户端线程和内置服务端线程同时发同一种事件：两个线程每推进一档都在栅栏上碰头，
     * 保证两边的五档严格交错，每个监听拿到的包装都必须指向本线程自己的平台事件。
     */
    private static void interleaveTwoThreads(boolean multiPhase) throws Exception {
        KuvaEventBus mod = new KuvaEventBus();
        ThreadLocal<PlatformHeal> own = new ThreadLocal<>();
        AtomicInteger checked = new AtomicInteger();
        AtomicInteger wrong = new AtomicInteger();
        java.util.function.Consumer<HealEvent> check = e -> {
            checked.incrementAndGet();
            if (((Wrapped) e).e.get() != own.get()) {
                wrong.incrementAndGet();
            }
        };
        EventPriority[] tiers = multiPhase
                ? EventPriority.values()
                : new EventPriority[]{EventPriority.NORMAL};
        for (EventPriority p : tiers) {
            mod.on(HealEvent.class, p, true, check);
        }
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, Wrapped::new);
        int rounds = 200;
        java.util.concurrent.CyclicBarrier barrier = new java.util.concurrent.CyclicBarrier(2);
        AtomicReference<Throwable> err = new AtomicReference<>();
        Runnable body = () -> {
            try {
                for (int r = 0; r < rounds; r++) {
                    PlatformHeal pe = new PlatformHeal(r);
                    own.set(pe);
                    for (EventPriority p : EventPriority.values()) {
                        barrier.await();
                        f.phase(pe, p);
                    }
                }
            } catch (Throwable t) {
                err.compareAndSet(null, t);
                barrier.reset();
            }
        };
        Thread client = new Thread(body, "client");
        Thread server = new Thread(body, "server");
        client.start();
        server.start();
        client.join(30_000);
        server.join(30_000);
        assertNull(err.get());
        assertEquals(2 * rounds * tiers.length, checked.get());
        assertEquals(0, wrong.get(), "有监听拿到了另一个线程的事件");
        assertEquals(0, f.liveSize());
    }

    // ---------- 空档跳过、监听表变了马上跟上 ----------

    /** 包装函数，数一下建了几个包装。 */
    private static java.util.function.Function<PlatformHeal, Wrapped> counting(AtomicInteger made) {
        return p -> {
            made.incrementAndGet();
            return new Wrapped(p);
        };
    }

    @Test
    void phasesTrackRegistrationAndParentListeners() {
        KuvaEventBus mod = new KuvaEventBus();
        KuvaEventBus.Phases none = mod.phases(Wrapped.class);
        assertEquals(KuvaEventBus.NO_PHASE, none.only());
        assertTrue(none.snapshot().isEmpty());
        // 监听写在父类上，包装类照样算有监听
        KuvaEventBus.Handle h = mod.on(HealEvent.class, EventPriority.LOW, false, e -> { });
        assertNotEquals(none.generation(), mod.generation(), "登记之后代号要变");
        KuvaEventBus.Phases low = mod.phases(Wrapped.class);
        assertEquals(EventPriority.LOW.ordinal(), low.only());
        for (EventPriority p : EventPriority.values()) {
            assertEquals(p == EventPriority.LOW, low.has(p), p.name());
        }
        mod.on(Event.class, EventPriority.HIGHEST, false, e -> { });
        KuvaEventBus.Phases two = mod.phases(Wrapped.class);
        assertEquals(KuvaEventBus.MANY_PHASES, two.only());
        assertTrue(two.has(EventPriority.HIGHEST) && two.has(EventPriority.LOW) && !two.has(EventPriority.NORMAL));
        int before = mod.generation();
        h.run();
        assertNotEquals(before, mod.generation(), "注销之后代号要变");
        assertEquals(EventPriority.HIGHEST.ordinal(), mod.phases(Wrapped.class).only());
        before = mod.generation();
        h.run();
        assertEquals(before, mod.generation(), "摘第二次什么都没变，代号也不动");
    }

    @Test
    void emptyPhasesBuildNothing() {
        KuvaEventBus mod = new KuvaEventBus();
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> LOG.add("normal"));
        AtomicInteger made = new AtomicInteger();
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, counting(made));
        PlatformHeal pe = new PlatformHeal(1);
        for (EventPriority p : EventPriority.values()) {
            f.phase(pe, p);
            if (p != EventPriority.NORMAL) {
                assertEquals(p.compareTo(EventPriority.NORMAL) < 0 ? 0 : 1, made.get(), p + " 档不该建包装");
            }
            assertEquals(0, f.liveSize(), "只有一档有监听，不进表");
        }
        assertEquals(Compat.listOf("normal"), LOG);

        // 完全没有监听的转发：五档都不建包装、不进表
        AtomicInteger made2 = new AtomicInteger();
        PhasedForwarder<PlatformHeal, Wrapped> idle = new PhasedForwarder<>(new KuvaEventBus(), Wrapped.class,
                counting(made2));
        for (EventPriority p : EventPriority.values()) {
            idle.phase(pe, p);
        }
        assertEquals(0, made2.get());
        assertEquals(0, idle.liveSize());
    }

    @Test
    void listenersAddedOrRemovedBetweenEventsApplyAtOnce() {
        // 转发对象先建好（构造时就取了一次分档情况），之后挂上 / 摘掉的监听要从下一次事件起马上生效
        KuvaEventBus mod = new KuvaEventBus();
        KuvaEventBus platform = new KuvaEventBus();
        AtomicInteger made = new AtomicInteger();
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, counting(made));
        for (EventPriority p : EventPriority.values()) {
            platform.on(PlatformHeal.class, p, true, e -> f.phase(e, p));
        }
        platform.post(new PlatformHeal(1));
        assertEquals(0, made.get());

        KuvaEventBus.Handle low = mod.on(HealEvent.class, EventPriority.LOW, false, e -> LOG.add("low"));
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf("low"), LOG);

        LOG.clear();
        List<Object> seen = new ArrayList<>();
        KuvaEventBus.Handle highest = mod.on(HealEvent.class, EventPriority.HIGHEST, false, e -> {
            seen.add(e);
            LOG.add("highest");
        });
        KuvaEventBus.Handle rest = mod.on(HealEvent.class, EventPriority.LOW, false, seen::add);
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf("highest", "low"), LOG);
        assertSame(seen.get(0), seen.get(1), "变成多档之后同一个原事件拿同一个包装");
        assertEquals(0, f.liveSize());

        LOG.clear();
        highest.run();
        low.run();
        int madeBefore = made.get();
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf(), LOG, "摘掉的不再收到");
        assertEquals(madeBefore + 1, made.get(), "剩一档有监听，只建一个包装");

        LOG.clear();
        rest.run();
        mod.on(HealEvent.class, EventPriority.NORMAL, false, e -> {
            // 只有一档有监听的事件不建帧，按每档此刻的表分发：中途在后面某档挂上的，这一次就收到
            if (LOG.isEmpty()) {
                mod.on(HealEvent.class, EventPriority.LOWEST, true, x -> LOG.add("late lowest"));
            }
            LOG.add("normal");
        });
        platform.post(new PlatformHeal(1));
        assertEquals(Compat.listOf("normal", "late lowest"), LOG);
        assertEquals(0, f.liveSize());
    }

    @Test
    void lateListenerOnSharedBusIsSeenByExistingForwarder() {
        // 正式代码里转发对象在构造期建好，晚登记的监听走 KuvaBus.get().on(...)，和这里一样是同一条总线
        KuvaEventBus mod = new KuvaEventBus();
        KuvaEventBus platform = new KuvaEventBus();
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        platform.post(new PlatformHeal(1));
        for (EventPriority p : EventPriority.values()) {
            KuvaEventBus.Handle h = mod.on(HealEvent.class, p, false, e -> LOG.add(p.name()));
            platform.post(new PlatformHeal(1));
            h.run();
            platform.post(new PlatformHeal(1));
        }
        assertEquals(Compat.listOf("HIGHEST", "HIGH", "NORMAL", "LOW", "LOWEST"), LOG);
        assertEquals(0, f.liveSize());
    }

    @Test
    void framesBuiltAndClearedWhenFirstOrLastPhaseIsEmpty() {
        // 监听分在两档：不论首尾档有没有监听，最高档都建帧、最低档都清帧，两档拿同一个包装，不同原事件拿不同包装
        EventPriority[] all = EventPriority.values();
        for (int i = 0; i < all.length; i++) {
            for (int j = i + 1; j < all.length; j++) {
                LOG.clear();
                KuvaEventBus mod = new KuvaEventBus();
                List<Object> first = new ArrayList<>();
                List<Object> second = new ArrayList<>();
                mod.on(HealEvent.class, all[i], false, first::add);
                mod.on(HealEvent.class, all[j], false, second::add);
                AtomicInteger made = new AtomicInteger();
                PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, counting(made));
                PlatformHeal a = new PlatformHeal(1);
                PlatformHeal b = new PlatformHeal(2);
                String combo = all[i] + "+" + all[j];
                for (EventPriority p : all) {
                    f.phase(a, p);
                    f.phase(b, p);
                    if (p == EventPriority.HIGHEST) {
                        assertEquals(2, f.liveSize(), combo + "：最高档没有监听也要建帧");
                        assertSame(a, f.liveWrapper(a).e.get(), combo);
                    }
                }
                assertEquals(2, made.get(), combo);
                assertEquals(2, first.size(), combo);
                assertEquals(2, second.size(), combo);
                assertSame(first.get(0), second.get(0), combo + "：同一个原事件两档拿同一个包装");
                assertSame(first.get(1), second.get(1), combo);
                assertNotSame(first.get(0), first.get(1), combo + "：不同原事件不同包装");
                assertSame(a, ((Wrapped) first.get(0)).e.get(), combo);
                assertEquals(0, f.liveSize(), combo + "：最低档没有监听也要清帧");
            }
        }
    }

    @Test
    void lastListenedPhaseThrowingStillClearedByEmptyLowest() {
        // 最后一个有监听的档抛异常、平台总线（像部分服务端模组那样单独接住每个监听）照样走到最低档：最低档是空档也要清帧
        KuvaEventBus mod = new KuvaEventBus();
        mod.setFailureLog((m, t) -> { });
        mod.on(HealEvent.class, EventPriority.HIGH, false, e -> LOG.add("high"));
        mod.on(HealEvent.class, EventPriority.LOW, false, e -> {
            throw new IllegalStateException("boom");
        });
        PhasedForwarder<PlatformHeal, Wrapped> f = new PhasedForwarder<>(mod, Wrapped.class, Wrapped::new);
        PlatformHeal pe = new PlatformHeal(1);
        for (EventPriority p : EventPriority.values()) {
            try {
                f.phase(pe, p);
            } catch (IllegalStateException expected) {
                assertEquals(EventPriority.LOW, p);
            }
        }
        assertEquals(Compat.listOf("high"), LOG);
        assertEquals(0, f.liveSize());
    }

    @Test
    void reentrantPostWithEmptyFirstAndLastPhase() {
        // 首尾两档都没有监听时重入：内层照样另起一帧，外层后面那档拿的还是外层的包装
        KuvaEventBus mod = new KuvaEventBus();
        KuvaEventBus platform = new KuvaEventBus();
        List<Object> high = new ArrayList<>();
        List<Object> low = new ArrayList<>();
        AtomicInteger depth = new AtomicInteger();
        mod.on(HealEvent.class, EventPriority.HIGH, false, e -> {
            high.add(e);
            if (depth.getAndIncrement() == 0) {
                platform.post(((Wrapped) e).e.get());
            }
        });
        mod.on(HealEvent.class, EventPriority.LOW, false, low::add);
        PhasedForwarder<PlatformHeal, Wrapped> f = bridge(platform, mod);
        platform.post(new PlatformHeal(1));
        assertEquals(2, high.size());
        assertNotSame(high.get(0), high.get(1));
        assertEquals(Compat.listOf(high.get(1), high.get(0)), low);
        assertEquals(0, f.liveSize());
    }
}
