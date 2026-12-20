package pers.roinflam.kuvalich.client.fx;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry.Ctx;

import java.util.function.Supplier;

final class NukorBeam extends KuvaFxGeometry.Prim<NukorBeam> {
    private static final double TAU = 2 * Math.PI;
    private static final int MAX_STEPS = 60;
    // 微波环沿束身往前推的速度（格/秒）和间距，主束和连锁共用，看起来是同一股能量在传。
    private static final double PULSE_SPEED = 13.0, PULSE_GAP = 1.15;
    private static final int RING_SIDES = 12;
    final Entity source;
    final int branch;
    private final boolean minimal;
    private final double phase;
    private Vec3 end;
    private Vec3 lag = Vec3.ZERO;
    private float heat;

    NukorBeam(Entity source, int branch, Vec3 start, Vec3 end, Supplier<Vec3> muzzle, float heat, boolean minimal) {
        super(start);
        this.source = source;
        this.branch = branch;
        this.end = end;
        this.heat = heat;
        this.minimal = minimal;
        this.phase = branch == 0 ? 0 : (branch * 2.399963) % TAU;
        this.anchor = muzzle;
    }

    void redirect(Vec3 start, Vec3 target, Supplier<Vec3> muzzle, float heat, long now) {
        // 只保留转向的横向余量，射程变化不会把束身拽到目标后方。
        Vec3 axis = target.subtract(start).normalize();
        Vec3 offset = end.subtract(pos).subtract(target.subtract(start));
        Vec3 side = offset.subtract(axis.scale(offset.dot(axis)));
        double limit = Math.min(branch == 0 ? .38 : .16, start.distanceTo(target) * .064);
        lag = side.scale(Math.min(.32, limit / Math.max(.001, side.length())));
        pos = start;
        end = target;
        anchor = muzzle;
        this.heat = heat;
        startMs = now;
    }

    private static final Section[] PATH = new Section[MAX_STEPS + 1];
    private static Vec3 side, normal;
    private static int count;
    private static float alphaNow;

    static {
        for (int i = 0; i < PATH.length; i++) PATH[i] = new Section();
    }

    /** 两遍绘制共用同一条路径，每帧只算一次。 */
    private boolean sample(Ctx ctx, float age, Vec3 start) {
        boolean fork = branch != 0;
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        if (length < .12 || length > (fork ? 13 : 35)) return false;
        Vec3 view = start.subtract(ctx.cx, ctx.cy, ctx.cz);
        side = axis.cross(view).normalize();
        if (side.lengthSqr() < .5) side = ctx.left;
        normal = side.cross(axis).normalize();
        float width = fork ? .062F : .118F + heat * .036F;
        int steps = minimal ? 10 : Mth.clamp((int) Math.ceil(length * 3.6), 20, fork ? 36 : MAX_STEPS);
        double turns = Mth.clamp(length * .18, 1.12, 3.1);
        double time = ctx.now * .001;
        double drift = Math.exp(-age / 56.0);
        double edgeOn = Mth.clamp(view.cross(axis).length() / (length * length), .10, 1);
        double bend = Math.min(length * .021, fork ? .084 : .124) * (.32 + .68 * edgeOn);
        // 连锁每 55 毫秒轻轻换一次折点，显得不稳；主束保持平滑的波。
        int crackle = (int) (ctx.now / 55L);
        alphaNow = alphaAt(age);

        for (int i = 0; i <= steps; i++) {
            Section b = PATH[i];
            double t = (double) i / steps;
            double envelope = 4 * t * (1 - t);
            double wave = TAU * (t * turns - time * 2.3) + phase;
            double carrier = TAU * (t * turns * .64 - time * 1.31) - phase;
            double ripple = Math.sin(carrier) + .36 * Math.sin(wave);
            double u = bend * envelope * ripple;
            double v = bend * envelope * .54 * Math.cos(carrier);
            if (fork && i % 3 == 0 && i != 0 && i != steps) {
                double jag = Math.min(.16, length * .014) * envelope;
                u += (hash(crackle, i * 2 + branch) - .5) * jag;
                v += (hash(crackle, i * 2 + 1 + branch) - .5) * jag;
            }
            double trail = drift * envelope;
            b.x = start.x + t * axis.x + u * side.x + v * normal.x + lag.x * trail;
            b.y = start.y + t * axis.y + u * side.y + v * normal.y + lag.y * trail;
            b.z = start.z + t * axis.z + u * side.z + v * normal.z + lag.z * trail;

            double dx = b.x - ctx.cx, dy = b.y - ctx.cy, dz = b.z - ctx.cz;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            float near = (float) Mth.clamp(.12 + .25 * distance, .16, 1);
            float pulse = .5F + .5F * (float) Math.cos(wave);
            pulse *= pulse * pulse;
            float shimmer = .5F + .5F * (float) Math.sin(2.37 * wave + carrier);
            float w = width * near * (float) Math.min(1, length * .95) * (.77F + .30F * (float) envelope);
            b.t = (float) t;
            b.width = w;
            b.pulse = pulse;
            b.size = w * (.85F + .52F * pulse + .14F * shimmer);
            b.bright = alphaNow * (.83F + .14F * pulse + .03F * shimmer);
            b.tint = FxCurve.lerpColor(0xD2050F, 0xFF2419, pulse);
            b.thread = (float) (w * envelope * (.83 * Math.sin(wave * .82) + .31 * Math.cos(carrier)));
        }
        count = steps;
        return true;
    }

    @Override
    void draw(Ctx ctx, float age, Vec3 start) {
        if (!sample(ctx, age, start)) return;
        for (int i = 1; i <= count; i++) {
            Section a = PATH[i - 1], b = PATH[i];
            if (!minimal) {
                strip(ctx, side, a, b, 0, 2.12F, 0x69000A, .70F);
                strip(ctx, side, a, b, 1, .22F, 0xEF0816, .86F);
                strip(ctx, side, a, b, -.76F, .15F, 0xD30414, .77F);
            }
            strip(ctx, side, a, b, 0, 1.03F, 0xA8000D, 1F);
            strip(ctx, side, a, b, 0, .34F, 0, 1F);
        }
    }

    /** 加法那一遍：外晕、亮芯、往前推的微波环和枪口光团。深红束身另由 {@link #draw} 画。 */
    void glow(Ctx ctx, float age, Vec3 start, boolean additive) {
        if (!sample(ctx, age, start)) return;
        boolean fork = branch != 0;
        float a0 = alphaNow;
        if (a0 < .01F) return;
        for (int i = 1; i <= count; i++) {
            Section a = PATH[i - 1], b = PATH[i];
            if (additive && !minimal) {
                // 外晕压得很低，浅色地面上也只留一层红光，不会发粉。
                lineAB(ctx, a, b, a.width * 5.2F, b.width * 5.2F, 0xFF1020, .16F * a0 * (.7F + .3F * a.pulse));
            }
            float hot = (fork ? .55F : .72F) * a0;
            lineAB(ctx, a, b, a.width * (.30F + .22F * a.pulse), b.width * (.30F + .22F * b.pulse),
                    0xFFB4A0, hot * (.55F + .45F * a.pulse));
        }
        if (minimal) return;
        Section first = PATH[0], last = PATH[count];
        double length = Math.sqrt(sq(last.x - first.x) + sq(last.y - first.y) + sq(last.z - first.z));
        Vec3 axis = new Vec3(last.x - first.x, last.y - first.y, last.z - first.z).scale(1 / Math.max(.001, length));
        Vec3 ru = side, rv = axis.cross(side).normalize();
        double travel = (ctx.now * .001 * PULSE_SPEED) % PULSE_GAP;
        int rings = Math.min(24, (int) (length / PULSE_GAP) + 1);
        for (int k = 0; k < rings; k++) {
            double d = travel + k * PULSE_GAP;
            if (d >= length) break;
            float t = (float) (d / length);
            Section at = at(t);
            // 越往前越松散：出口处紧贴束身，靠近目标时稍微张开、变淡。
            float r = at.width * (fork ? 1.5F : 1.9F) * (1 + .55F * t);
            float fade = Math.min(1, (float) d * 2.2F) * (1 - t * .55F);
            // 开火后热度爬升，环跟着变亮，对应伤害从三成涨到满。
            float power = a0 * fade * (.4F + .6F * heat) * (fork ? .55F : .85F);
            ring(ctx, at, ru, rv, r, r * .6F, 0xFF3A2A, power);
            if (!fork) ring(ctx, at, ru, rv, r * .55F, r * .3F, 0xFFC0A8, power * .6F);
        }
        if (!fork) {
            // 枪口的光团随热度变大。
            float m = PATH[0].width * (2.8F + heat * 1.6F);
            KuvaFxGeometry.discAt(ctx, first.x, first.y, first.z, m, 0xFFE2D6, a0 * .85F, .4F, 0xFF2A2A, a0 * .5F, FxPalette.KUVA_DEEP);
        }
    }

    private static Section at(float t) {
        float f = t * count;
        int i = Math.min(count - 1, (int) f);
        Section a = PATH[i], b = PATH[i + 1], o = TMP;
        float k = f - i;
        o.x = Mth.lerp(k, a.x, b.x);
        o.y = Mth.lerp(k, a.y, b.y);
        o.z = Mth.lerp(k, a.z, b.z);
        o.width = Mth.lerp(k, a.width, b.width);
        return o;
    }

    private static final Section TMP = new Section();

    private static void ring(Ctx ctx, Section c, Vec3 u, Vec3 v, float r, float th, int rgb, float alpha) {
        double ri = r - th * .5, ro = r + th * .5;
        for (int i = 0; i < RING_SIDES; i++) {
            double a0 = TAU * i / RING_SIDES, a1 = TAU * (i + 1) / RING_SIDES;
            double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
            double x0 = u.x * c0 + v.x * s0, y0 = u.y * c0 + v.y * s0, z0 = u.z * c0 + v.z * s0;
            double x1 = u.x * c1 + v.x * s1, y1 = u.y * c1 + v.y * s1, z1 = u.z * c1 + v.z * s1;
            ctx.v(c.x + x0 * ri, c.y + y0 * ri, c.z + z0 * ri, rgb, 0);
            ctx.v(c.x + x1 * ri, c.y + y1 * ri, c.z + z1 * ri, rgb, 0);
            ctx.v(c.x + x1 * r, c.y + y1 * r, c.z + z1 * r, rgb, alpha);
            ctx.v(c.x + x0 * r, c.y + y0 * r, c.z + z0 * r, rgb, alpha);
            ctx.v(c.x + x0 * r, c.y + y0 * r, c.z + z0 * r, rgb, alpha);
            ctx.v(c.x + x1 * r, c.y + y1 * r, c.z + z1 * r, rgb, alpha);
            ctx.v(c.x + x1 * ro, c.y + y1 * ro, c.z + z1 * ro, rgb, 0);
            ctx.v(c.x + x0 * ro, c.y + y0 * ro, c.z + z0 * ro, rgb, 0);
        }
    }

    private static void lineAB(Ctx ctx, Section a, Section b, float wa, float wb, int rgb, float alpha) {
        double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        double mx = (a.x + b.x) * .5 - ctx.cx, my = (a.y + b.y) * .5 - ctx.cy, mz = (a.z + b.z) * .5 - ctx.cz;
        double sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx;
        double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (sl < 1e-9) return;
        double ka = wa * .5 / sl, kb = wb * .5 / sl;
        ctx.v(a.x - sx * ka, a.y - sy * ka, a.z - sz * ka, rgb, 0);
        ctx.v(b.x - sx * kb, b.y - sy * kb, b.z - sz * kb, rgb, 0);
        ctx.v(b.x, b.y, b.z, rgb, alpha);
        ctx.v(a.x, a.y, a.z, rgb, alpha);
        ctx.v(a.x, a.y, a.z, rgb, alpha);
        ctx.v(b.x, b.y, b.z, rgb, alpha);
        ctx.v(b.x + sx * kb, b.y + sy * kb, b.z + sz * kb, rgb, 0);
        ctx.v(a.x + sx * ka, a.y + sy * ka, a.z + sz * ka, rgb, 0);
    }

    private static double sq(double v) {
        return v * v;
    }

    private static float hash(int a, int b) {
        int h = a * 0x9E3779B1 ^ b * 0x85EBCA77;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static final class Section {
        double x, y, z;
        float t, width, pulse, size, bright, thread;
        int tint;

        void point(Ctx ctx, Vec3 side, float distance, int rgb, float opacity) {
            ctx.v(x + side.x * distance, y + side.y * distance, z + side.z * distance,
                    rgb == 0 ? tint : rgb, opacity * bright);
        }
    }

    private static void strip(Ctx ctx, Vec3 side, Section a, Section b, float shift, float radius, int color, float opacity) {
        float u = a.thread * shift, v = b.thread * shift;
        a.point(ctx, side, u - a.size * radius, color, 0);
        b.point(ctx, side, v - b.size * radius, color, 0);
        b.point(ctx, side, v, color, opacity);
        a.point(ctx, side, u, color, opacity);
        a.point(ctx, side, u, color, opacity);
        b.point(ctx, side, v, color, opacity);
        b.point(ctx, side, v + b.size * radius, color, 0);
        a.point(ctx, side, u + a.size * radius, color, 0);
    }
}
