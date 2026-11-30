package pers.roinflam.kuvalich.parity;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.parity.Side.EnumArg;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 处决里几个纯 Java 的类，在两个版本上跑同一份输入，输出逐项比：时刻表（MercyBeats）、声音时点（MercySoundCues）、
 * 计划位编解码（MercyPlan）。静态方法和常量 {@link PureClassParityTest} 已经整类扫过，这里补它够不着的：
 * 工厂方法返回的对象上带参数的实例方法。
 */
class MercyPureParityTest {

    private static final String P = "pers.roinflam.kuvalich.mercy.";
    private static final String VARIANT = P + "MercyVariant";

    @BeforeAll
    static void needBase() {
        assumeTrue(CrossVersion.unavailable() == null, String.valueOf(CrossVersion.unavailable()));
    }

    private static List<String> variants() {
        List<String> out = new ArrayList<>();
        for (Object v : CrossVersion.base().load(VARIANT).getEnumConstants()) {
            out.add(((Enum<?>) v).name());
        }
        return out;
    }

    private static boolean thrall(String variant) {
        try {
            return (Boolean) CrossVersion.base().load(VARIANT).getField("thrall").get(CrossVersion.base().enumConstant(VARIANT, variant));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object t(Supplier<Object> f) {
        try {
            return f.get();
        } catch (RuntimeException e) {
            return Dump.ofThrown(e);
        }
    }

    @Test
    void variantsAreTheSame() {
        CrossVersion.assertParity("套路枚举", s -> {
            List<Object> out = new ArrayList<>();
            for (Object v : s.load(VARIANT).getEnumConstants()) {
                out.add(v);
                out.add(s.callOn(v, "orbits"));
            }
            return out;
        });
    }

    @Test
    void beatsObjects() {
        for (String v : variants()) {
            boolean thrall = thrall(v);
            CrossVersion.assertParity("时刻表 " + v, s -> {
                Object b = s.call(P + "MercyBeats", thrall ? "thrall" : "lich", EnumArg.of(VARIANT, v));
                List<Object> out = new ArrayList<>();
                out.add(b);
                out.add(s.call(P + "MercyBeats", "stabMs", EnumArg.of(VARIANT, v)));
                if (!thrall) {
                    out.add(t(() -> s.callOn(b, "hitstopShortened")));
                    for (int i = 0; i < 3; i++) {
                        int k = i;
                        out.add(t(() -> s.callOn(b, "stab", k)));
                    }
                    for (int i = 0; i < 3; i++) {
                        int k = i + 1;
                        out.add(t(() -> s.callOn(b, "fill", k)));
                        out.add(t(() -> s.callOn(b, "fillTick", k)));
                    }
                    for (int i = 0; i < 3; i++) {
                        int k = i;
                        out.add(t(() -> s.callOn(b, "minGap", k)));
                    }
                    int steps = (Integer) s.callOn(b, "convertStepCount");
                    for (int i = 0; i <= steps; i++) {
                        int k = i;
                        out.add(t(() -> s.callOn(b, "convertStep", k)));
                    }
                    for (int stabs = 0; stabs <= 4; stabs++) {
                        for (int prefix = 0; prefix <= 4; prefix++) {
                            int a = stabs;
                            int c = prefix;
                            out.add(t(() -> s.callOn(b, "hitstopMs", a, c)));
                            out.add(t(() -> s.callOn(b, "serverVisibleMs", a, c)));
                        }
                    }
                }
                return out;
            });
        }
    }

    @Test
    void soundCues() {
        for (String v : variants()) {
            CrossVersion.assertParity("声音时点 " + v, s -> {
                List<Object> out = new ArrayList<>();
                for (Object r : s.load(P + "MercySoundCues$Result").getEnumConstants()) {
                    String name = ((Enum<?>) r).name();
                    for (int done = -1; done <= 4; done++) {
                        int d = done;
                        out.add(t(() -> s.call(P + "MercySoundCues", "cues", EnumArg.of(VARIANT, v),
                                EnumArg.of(P + "MercySoundCues$Result", name), d)));
                    }
                }
                return out;
            });
        }
    }

    @Test
    void planEncodeDecode() {
        int[][] ids = {{-1, -1, -1}, {0, 4, 8}, {9, 2, -1}, {14, 15, 3}};
        int[][] left = {{0, 0, 0}, {3, 1, 2}, {1, 1, 1}, {5, -1, 3}};
        for (String v : variants()) {
            CrossVersion.assertParity("计划位 " + v, s -> {
                List<Object> out = new ArrayList<>();
                for (int stabs = 0; stabs <= 4; stabs++) {
                    for (int prefix = 0; prefix <= 4; prefix++) {
                        for (int c = 0; c < ids.length; c++) {
                            boolean flag = ((stabs + prefix + c) & 1) == 0;
                            Object plan = s.make(P + "MercyPlan$Plan", stabs, prefix, EnumArg.of(VARIANT, v), ids[c], left[c],
                                    flag, c, !flag, flag);
                            Object enc = s.call(P + "MercyPlan", "encode", plan);
                            out.add(enc);
                            out.add(s.call(P + "MercyPlan", "decode", enc));
                            out.add(s.call(P + "MercyPlan", "hasChoiceWindow", enc));
                        }
                    }
                }
                return out;
            });
        }
    }

    /** 夹具自检：两边结果真的不一样时要能比出来，不是永远通过 */
    @Test
    void detectsADifference() {
        Object a = CrossVersion.base().call(P + "MercyCurve", "ease", 1, 0.25F);
        Object b = CrossVersion.now().call(P + "MercyCurve", "ease", 1, 0.75F);
        assertNotEquals(Dump.of(a), Dump.of(b));
    }
}
