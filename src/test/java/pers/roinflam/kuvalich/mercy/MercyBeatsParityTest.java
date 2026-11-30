package pers.roinflam.kuvalich.mercy;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 处决时刻表和几处纯计算要和 1.20.1 逐项相同：服务端按它推进，客户端按它演，两边各算一份。
 * mercy-1.20.1.txt 是 1.20.1 的同名类跑 {@link #dump()} 得到的。
 */
class MercyBeatsParityTest {

    private static final String GOLDEN = "mercy-1.20.1.txt";

    @Test
    void sameAs1201() throws IOException {
        InputStream in = MercyBeatsParityTest.class.getResourceAsStream(GOLDEN);
        assertNotNull(in, GOLDEN);
        String[] want = read(in).split("\n");
        String[] got = dump().split("\n");
        int n = Math.min(want.length, got.length);
        for (int i = 0; i < n; i++) {
            assertEquals(want[i], got[i], "line " + (i + 1));
        }
        assertEquals(want.length, got.length, "line count");
    }

    static String dump() {
        StringBuilder sb = new StringBuilder();
        constants(sb, MercyBeats.class, "MercyBeats");
        constants(sb, MercyHitstop.class, "MercyHitstop");
        constants(sb, MercyCurve.class, "MercyCurve");
        for (int ms = -60; ms <= 6000; ms += 23) {
            sb.append("ticks ").append(ms).append(' ').append(MercyBeats.roundTicks(ms)).append(' ')
                    .append(MercyBeats.ceilTicks(ms)).append('\n');
        }
        for (MercyVariant v : MercyVariant.values()) {
            sb.append("== ").append(v.name()).append(" stabMs ").append(Arrays.toString(MercyBeats.stabMs(v))).append('\n');
            Object beats = v.thrall ? MercyBeats.thrall(v) : MercyBeats.lich(v);
            fields(sb, beats);
            if (!v.thrall) {
                lichCalls(sb, MercyBeats.lich(v));
            }
            for (MercySoundCues.Result r : MercySoundCues.Result.values()) {
                for (int done = 0; done <= 3; done++) {
                    sb.append("cues ").append(r.name()).append(' ').append(done).append(':');
                    try {
                        for (MercySoundCues.Cue c : MercySoundCues.cues(v, r, done)) {
                            sb.append(' ').append(c.layer().name()).append('@').append(c.ms()).append('/')
                                    .append(bits(c.vol())).append('/').append(bits(c.pitch())).append('/')
                                    .append(c.stab()).append('/').append(c.impact());
                        }
                    } catch (RuntimeException ex) {
                        sb.append(" ERR ").append(ex.getClass().getName());
                    }
                    sb.append('\n');
                }
            }
        }
        for (MercySoundCues.Layer l : MercySoundCues.Layer.values()) {
            sb.append("lead ").append(l.name()).append(' ').append(MercySoundCues.lead(l)).append('\n');
        }
        hitstop(sb);
        curve(sb);
        plan(sb);
        return sb.toString();
    }

    private static void lichCalls(StringBuilder sb, MercyBeats.Lich b) {
        sb.append("hitstopShortened ").append(b.hitstopShortened()).append('\n');
        for (int i = 0; i < 3; i++) {
            sb.append("stab ").append(i).append(' ').append(b.stab(i)).append('\n');
        }
        for (int k = 1; k <= 3; k++) {
            sb.append("fill ").append(k).append(' ').append(b.fill(k)).append(' ').append(b.fillTick(k)).append('\n');
        }
        for (int i = 0; i < 2; i++) {
            int g = i;
            sb.append("minGap ").append(i).append(' ').append(call(() -> b.minGap(g))).append('\n');
        }
        sb.append("convertSteps ").append(b.convertStepCount());
        for (int i = 0; i < b.convertStepCount(); i++) {
            sb.append(' ').append(b.convertStep(i));
        }
        sb.append('\n');
        for (int stabs = 1; stabs <= 3; stabs++) {
            for (int prefix = 0; prefix <= 3; prefix++) {
                int s = stabs, p = prefix;
                sb.append("hitstop ").append(stabs).append(' ').append(prefix).append(' ')
                        .append(call(() -> Arrays.toString(b.hitstopMs(s, p)))).append(" visible ")
                        .append(call(() -> Arrays.toString(b.serverVisibleMs(s, p)))).append('\n');
            }
        }
    }

    private static void hitstop(StringBuilder sb) {
        for (int stabs = 1; stabs <= 3; stabs++) {
            for (int prefix = 0; prefix <= 3; prefix++) {
                int count = MercyHitstop.stabCount(stabs, prefix);
                sb.append("stabCount ").append(stabs).append(' ').append(prefix).append(' ').append(count);
                for (int i = 0; i < count; i++) {
                    sb.append(' ').append(MercyHitstop.desired(i, count));
                }
                sb.append('\n');
            }
        }
        int[] stabs = {790, 1650, 2900};
        int[] holds = {45, 70, 110};
        for (int hold : new int[]{0, 45, 70, 110, 150}) {
            sb.append("span ").append(hold).append(' ').append(MercyHitstop.span(hold)).append('\n');
        }
        for (long t = 0; t <= 3600; t += 29) {
            sb.append("hs ").append(t).append(' ').append(bits(MercyHitstop.lagOf(1650, 70, t))).append(' ')
                    .append(bits(MercyHitstop.lag(stabs, holds, t))).append(' ')
                    .append(MercyHitstop.warp(stabs, holds, t)).append(' ')
                    .append(bits(MercyHitstop.clipSpeed(stabs, holds, Math.max(0, t - 50), t))).append('\n');
        }
    }

    private static void curve(StringBuilder sb) {
        for (int mode = 0; mode <= 8; mode++) {
            sb.append("base ").append(mode).append(' ').append(MercyCurve.base(mode)).append('\n');
            for (int i = 0; i <= 40; i++) {
                float x = i / 40.0F;
                sb.append("ease ").append(mode).append(' ').append(i).append(' ').append(bits(MercyCurve.ease(mode, x)))
                        .append(' ').append(bits(MercyCurve.ease(mode | MercyCurve.HOLD, x))).append('\n');
            }
        }
        for (int i = 0; i <= 40; i++) {
            float x = i / 40.0F;
            sb.append("over ").append(i).append(' ').append(bits(MercyCurve.over(x))).append(' ')
                    .append(bits(MercyCurve.hermite(0.1F, 0.9F, 0.3F, -0.2F, 250.0F, x))).append(' ')
                    .append(bits(MercyCurve.tangent(120.0F * x, 0.4F, 90.0F, -0.3F))).append('\n');
        }
    }

    private static void plan(StringBuilder sb) {
        int[][] ids = {{-1, -1, -1}, {0, 4, 8}, {9, 2, -1}, {14, 15, 3}};
        int[][] left = {{0, 0, 0}, {3, 1, 2}, {1, 1, 1}, {5, -1, 3}};
        for (MercyVariant v : MercyVariant.values()) {
            for (int stabs = 0; stabs <= 3; stabs++) {
                for (int prefix = 0; prefix <= 4; prefix += 2) {
                    for (int c = 0; c < ids.length; c++) {
                        boolean flag = ((stabs + prefix + c) & 1) == 0;
                        MercyPlan.Plan p = new MercyPlan.Plan(stabs, prefix, v, ids[c], left[c], flag, c, !flag, flag);
                        int enc = MercyPlan.encode(p);
                        MercyPlan.Plan d = MercyPlan.decode(enc);
                        sb.append("plan ").append(v.name()).append(' ').append(stabs).append(' ').append(prefix).append(' ')
                                .append(c).append(' ').append(Integer.toHexString(enc)).append(' ')
                                .append(p.success()).append(p.advance()).append(p.failure()).append(" -> ")
                                .append(d.stabs()).append(' ').append(d.prefix()).append(' ').append(d.variant().name())
                                .append(' ').append(Arrays.toString(d.cardIds())).append(Arrays.toString(d.remaining()))
                                .append(' ').append(d.returnsItems()).append(d.consumed()).append(d.demo()).append(d.mirror())
                                .append(d.convert()).append(' ').append(d.success()).append(d.advance()).append(d.failure())
                                .append(' ').append(MercyPlan.hasChoiceWindow(enc | MercyPlan.CHOICE_WINDOW))
                                .append(MercyPlan.hasChoiceWindow(enc)).append('\n');
                    }
                }
            }
        }
    }

    private static void constants(StringBuilder sb, Class<?> type, String name) {
        List<Field> list = new ArrayList<>();
        for (Field f : type.getFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                list.add(f);
            }
        }
        list.sort(Comparator.comparing(Field::getName));
        for (Field f : list) {
            sb.append(name).append('.').append(f.getName()).append(' ').append(value(f, null)).append('\n');
        }
    }

    private static void fields(StringBuilder sb, Object o) {
        List<Field> list = new ArrayList<>();
        for (Field f : o.getClass().getFields()) {
            if (!Modifier.isStatic(f.getModifiers())) {
                list.add(f);
            }
        }
        list.sort(Comparator.comparing(Field::getName));
        for (Field f : list) {
            sb.append(f.getName()).append(' ').append(value(f, o)).append('\n');
        }
    }

    private static String value(Field f, Object o) {
        try {
            Object v = f.get(o);
            if (v instanceof int[]) {
                return Arrays.toString((int[]) v);
            }
            if (v instanceof Float) {
                return bits((Float) v);
            }
            if (v instanceof Double) {
                return bits((Double) v);
            }
            if (v instanceof Enum) {
                return ((Enum<?>) v).name();
            }
            return String.valueOf(v);
        } catch (IllegalAccessException ex) {
            return "ERR " + ex.getClass().getName();
        }
    }

    private static String call(java.util.function.Supplier<Object> s) {
        try {
            return String.valueOf(s.get());
        } catch (RuntimeException ex) {
            return "ERR " + ex.getClass().getName();
        }
    }

    private static String bits(float f) {
        return Integer.toHexString(Float.floatToIntBits(f));
    }

    private static String bits(double d) {
        return Long.toHexString(Double.doubleToLongBits(d));
    }

    private static String read(InputStream in) throws IOException {
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = s.read(buf)) > 0; ) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8).replace("\r", "");
        }
    }
}
