package pers.roinflam.kuvalich.client.fx;

import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112.entity.Entities;

/** 元素触发专用的几何：贴着目标身体长出来的电弧、冰棱、火舌、磁环、辐射轨道、贯穿线，还有电击连锁的弧。 */
public final class ElementShapes {

    private static final int MAX = 14;
    private static final double[] X = new double[MAX], Y = new double[MAX], Z = new double[MAX];

    /** 同屏的连锁弧到这个数就不画分叉，到两倍就不再加 */
    private static final int CHAIN_SOFT_CAP = 10;
    private static final long[] CHAIN_ENDS = new long[CHAIN_SOFT_CAP * 2];

    private ElementShapes() {
    }

    private static float h(int a, int b) {
        return KuvaFxGeometry.hash01(a, b);
    }

    private static int seed() {
        return (int) (Math.random() * 0xFFFFFF);
    }

    /** 大折拐每次放电才换一条，细抖每帧段都换，看着是同一道电在跳而不是一团乱线 */
    private static void crackle(double ax, double ay, double az, double bx, double by, double bz, int n,
                                double coarse, double fine, int strike, int frame) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double len = Math.max(1.0E-4, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double flat = Math.sqrt(dx * dx + dz * dz);
        double ux = flat < 1.0E-4 ? 1 : -dz / flat, uz = flat < 1.0E-4 ? 0 : dx / flat;
        double vx = -dy * uz / len, vy = (dx * uz - dz * ux) / len, vz = dy * ux / len;
        for (int i = 0; i <= n; i++) {
            double t = (double) i / n;
            double env = Math.min(1, 5 * t * (1 - t));
            double knot = t * 4;
            int k = (int) knot;
            double f = knot - k;
            double j = (Mth.lerp(f, h(strike, k), h(strike, k + 1)) - .5) * 2 * coarse + (h(frame + i * 7, strike) - .5) * 2 * fine;
            double l = (Mth.lerp(f, h(strike + 91, k), h(strike + 91, k + 1)) - .5) * 2 * coarse
                    + (h(frame + i * 13 + 5, strike) - .5) * 2 * fine;
            X[i] = ax + dx * t + (ux * j + vx * l) * env;
            Y[i] = ay + dy * t + vy * l * env;
            Z[i] = az + dz * t + (uz * j + vz * l) * env;
        }
    }

    /** {@code taper} 是末端剩下的亮度，分叉收到 0 */
    private static void electric(KuvaFxGeometry.Ctx ctx, int from, int to, int n, float w, float a, float taper, boolean halo) {
        for (int pass = halo ? 0 : 1; pass < 3; pass++) {
            float width = pass == 0 ? w * 9 : pass == 1 ? w * 3 : w;
            int rgb = pass == 0 ? FxPalette.ELEC_DARK : pass == 1 ? FxPalette.ELEC : FxPalette.ELEC_CORE;
            float k = a * (pass == 0 ? .3F : pass == 1 ? .75F : 1);
            for (int i = from; i < to; i++) {
                KuvaFxGeometry.softLineD(ctx, X[i], Y[i], Z[i], X[i + 1], Y[i + 1], Z[i + 1], width,
                        rgb, k * Mth.lerp((float) i / n, 1, taper), rgb, k * Mth.lerp((i + 1F) / n, 1, taper));
            }
        }
    }

    // ==================== 电 ====================

    /** 连锁的一道弧：从主目标打到这只身上，再顺着同一条路闪两下。 */
    public static boolean chain(Entity from, Entity to, int delayMs) {
        long now = KuvaFxDirector.clockMs();
        int slot = -1, busy = 0;
        for (int i = 0; i < CHAIN_ENDS.length; i++) {
            // 时钟倒退说明换过世界，旧记录作废
            if (CHAIN_ENDS[i] > now && CHAIN_ENDS[i] < now + 5000) busy++;
            else slot = i;
        }
        if (slot < 0) return false;
        Chain arc = new Chain(from, to, delayMs);
        double far = KuvaFxDirector.camDist(arc.pos);
        arc.forks = busy >= CHAIN_SOFT_CAP || far > 24 ? 0 : 2;
        if (!arc.life(delayMs + Chain.LIFE).core().add()) return false;
        CHAIN_ENDS[slot] = now + delayMs + Chain.LIFE;
        return true;
    }

    private static final class Chain extends KuvaFxGeometry.Prim<Chain> {
        static final int LIFE = 430;
        private static final int TRAVEL = 45, POINTS = 12;
        private final Entity to;
        private final int delay, seed = seed();
        private Vec3d end;
        private int forks;

        Chain(Entity from, Entity to, int delay) {
            super(from.getPositionVector().addVector(0, from.height * .55, 0));
            this.to = to;
            this.delay = delay;
            follow(from, .55F);
            end = to.getPositionVector().addVector(0, to.height * .55, 0);
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3d a) {
            float t = age - delay;
            if (t < 0) return;
            if (!Entities.isRemoved(to)) end = KuvaFxGeometry.lerpPos(to, ctx.pt, .55F);
            int strike = t < 85 ? 0 : t < 175 ? 1 : 2;
            float since = t - (strike == 0 ? 0 : strike == 1 ? 85 : 175);
            float fade = 1 - since / (strike == 2 ? 255 : 125);
            int frame = seed + (int) (t / 38) * 17;
            float power = (strike == 0 ? 1 : strike == 1 ? .9F : .7F) * fade * (.82F + .18F * h(frame, 3));
            if (power <= .01F) return;
            double len = a.distanceTo(end);
            int reach = t < TRAVEL ? Math.max(1, (int) (POINTS * t / TRAVEL)) : POINTS;
            int bolt = seed + strike * 131;
            path(a, len, bolt, frame);
            electric(ctx, 0, reach, POINTS, .046F, power, 1, true);
            for (int i = 0; i < forks && reach == POINTS; i++) {
                int at = 3 + i * 4 + (int) (h(bolt, i) * 2);
                path(a, len, bolt, frame);
                double sx = X[at], sy = Y[at], sz = Z[at];
                double k = (.16 + .16 * h(bolt + 7, i)) * Math.min(len, 4) + .15;
                double yaw = h(bolt + 11, i) * Math.PI * 2;
                double ex = sx + Math.cos(yaw) * k + (X[at + 1] - sx) * 1.6;
                double ez = sz + Math.sin(yaw) * k + (Z[at + 1] - sz) * 1.6;
                double ey = sy + (h(bolt + 13, i) - .6) * k * 1.4;
                crackle(sx, sy, sz, ex, ey, ez, 4, k * .16, .03, bolt + i * 29, frame);
                electric(ctx, 0, 4, 4, .015F, power * .6F, 0, false);
            }
            if (t < TRAVEL * .8F) return;
            // 打中的一瞬间亮成一团，后两次放电只剩小点
            float pop = strike == 0 ? 1 : .45F;
            float r = (.2F + .34F * pop) * (.7F + .3F * fade);
            KuvaFxGeometry.discAt(ctx, end.x, end.y, end.z, r, FxPalette.ELEC_CORE, power, .3F,
                    FxPalette.ELEC, power * .55F, FxPalette.ELEC_DARK);
            if (strike > 1) return;
            for (int i = 0; i < 6; i++) {
                double yaw = (i + h(bolt, i + 40)) * Math.PI / 3, rise = h(bolt, i + 50) * 1.5 - .6;
                double out = (.25 + .35 * h(bolt, i + 60)) * (1.15 - fade * .8);
                double dx = Math.cos(yaw) * out, dz = Math.sin(yaw) * out, dy = rise * out;
                KuvaFxGeometry.softLineD(ctx, end.x + dx * .35, end.y + dy * .35, end.z + dz * .35, end.x + dx, end.y + dy, end.z + dz,
                        .035F, FxPalette.ELEC, 0, i % 3 == 0 ? FxPalette.EMBER : FxPalette.ELEC_CORE, power);
            }
        }

        private void path(Vec3d a, double len, int bolt, int frame) {
            crackle(a.x, a.y, a.z, end.x, end.y, end.z, POINTS, .05 + len * .055, .035 + len * .01, bolt, frame);
        }
    }

    /** 触发的那一只：胸口白亮一下，电弧在身上爬，再顺着脚窜进地面。 */
    public static final class Shock extends KuvaFxGeometry.Prim<Shock> {
        private final double half, tall;
        private final int seed = seed();

        public Shock(Vec3d feet, float width, float height) {
            super(feet);
            half = width * .5;
            tall = height;
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3d p) {
            float a = alphaAt(age);
            int frame = seed + (int) (age / 40) * 19;
            float hit = age < 40 ? 1 : age < 170 ? (170 - age) / 130 : age < 260 ? .4F * (260 - age) / 90 : 0;
            if (hit > 0) {
                KuvaFxGeometry.discAt(ctx, p.x, p.y + tall * .6, p.z, (float) (.3 + half) * (.75F + .35F * hit),
                        FxPalette.ELEC_CORE, hit, .28F, FxPalette.ELEC, hit * .5F, FxPalette.ELEC_DARK);
            }
            for (int i = 0; i < 6; i++) {
                float t = age - i * 34;
                if (t < 0) continue;
                int round = (int) (t / 165);
                float left = 1 - (t - round * 165) / 130;
                if (round > 2 || left <= 0) continue;
                int s = seed + i * 53 + round * 211;
                double yaw = h(s, 1) * Math.PI * 2, turn = yaw + (h(s, 2) - .5) * 3.4;
                double r = half * 1.12 + .09;
                double y0 = p.y + tall * (.12 + .8 * h(s, 3)), y1 = p.y + tall * (.12 + .8 * h(s, 4));
                crackle(p.x + Math.cos(yaw) * r, y0, p.z + Math.sin(yaw) * r, p.x + Math.cos(turn) * r, y1,
                        p.z + Math.sin(turn) * r, 7, .1 + half * .3, .05, s, frame);
                // 弦会穿进身体里，把中段往外顶到体表
                double mx = Math.cos((yaw + turn) * .5), mz = Math.sin((yaw + turn) * .5);
                double sag = r * (1 - Math.cos((turn - yaw) * .5));
                for (int j = 1; j < 7; j++) {
                    double push = sag * 4 * j / 7D * (1 - j / 7D);
                    X[j] += mx * push;
                    Z[j] += mz * push;
                }
                electric(ctx, 0, 7, 7, .021F, a * left, .7F, true);
            }
            for (int i = 0; i < 3; i++) {
                float t = age - 45 - i * 40;
                if (t < 0 || t > 210) continue;
                double yaw = (i + h(seed, i + 20)) * Math.PI * 2 / 3;
                double out = half + (.55 + .6 * h(seed, i + 30)) * Math.min(1, t / 60);
                crackle(p.x + Math.cos(yaw) * half * .6, p.y + .25, p.z + Math.sin(yaw) * half * .6,
                        p.x + Math.cos(yaw) * out, p.y + .05, p.z + Math.sin(yaw) * out, 6, .13, .05, seed + i, frame);
                electric(ctx, 0, 6, 6, .019F, a * (1 - t / 210), .15F, false);
            }
        }
    }

    // ==================== 冰 ====================

    /** 冰棱从身上猛地顶出来，停一下，再整根碎掉。 */
    public static final class Frost extends KuvaFxGeometry.Prim<Frost> {
        private final double half, tall;
        private final int seed = seed();

        public Frost(Vec3d feet, float width, float height) {
            super(feet);
            half = width * .5;
            tall = height;
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3d p) {
            float a = alphaAt(age);
            for (int i = 0; i < 13; i++) {
                float t = age - (i % 4) * 16;
                if (t <= 0) continue;
                float grow = FxCurve.OUT_BACK.eval(Math.min(1, t / 110F));
                double yaw = i * 2.399963 + seed, y = tall * (.06 + .84 * (i * .618 % 1));
                double len = (.3 + .38 * h(seed, i)) * (.7 + half) * grow;
                double up = y / tall * 1.1 - .15 + (h(seed, i + 20) - .5) * .5;
                double nx = Math.cos(yaw), nz = Math.sin(yaw), k = 1 / Math.sqrt(1 + up * up);
                double bx = p.x + nx * half * .75, by = p.y + y, bz = p.z + nz * half * .75;
                double tx = bx + nx * k * len, ty = by + up * k * len, tz = bz + nz * k * len;
                double wide = len * .15 + .015;
                double mx = Mth.lerp(.3, bx, tx), my = Mth.lerp(.3, by, ty), mz = Mth.lerp(.3, bz, tz);
                double cx = mx - ctx.cx, cy = my - ctx.cy, cz = mz - ctx.cz;
                double sx = (ty - by) * cz - (tz - bz) * cy, sy = (tz - bz) * cx - (tx - bx) * cz, sz = (tx - bx) * cy - (ty - by) * cx;
                double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
                if (sl < 1.0E-6) continue;
                sx *= wide / sl;
                sy *= wide / sl;
                sz *= wide / sl;
                // 左右两面明暗不同，才像有棱的冰，不像一片光
                facet(ctx, bx, by, bz, mx + sx, my + sy, mz + sz, tx, ty, tz, mx, my, mz, a * .95F, 0xEAFAFF, color);
                facet(ctx, bx, by, bz, mx - sx, my - sy, mz - sz, tx, ty, tz, mx, my, mz, a * .55F, color, 0x4A90C8);
                KuvaFxGeometry.softLineD(ctx, bx, by, bz, tx, ty, tz, .022F, color, a * .3F, 0xFFFFFF, a);
            }
        }

        private static void facet(KuvaFxGeometry.Ctx ctx, double bx, double by, double bz, double wx, double wy, double wz,
                                  double tx, double ty, double tz, double mx, double my, double mz, float a, int lit, int base) {
            ctx.v(bx, by, bz, base, a * .3F);
            ctx.v(wx, wy, wz, base, a * .8F);
            ctx.v(tx, ty, tz, lit, a);
            ctx.v(mx, my, mz, lit, a * .6F);
        }
    }

    // ==================== 火 ====================

    /** 火舌沿着身体往上舔，根部先断，尖上最后熄。 */
    public static final class Tongues extends KuvaFxGeometry.Prim<Tongues> {
        private final double half, tall;
        private final int seed = seed();

        public Tongues(Vec3d feet, float width, float height) {
            super(feet);
            half = width * .5;
            tall = height;
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3d p) {
            float life = Math.min(1, age / lifeMs), a = alphaAt(age);
            for (int i = 0; i < 9; i++) {
                float t = life * 1.35F - (i % 5) * .07F;
                if (t <= 0 || t >= 1) continue;
                double yaw = seed + i * 2.399963, r = half * 1.05 + .06;
                double base = p.y + tall * .5 * h(seed, i), high = tall * (.5 + .4 * h(seed, i + 10));
                float head = FxCurve.easeOutCubic(t), tail = t * t;
                double px = 0, py = 0, pz = 0;
                float pa = 0;
                for (int j = 0; j <= 6; j++) {
                    float f = j / 6F, at = Mth.lerp(f, tail, head);
                    double sway = Math.sin(at * 5 + age * .012 + i * 1.7) * .13 * at;
                    double in = r * (1 - .35 * at);
                    double x = p.x + Math.cos(yaw) * in - Math.sin(yaw) * sway;
                    double z = p.z + Math.sin(yaw) * in + Math.cos(yaw) * sway;
                    double y = base + high * at;
                    float bright = a * Mth.sin(Mth.PI * Math.min(1, f * .8F + .2F)) * (1 - t * .45F);
                    if (j > 0) {
                        float w = (float) (.2 + half * .32) * (1.15F - f) * (1 - t * .4F);
                        KuvaFxGeometry.softLineD(ctx, px, py, pz, x, y, z, w * 1.9F, 0xB8400F, pa * .6F, 0xB8400F, bright * .6F);
                        KuvaFxGeometry.softLineD(ctx, px, py, pz, x, y, z, w, color, pa, color, bright);
                        KuvaFxGeometry.softLineD(ctx, px, py, pz, x, y, z, w * .34F, FxPalette.HEAT_CORE, pa, 0xFFD9A0, bright * .9F);
                    }
                    px = x;
                    py = y;
                    pz = z;
                    pa = bright;
                }
            }
        }
    }

    // ==================== 磁力 ====================

    /** 几道断续的磁环从头顶套下来，过腰的时候收紧。 */
    public static final class Bands extends KuvaFxGeometry.Prim<Bands> {
        private final double half, tall;

        public Bands(Vec3d feet, float width, float height) {
            super(feet);
            half = width * .5;
            tall = height;
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3d p) {
            for (int i = 0; i < 4; i++) {
                float t = (age - i * 80) / (lifeMs - 240F);
                if (t <= 0 || t >= 1) continue;
                double y = p.y + tall * (1.12 - 1.1 * FxCurve.IN_OUT_CUBIC.eval(t));
                double r = half + .42 - .2 * Math.sin(Math.PI * t);
                float a = alpha0 * Math.min(1, t * 7) * Math.min(1, (1 - t) * 4);
                double spin = age * .006 * (i % 2 == 0 ? 1 : -1);
                double x0 = p.x + r, z0 = p.z;
                float a0 = dash(0, spin);
                for (int j = 1; j <= 28; j++) {
                    double yaw = j * Math.PI * 2 / 28;
                    double x1 = p.x + Math.cos(yaw) * r, z1 = p.z + Math.sin(yaw) * r;
                    float a1 = dash(yaw, spin);
                    KuvaFxGeometry.softLineD(ctx, x0, y, z0, x1, y, z1, .2F, color, a * a0 * .55F, color, a * a1 * .55F);
                    KuvaFxGeometry.softLineD(ctx, x0, y, z0, x1, y, z1, .05F, FxPalette.MAG_CORE, a * a0, FxPalette.MAG_CORE, a * a1);
                    x0 = x1;
                    z0 = z1;
                    a0 = a1;
                }
            }
        }

        private static float dash(double yaw, double spin) {
            return Mth.clamp(.55F + .75F * (float) Math.sin(yaw * 3 + spin), .06F, 1);
        }
    }

    // ==================== 毒素 ====================

    /** 毒液贴着身体往下淌，走走停停，头上坠着一滴。 */
    public static final class Runs extends KuvaFxGeometry.Prim<Runs> {
        private final double half, tall;
        private final int seed = seed();

        public Runs(Vec3d feet, float width, float height) {
            super(feet);
            half = width * .5;
            tall = height;
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3d p) {
            for (int i = 0; i < 9; i++) {
                float t = (age - (i % 4) * 55) / (lifeMs - 165F);
                if (t <= 0 || t >= 1) continue;
                double yaw = seed + i * 2.399963, r = half * 1.12 + .05;
                double x = p.x + Math.cos(yaw) * r, z = p.z + Math.sin(yaw) * r;
                double top = p.y + tall * (.62 + .3 * h(seed, i));
                double len = tall * (.34 + .24 * h(seed, i + 10));
                float slide = Mth.clamp(t * 1.25F + .06F * Mth.sin(t * 19 + i), 0, 1);
                double tip = top - len * slide, tail = Math.min(top, tip + len * .62);
                float a = alpha0 * Math.min(1, t * 9) * Math.min(1, (1 - t) * 3);
                float w = (float) (.05 + half * .1);
                KuvaFxGeometry.softLineD(ctx, x, tail, z, x, tip, z, w * 2.4F, color, 0, color, a * .32F);
                KuvaFxGeometry.softLineD(ctx, x, tail, z, x, tip, z, w * .75F, color, a * .1F, 0xB4F06A, a * .8F);
                KuvaFxGeometry.softLineD(ctx, x, tip + w * .9, z, x, tip - w * .5, z, w * 1.7F, 0xD2FF8C, a * .85F, color, a * .6F);
            }
        }
    }

    // ==================== 辐射 ====================

    /** 三条斜轨道各跑一个亮点，越转越快，最后往里一缩炸开。 */
    public static final class Orbits extends KuvaFxGeometry.Prim<Orbits> {
        private final double radius;
        private final double turn = Math.random() * Math.PI;

        public Orbits(Vec3d center, float radius) {
            super(center);
            this.radius = radius;
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3d p) {
            float t = Math.min(1, age / lifeMs);
            float open = FxCurve.easeOutCubic(Math.min(1, age / 110F));
            float shut = Mth.clamp((t - .72F) / .28F, 0, 1);
            double r = radius * open * (1 - .75 * shut * shut);
            float a = alpha0 * (1 - shut * shut);
            for (int i = 0; i < 3; i++) {
                double az = turn + i * Math.PI / 3, cos = Math.cos(az), sin = Math.sin(az);
                double head = age * (.011 + .009 * t) + i * 2.1;
                double px = 0, py = 0, pz = 0;
                float pa = 0;
                for (int j = 0; j <= 26; j++) {
                    double s = head - j * Math.PI * 2 / 26;
                    double flat = Math.cos(s) * r, up = Math.sin(s) * r * .82, side = Math.sin(s) * r * .57;
                    double x = p.x + cos * flat - sin * side, y = p.y + up, z = p.z + sin * flat + cos * side;
                    float k = 1 - j / 26F, bright = a * (.12F + .88F * k * k * k);
                    if (j > 0) {
                        KuvaFxGeometry.softLineD(ctx, px, py, pz, x, y, z, .13F, color, pa * .5F, color, bright * .5F);
                        KuvaFxGeometry.softLineD(ctx, px, py, pz, x, y, z, .035F, 0xFBFFD8, pa, color, bright);
                    } else {
                        KuvaFxGeometry.discAt(ctx, x, y, z, .16F, 0xFFFFFF, a, .35F, color, a * .6F, color);
                    }
                    px = x;
                    py = y;
                    pz = z;
                    pa = bright;
                }
            }
            float core = Math.max(0, 1 - age / 150F) + shut * (1 - shut) * 3;
            if (core > .01F) {
                KuvaFxGeometry.discAt(ctx, p.x, p.y, p.z, (float) radius * .75F, 0xFBFFD8, Math.min(1, core), .3F,
                        color, core * .45F, 0x9AA040);
            }
        }
    }

    // ==================== 穿刺 ====================

    /** 一根细长的钢线扎穿过去：入口一圈小涟漪，出口撒一把碎光。 */
    public static final class Lance extends KuvaFxGeometry.Prim<Lance> {
        private final Vec3d dir;
        private final double half;
        private final int seed = seed();

        public Lance(Vec3d center, Vec3d dir, float width) {
            super(center);
            this.dir = dir;
            half = width * .5;
        }

        @Override
        void draw(KuvaFxGeometry.Ctx ctx, float age, Vec3d p) {
            float head = FxCurve.easeOutCubic(Math.min(1, age / 70F)), tail = FxCurve.clamp01((age - 50) / (lifeMs - 50F));
            double from = -1.5 - half, span = 3.4 + half * 2;
            double a = from + span * tail * tail, b = from + span * head;
            float glow = alpha0 * (1 - tail * .55F);
            double px = 0, pz = 0;
            for (int i = 0; i <= 6 && b > a; i++) {
                double at = Mth.lerp(i / 6.0, a, b), x = p.x + dir.x * at, z = p.z + dir.z * at;
                if (i > 0) {
                    float w = .05F + .12F * Mth.sin(Mth.PI * (i - .5F) / 6);
                    KuvaFxGeometry.softLineD(ctx, px, p.y, pz, x, p.y, z, w * 2.2F, color, glow * .5F, color, glow * .5F);
                    KuvaFxGeometry.softLineD(ctx, px, p.y, pz, x, p.y, z, w * .6F, 0xFFFFFF, glow, 0xFFFFFF, glow);
                }
                px = x;
                pz = z;
            }
            float t = (age - 25) / 190F;
            if (t <= 0 || t >= 1) return;
            double r = .08 + .5 * FxCurve.easeOutCubic(t), at = -half - .08;
            double ox = p.x + dir.x * at, oz = p.z + dir.z * at;
            double x0 = ox - dir.z * r, y0 = p.y, z0 = oz + dir.x * r;
            for (int i = 1; i <= 20; i++) {
                double yaw = i * Math.PI / 10;
                double x1 = ox - dir.z * Math.cos(yaw) * r, y1 = p.y + Math.sin(yaw) * r, z1 = oz + dir.x * Math.cos(yaw) * r;
                KuvaFxGeometry.softLineD(ctx, x0, y0, z0, x1, y1, z1, .07F * (1.2F - t), color, 1 - t, color, 1 - t);
                x0 = x1;
                y0 = y1;
                z0 = z1;
            }
            for (int i = 0; i < 7; i++) {
                double side = (h(seed, i) - .5) * .9, up = (h(seed, i + 9) - .35) * .9;
                double far = half + (.5 + .7 * h(seed, i + 18)) * FxCurve.easeOutCubic(t), near = half + (far - half) * t;
                KuvaFxGeometry.softLineD(ctx, p.x + (dir.x - dir.z * side) * near, p.y + up * near, p.z + (dir.z + dir.x * side) * near,
                        p.x + (dir.x - dir.z * side) * far, p.y + up * far - .12 * t * t, p.z + (dir.z + dir.x * side) * far,
                        .05F, color, 0, 0xFFFFFF, 1 - t);
            }
        }
    }
}
