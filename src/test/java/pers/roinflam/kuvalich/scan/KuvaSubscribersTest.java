package pers.roinflam.kuvalich.scan;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/** 照清单登记：按端过滤、按清单顺序、先初始化类、每端只许一次、类不存在就抛异常。 */
class KuvaSubscribersTest {

    static boolean bothAInitialized;
    static boolean clientInitialized;

    public static class BothA {
        static {
            bothAInitialized = true;
        }
    }

    public static class BothB {
    }

    public static class ClientOnly {
        static {
            clientInitialized = true;
        }
    }

    private static final String P = KuvaSubscribersTest.class.getName() + "$";

    private static List<ScanIndex.Subscriber> entries() {
        return Compat.listOf(
                new ScanIndex.Subscriber(SubscriberSide.BOTH, P + "BothA"),
                new ScanIndex.Subscriber(SubscriberSide.BOTH, P + "BothB"),
                new ScanIndex.Subscriber(SubscriberSide.CLIENT, P + "ClientOnly"));
    }

    @BeforeEach
    @AfterEach
    void reset() {
        KuvaSubscribers.resetForTest();
    }

    @Test
    void registersOnlyRequestedSideInListOrder() {
        List<Class<?>> got = new ArrayList<>();
        List<Class<?>> returned = KuvaSubscribers.register(SubscriberSide.BOTH, entries(), got::add);
        assertEquals(Compat.listOf(BothA.class, BothB.class), got);
        assertEquals(got, returned);
        assertTrue(bothAInitialized, "登记前要先初始化类");
        assertFalse(clientInitialized, "只登记两端的时候不许碰仅客户端的类");

        List<Class<?>> client = new ArrayList<>();
        KuvaSubscribers.register(SubscriberSide.CLIENT, entries(), client::add);
        assertEquals(Compat.listOf(ClientOnly.class), client);
        assertTrue(clientInitialized);
    }

    @Test
    void sameSideTwiceThrows() {
        KuvaSubscribers.register(SubscriberSide.BOTH, entries(), c -> {
        });
        assertThrows(IllegalStateException.class, () -> KuvaSubscribers.register(SubscriberSide.BOTH, entries(), c -> {
        }));
    }

    @Test
    void missingClassThrows() {
        List<ScanIndex.Subscriber> broken = Compat.listOf(new ScanIndex.Subscriber(SubscriberSide.BOTH, P + "Gone"));
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> KuvaSubscribers.register(SubscriberSide.BOTH, broken, c -> {
                }));
        assertTrue(e.getMessage().contains("Gone"), e.getMessage());
        // 失败的那一端不算登记过，重来还是报真正的原因
        e = assertThrows(IllegalStateException.class, () -> KuvaSubscribers.register(SubscriberSide.BOTH, broken, c -> {
        }));
        assertTrue(e.getMessage().contains("Gone"), e.getMessage());
    }
}
