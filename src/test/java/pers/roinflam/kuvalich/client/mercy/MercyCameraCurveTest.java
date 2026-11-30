package pers.roinflam.kuvalich.client.mercy;

import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.mercy.MercyBeats;
import pers.roinflam.kuvalich.mercy.MercyCameraPath;
import pers.roinflam.kuvalich.mercy.MercyPlan;
import pers.roinflam.kuvalich.mercy.MercyVariant;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * 处决机位对拍：机位表、绕注视点转、轨迹叠加、感化收尾的环绕、分段时刻和几条缓动曲线。
 * {@link #dump} 只靠反射按名字调，同一份在 1.20.1 的源码上跑出来的结果存在 {@value #GOLDEN}，这里逐条比。
 */
class MercyCameraCurveTest {

    static final String GOLDEN = "camera-curves-1.20.1.txt";
    private static final String PKG = "pers.roinflam.kuvalich.client.mercy.";

    @Test
    void curvesMatch121() throws Exception {
        List<String> mine = dump("net.minecraft.util.math.Vec3d");
        List<String> ref = new ArrayList<>();
        InputStream in = MercyCameraCurveTest.class.getResourceAsStream(GOLDEN);
        assertNotNull(in, GOLDEN);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                if (!line.isEmpty()) {
                    ref.add(line);
                }
            }
        }
        assertEquals(ref.size(), mine.size(), "case count");
        for (int i = 0; i < ref.size(); i++) {
            sameLine(ref.get(i), mine.get(i));
        }
    }

    /** orientCamera 末尾换机位：平移换成机位，转角度（含震动、滚转）和开头那几样晃动照留，三种视角都一样 */
    @Test
    void placeViewKeepsShake() throws Exception {
        Method place = method(Class.forName(PKG + "MercyCamera"), "placeView", 7);
        double eye = 1.62D;
        double[] d = {1.2D, 0.7D, -2.5D};
        double[][] pres = {
                mul(translate(0.012D, -0.021D, 0.0D), mul(rot(2, 1.5D), rot(0, 0.8D))),
                mul(rot(1, 23.0D), mul(scale(1.0D / 1.1D, 1.0D, 1.0D), rot(1, -23.0D)))};
        double[] r = mul(rot(2, 3.0D + 0.4D), mul(rot(0, 12.0D - 0.7D), rot(1, 37.0D + 1.1D + 180.0D)));
        for (double[] pre : pres) {
            for (int view = 0; view < 3; view++) {
                double[] back = switch (view) {
                    case 0 -> translate(0.0D, 0.0D, 0.05D);
                    case 1 -> translate(0.0D, 0.0D, -3.7D);
                    default -> mul(rot(1, 180.0D), mul(rot(0, -180.0D), mul(translate(0.0D, 0.0D, -3.7D),
                            rot(0, 180.0D))));
                };
                double[] tail = mul(pre, mul(back, mul(r, translate(0.0D, -eye, 0.0D))));
                double[] want = mul(pre, mul(r, translate(-d[0], -d[1], -d[2])));
                float[] out = new float[16];
                place.invoke(null, toF(pre), toF(tail), view == 2, d[0], d[1], d[2], out);
                for (int i = 0; i < 16; i++) {
                    assertEquals(want[i], out[i], 1.0E-4D, "view " + view + " m" + i);
                }
            }
        }
    }

    private static void sameLine(String want, String got) {
        String[] a = want.split(" ");
        String[] b = got.split(" ");
        if (a.length != b.length || !a[0].equals(b[0])) {
            fail("\n1.20.1: " + want + "\n1.12.2: " + got);
        }
        for (int i = 1; i < a.length; i++) {
            if (a[i].equals(b[i])) {
                continue;
            }
            try {
                double x = Double.parseDouble(a[i]);
                double y = Double.parseDouble(b[i]);
                assertTrue(Math.abs(x - y) <= 1.0E-6D * Math.max(1.0D, Math.abs(x)), "\n1.20.1: " + want + "\n1.12.2: " + got);
            } catch (NumberFormatException ex) {
                fail("\n1.20.1: " + want + "\n1.12.2: " + got);
            }
        }
    }

    // ==================== 两边共用的取数 ====================

    static List<String> dump(String vecClass) throws Exception {
        Ctx c = new Ctx(vecClass);
        List<String> out = new ArrayList<>();
        curves(c, out);
        shots(c, out);
        rigs(c, out);
        paths(c, out);
        convert(c, out);
        segments(c, out);
        return out;
    }

    private static void curves(Ctx c, List<String> out) throws Exception {
        for (long d = -20L; d <= 420L; d += 7L) {
            out.add("curve " + d + " " + c.call("whip", d) + " " + c.call("impactEnvelope", d, 260) + " "
                    + c.call("impactEnvelope", d, 360) + " " + c.call("shakeEnvelope", d, 100));
        }
        for (int i = -2; i <= 22; i++) {
            float u = i * 0.05F;
            out.add("ease " + u + " " + c.call("sine", u) + " " + c.call("outCubic", u));
        }
        for (int seed = -60; seed <= 60; seed += 7) {
            out.add("hash " + seed + " " + c.call("hash", seed) + " " + c.call("hash", seed * 31 + 11));
        }
    }

    /** 每套、每种结果的分段时刻：只记换镜头的那几刻 */
    private static void shots(Ctx c, List<String> out) throws Exception {
        for (MercyVariant v : MercyVariant.values()) {
            for (int stabs = 1; stabs <= 3; stabs++) {
                for (int prefix = 0; prefix <= stabs; prefix++) {
                    for (int conv = 0; conv < 2; conv++) {
                        if (conv == 1 && (stabs < 3 || prefix < 3)) {
                            continue;
                        }
                        MercyPlan.Plan p = c.plan(v, stabs, prefix, false, conv == 1);
                        int hb = (Integer) c.timeline("handbackMs", p, false);
                        StringBuilder sb = new StringBuilder("shot " + v.name() + " " + stabs + " " + prefix + " " + conv
                                + " " + hb);
                        Object last = null;
                        for (long t = 0L; t <= hb + 200L; t += 10L) {
                            Object s = c.call("plannedShot", p, hb, t);
                            if (s != last) {
                                sb.append(' ').append(t).append(':').append(s);
                                last = s;
                            }
                        }
                        out.add(sb.toString());
                    }
                }
            }
        }
    }

    /** 机位表放到三种朝向、两种身高、两侧，再绕注视点转那几档 */
    private static void rigs(Ctx c, List<String> out) throws Exception {
        Object[] shots = c.shot.getEnumConstants();
        for (double yaw : new double[]{0.0D, 37.0D, 211.5D}) {
            for (double unit : new double[]{1.0D, 0.56D}) {
                for (int stabs = 2; stabs <= 3; stabs++) {
                    Object e = c.exec(MercyVariant.LICH_A, c.plan(MercyVariant.LICH_A, stabs, 1, false, false), yaw, unit,
                            MercyCameraPath.Motion.FULL);
                    for (Object s : shots) {
                        String n = ((Enum<?>) s).name();
                        if (n.equals("GAME") || n.equals("CONVERT") || (n.equals("WIDE") != (stabs == 2))) {
                            continue;
                        }
                        for (int side : new int[]{1, -1}) {
                            Object p = c.call("place", e, s, side);
                            out.add("rig " + yaw + " " + unit + " " + n + " " + side + " " + c.pose(p));
                            for (double deg : new double[]{15.0D, 45.0D, -30.0D}) {
                                out.add("swing " + yaw + " " + unit + " " + n + " " + side + " " + deg + " "
                                        + c.vec(c.call("swing", e, c.posOf(p), c.lookOf(p), side, deg)));
                            }
                        }
                    }
                }
            }
        }
    }

    /** 排过轨迹的套路：本套机位叠推拉、绕、升降以后的位置和注视点，进机位、切宽镜头的进度 */
    private static void paths(Ctx c, List<String> out) throws Exception {
        float[] m = new float[MercyCameraPath.CHANNELS];
        for (MercyVariant v : MercyVariant.values()) {
            if (v.thrall || !MercyCameraPath.has(v)) {
                continue;
            }
            for (MercyCameraPath.Motion mo : new MercyCameraPath.Motion[]{MercyCameraPath.Motion.FULL,
                    MercyCameraPath.Motion.REDUCED}) {
                for (int prefix : new int[]{3, 1}) {
                    MercyPlan.Plan p = c.plan(v, 3, prefix, false, false);
                    Object e = c.exec(v, p, 37.0D, 1.0D, mo);
                    Object own = c.call("own", v);
                    Object base = c.call("place", e, own, 1);
                    int last = (Integer) c.timeline("lastStab", p);
                    int end = (Integer) c.call("windowEnd", e);
                    MercyBeats.Lich b = MercyBeats.lich(v);
                    for (long t = b.cutIn - 40L; t <= end + 400L; t += 120L) {
                        boolean ok = MercyCameraPath.sample(v, last, mo, t, t + 10_000L, m);
                        String head = "path " + v.name() + " " + mo + " " + prefix + " " + t + " " + ok + " "
                                + c.call("entryProgress", e, t) + " " + c.call("wideProgress", e, t);
                        out.add(ok ? head + " " + c.pose(c.call("moved", e, base, m)) : head);
                    }
                }
            }
        }
    }

    /** 感化收尾的双人侧面：三档、两侧、两种绕开的角度，从跪地特写到交还 */
    private static void convert(Ctx c, List<String> out) throws Exception {
        for (MercyVariant v : new MercyVariant[]{MercyVariant.LICH_A, MercyVariant.LICH_H}) {
            MercyPlan.Plan p = c.plan(v, 3, 3, false, true);
            int hb = (Integer) c.timeline("handbackMs", p, false);
            for (MercyCameraPath.Motion mo : MercyCameraPath.Motion.values()) {
                for (int mirror : new int[]{1, -1}) {
                    for (float bearing : new float[]{0.0F, 35.0F}) {
                        Object e = c.exec(v, p, 211.5D, 0.8D, mo);
                        c.set(e, "handbackMs", hb);
                        c.set(e, "convertCamMirror", mirror);
                        c.set(e, "convertCamMotion", mo);
                        c.set(e, "convertRoom", c.room(bearing));
                        for (long t = MercyBeats.lich(v).closeup; t <= hb; t += 300L) {
                            out.add("convert " + v.name() + " " + mo + " " + mirror + " " + bearing + " " + t + " "
                                    + c.pose(c.callOn(c.conv, "at", e, t)));
                        }
                    }
                }
            }
        }
    }

    private static void segments(Ctx c, List<String> out) throws Exception {
        Random r = new Random(9017L);
        for (int i = 0; i < 40; i++) {
            Object a = c.v(r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
            Object b = i % 7 == 0 ? a : c.v(r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
            Object p = c.v(r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
            Object q = i % 5 == 0 ? p : c.v(r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
            out.add("seg " + i + " " + c.call("segmentPointDistance", a, b, p) + " "
                    + c.call("segmentSegmentDistance", a, b, p, q));
        }
    }

    /** 反射的那一层：向量类两边不同，别的按名字找 */
    private static final class Ctx {
        final Class<?> vec;
        final Constructor<?> vecNew;
        final Field vx, vy, vz;
        final Class<?> cam = Class.forName(PKG + "MercyCamera");
        final Class<?> conv = Class.forName(PKG + "MercyConvertCam");
        final Class<?> exec = Class.forName(PKG + "MercyClient$Exec");
        final Class<?> cache = Class.forName(PKG + "MercyCamera$ShotCache");
        final Class<?> shot = Class.forName(PKG + "MercyCamera$Shot");
        final Class<?> timeline = Class.forName(PKG + "MercyTimeline");
        final Object unsafe;
        final Method allocate;

        Ctx(String vecClass) throws Exception {
            vec = Class.forName(vecClass);
            vecNew = vec.getConstructor(double.class, double.class, double.class);
            vx = vec.getField("x");
            vy = vec.getField("y");
            vz = vec.getField("z");
            Class<?> u = Class.forName("sun.misc.Unsafe");
            Field f = u.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            unsafe = f.get(null);
            allocate = u.getMethod("allocateInstance", Class.class);
        }

        Object v(double x, double y, double z) throws Exception {
            return vecNew.newInstance(x, y, z);
        }

        String vec(Object o) throws Exception {
            return vx.getDouble(o) + " " + vy.getDouble(o) + " " + vz.getDouble(o);
        }

        Object posOf(Object pose) throws Exception {
            return pose.getClass().getMethod("pos").invoke(pose);
        }

        Object lookOf(Object pose) throws Exception {
            return pose.getClass().getMethod("look").invoke(pose);
        }

        String pose(Object p) throws Exception {
            Method fov = p.getClass().getMethod("fov");
            Method ok = p.getClass().getMethod("ok");
            fov.setAccessible(true);
            ok.setAccessible(true);
            return vec(posOf(p)) + " " + vec(lookOf(p)) + " " + fov.invoke(p) + " " + ok.invoke(p);
        }

        MercyPlan.Plan plan(MercyVariant v, int stabs, int prefix, boolean mirror, boolean convert) {
            MercyPlan.Plan p = new MercyPlan.Plan(stabs, prefix, v, new int[]{-1, -1, -1}, new int[3], false, 0, false,
                    mirror);
            return convert ? p.withConvert() : p;
        }

        Object exec(MercyVariant v, MercyPlan.Plan plan, double yawDeg, double unit, MercyCameraPath.Motion motion)
                throws Exception {
            Object e = allocate.invoke(unsafe, exec);
            double a = Math.toRadians(yawDeg);
            double fx = Math.cos(a), fz = Math.sin(a);
            Object pl = v(10.5D, 64.0D, -3.25D);
            set(e, "plan", plan);
            set(e, "variant", v);
            set(e, "pl", pl);
            set(e, "pe", v(10.5D + fx * 1.1D, 64.0D, -3.25D + fz * 1.1D));
            set(e, "f", v(fx, 0.0D, fz));
            set(e, "s", v(fz, 0.0D, -fx));
            set(e, "side", plan.mirror() ? -1 : 1);
            set(e, "handbackMs", timeline("handbackMs", plan, false));
            Constructor<?> k = cache.getDeclaredConstructor();
            k.setAccessible(true);
            Object sc = k.newInstance();
            set(sc, "unit", unit);
            set(sc, "targetHeight", 3.4D * unit);
            set(sc, "targetWidth", 1.75D * unit);
            set(sc, "motion", motion);
            set(e, "shots", sc);
            return e;
        }

        Object room(float bearing) throws Exception {
            Class<?> r = Class.forName(PKG + "MercyPose$ConvertRoom");
            Constructor<?> k = r.getDeclaredConstructor(float.class, float.class, float.class);
            k.setAccessible(true);
            return k.newInstance(bearing, 1.0F, 1.0F);
        }

        void set(Object o, String name, Object value) throws Exception {
            Field f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.set(o, value);
        }

        Object call(String name, Object... args) throws Exception {
            return callOn(cam, name, args);
        }

        Object timeline(String name, Object... args) throws Exception {
            return callOn(timeline, name, args);
        }

        Object callOn(Class<?> owner, String name, Object... args) throws Exception {
            return method(owner, name, args.length).invoke(null, args);
        }
    }

    private static Method method(Class<?> owner, String name, int params) {
        for (Method m : owner.getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == params) {
                m.setAccessible(true);
                return m;
            }
        }
        throw new IllegalArgumentException(owner.getSimpleName() + "." + name + "/" + params);
    }

    // ==================== 列主序 4×4 ====================

    private static double[] mul(double[] a, double[] b) {
        double[] o = new double[16];
        for (int c = 0; c < 4; c++) {
            for (int r = 0; r < 4; r++) {
                double v = 0.0D;
                for (int k = 0; k < 4; k++) {
                    v += a[k * 4 + r] * b[c * 4 + k];
                }
                o[c * 4 + r] = v;
            }
        }
        return o;
    }

    private static double[] translate(double x, double y, double z) {
        double[] m = scale(1.0D, 1.0D, 1.0D);
        m[12] = x;
        m[13] = y;
        m[14] = z;
        return m;
    }

    private static double[] scale(double x, double y, double z) {
        double[] m = new double[16];
        m[0] = x;
        m[5] = y;
        m[10] = z;
        m[15] = 1.0D;
        return m;
    }

    /** 绕 x（0）、y（1）、z（2）轴转，同 glRotate */
    private static double[] rot(int axis, double deg) {
        double a = Math.toRadians(deg);
        double c = Math.cos(a), s = Math.sin(a);
        double[] m = scale(1.0D, 1.0D, 1.0D);
        int i = (axis + 1) % 3, j = (axis + 2) % 3;
        m[i * 4 + i] = c;
        m[j * 4 + j] = c;
        m[i * 4 + j] = s;
        m[j * 4 + i] = -s;
        return m;
    }

    private static float[] toF(double[] m) {
        float[] f = new float[16];
        for (int i = 0; i < 16; i++) {
            f[i] = (float) m[i];
        }
        return f;
    }
}
