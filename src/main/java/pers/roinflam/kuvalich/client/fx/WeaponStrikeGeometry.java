package pers.roinflam.kuvalich.client.fx;

import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry.Ctx;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry.Prim;

public final class WeaponStrikeGeometry {
    private WeaponStrikeGeometry() {
    }

    public static Prim<?> sweep(Vec3d hit, Vec3d along, Vec3d across, Vec3d forward, float span,
                                float bend, float depth, float width, int hot, boolean thrust) {
        return new Sweep(hit, along, across, forward, span, bend, depth, width, hot, thrust);
    }

    public static Prim<?> crystal(Vec3d center, Vec3d side, Vec3d forward, float radius,
                                  float height, float scale, int hot, boolean shatter) {
        return new Crystal(center, side, forward, radius, height, scale, hot, shatter);
    }

    public static Prim<?> wake(Vec3d start, Vec3d forward, float length, float width, int hot, boolean acid) {
        return new Wake(start, forward, length, width, hot, acid);
    }

    // 冲刺穿过尚未消散的刃光时，近裁面前先淡掉最靠近镜头的一段。
    private static double depth(Ctx ctx, double x, double y, double z) {
        return (x - ctx.cx) * ctx.look.x + (y - ctx.cy) * ctx.look.y + (z - ctx.cz) * ctx.look.z;
    }

    private static float nearFade(double depth) {
        return FxCurve.clamp01((float) ((depth - 0.085) * 3.4));
    }

    /** 相邻两截共用顶点。每个截面的前三项是位置，后三项是横向的一个单位。 */
    private abstract static class Strip<S extends Strip<S>> extends Prim<S> {
        final double[] a = new double[6], b = new double[6];
        final int hot;

        Strip(Vec3d p, int hot) {
            super(p);
            this.hot = hot;
        }

        static float visibility(Ctx ctx, double[] p) {
            double d = depth(ctx, p[0], p[1], p[2]);
            double dw = p[3] * ctx.look.x + p[4] * ctx.look.y + p[5] * ctx.look.z;
            return nearFade(d - 1.30 * Math.abs(dw));
        }

        static void band(Ctx ctx, double[] p, double[] q, float ap, float aq,
                         double first, int ca, float wa, double last, int cb, float wb) {
            vertex(ctx, p, first, ca, ap * wa);
            vertex(ctx, q, first, ca, aq * wa);
            vertex(ctx, q, last, cb, aq * wb);
            vertex(ctx, p, last, cb, ap * wb);
        }

        static void vertex(Ctx ctx, double[] p, double d, int c, float alpha) {
            ctx.v(p[0] + d * p[3], p[1] + d * p[4], p[2] + d * p[5], c, alpha);
        }
    }

    private static final class Sweep extends Strip<Sweep> {
        final Vec3d tangent, normal, forward;
        final float bend, depth, width;
        final boolean thrust;

        Sweep(Vec3d p, Vec3d along, Vec3d across, Vec3d forward, float span, float bend, float depth,
              float width, int hot, boolean thrust) {
            super(p, hot);
            this.tangent = along.scale(span * 0.5);
            this.normal = across;
            this.forward = forward;
            this.bend = bend;
            this.depth = depth;
            this.width = width;
            this.thrust = thrust;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3d p) {
            float t = age / lifeMs, strength = alphaAt(age);
            if (strength < 0.005F) return;
            // 命中帧保留从持握侧切入的部分。之后锋尖先过，尾部再追上并变细。
            double head = 0.19 + 0.81 * FxCurve.easeOutCubic(FxCurve.clamp01(t * (thrust ? 4.8F : 3.2F)));
            double tail = -1 + 1.72 * t * t;
            int hue = colorAt(age);
            double[] prev = a, next = b;
            float last = 0, previousVisibility = 0;
            int n = thrust ? 8 : 16;
            for (int i = 0; i <= n; i++) {
                double u = (double) i / n;
                double q = tail + (head - tail) * u;
                double bow = bend * q * q;
                double reach = depth * (thrust ? q * (0.68 - 0.32 * q) : -q * q * (q < 0 ? 1 : 0.43));
                next[0] = p.x + tangent.x * q + normal.x * bow + forward.x * reach;
                next[1] = p.y + tangent.y * q + normal.y * bow;
                next[2] = p.z + tangent.z * q + normal.z * bow + forward.z * reach;
                float taper = (float) Math.sqrt(4 * u * (1 - u));
                double w = width * taper * (1 - 0.60 * t);
                // 刃背向握柄方向内收，正面看见刃线，侧面看见整块半透明的扫掠面。
                double back = (thrust ? 0.36 : 1.05) * w;
                next[3] = normal.x * w + forward.x * back;
                next[4] = normal.y * w;
                next[5] = normal.z * w + forward.z * back;
                float visibility = visibility(ctx, next);
                float light = strength * taper * visibility;
                if (previousVisibility > 0 && visibility > 0) {
                    band(ctx, prev, next, last, light, -1.30, hue, 0, -0.34, hue, 0.16F);
                    band(ctx, prev, next, last, light, -0.34, hue, 0.16F, -0.13, hue, 0.54F);
                    band(ctx, prev, next, last, light, -0.13, hue, 0.54F, 0, hot, 0.99F);
                    band(ctx, prev, next, last, light, 0, hot, 0.99F, 0.14, hot, 0.68F);
                    band(ctx, prev, next, last, light, 0.14, hot, 0.68F, 0.44, hue, 0);
                    band(ctx, prev, next, last, light, -0.79, hue, 0, -0.70, hot, 0.39F);
                }
                last = light;
                previousVisibility = visibility;
                double[] swap = prev;
                prev = next;
                next = swap;
            }
        }
    }

    private static final class Crystal extends Prim<Crystal> {
        private static final int SIDES = 8;
        final Vec3d[] rim = new Vec3d[SIDES];
        final float radius, height, scale;
        final int hot;
        final boolean shatter;

        Crystal(Vec3d p, Vec3d side, Vec3d forward, float radius, float height, float scale, int hot, boolean shatter) {
            super(p);
            this.radius = radius;
            this.height = height;
            this.scale = scale;
            this.hot = hot;
            this.shatter = shatter;
            for (int i = 0; i < SIDES; i++) {
                double theta = i * Math.PI * 2 / SIDES + 0.16;
                rim[i] = side.scale(Math.cos(theta)).add(forward.scale(Math.sin(theta)));
            }
        }

        @Override
        void draw(Ctx ctx, float age, Vec3d p) {
            float t = age / lifeMs, alpha = alphaAt(age);
            if (alpha < 0.005F) return;
            int hue = colorAt(age);
            // 两击共用相同断面，第二击才让上下两排分别翻转、抛出和下落。
            for (int i = 0; i < SIDES * 2; i++) {
                int k = i % SIDES;
                Vec3d l = rim[k], r = rim[(k + 1) % SIDES];
                int sign = i < SIDES ? 1 : -1;
                float seed = ((i * 7) % 13) / 12F;
                float motion = FxCurve.clamp01(t - seed * 0.08F);
                float split = shatter ? FxCurve.easeOutCubic(motion) : 0;
                float grow = shatter ? 1 : 0.12F + 0.88F * FxCurve.easeOutCubic(FxCurve.clamp01(motion * 3.4F));
                double dx = (l.x + r.x) * 0.5, dz = (l.z + r.z) * 0.5;
                double distance = split * scale * (0.50 + seed * 1.03);
                double lift = split * (0.38 + 0.80 * seed) - (shatter ? 1.54 * motion * motion : 0);
                double x = p.x + dx * (radius + distance);
                double y = p.y + lift * scale;
                double z = p.z + dz * (radius + distance);
                double w = radius * (0.50 - 0.30 * split);
                double wx = (r.x - l.x) * w, wz = (r.z - l.z) * w;
                double wy = ((k & 1) == 0 ? 1 : -1) * height * 0.13;
                double angle = split * (2.8 + seed * 3.0);
                double h = sign * height * (0.66 + seed * 0.37) * grow * (1.0 - split * 0.55);
                double skew = h * Math.sin(angle);
                double px = x + dx * (radius * 0.15 + skew);
                double py = y + Math.cos(angle) * h;
                double pz = z + dz * (radius * 0.15 + skew);
                double edgeDepth = depth(ctx, x, y, z) - Math.abs(wx * ctx.look.x + wy * ctx.look.y + wz * ctx.look.z);
                float visible = nearFade(Math.min(edgeDepth, depth(ctx, px, py, pz)));
                if (visible <= 0) continue;
                float shine = alpha * visible * (0.48F + 0.52F * FxCurve.fadeOut(Math.abs(motion - 0.32F * seed) * 4));
                ctx.v(x - wx, y - wy, z - wz, hue, shine * 0.22F);
                ctx.v(x + wx, y + wy, z + wz, hue, shine * 0.43F);
                ctx.v(px, py, pz, hot, shine * 0.10F);
                ctx.v(px, py, pz, hot, shine * 0.10F);
                ctx.v(x - wx, y - wy, z - wz, hot, shine);
                ctx.v(x - wx * 0.75, y - wy * 0.75, z - wz * 0.75, hue, shine * 0.45F);
                ctx.v(px + wx * 0.08, py, pz + wz * 0.08, hue, shine * 0.30F);
                ctx.v(px, py, pz, hot, shine);
            }
        }
    }

    private static final class Wake extends Strip<Wake> {
        final Vec3d forward;
        final float length, width;
        final boolean acid;

        Wake(Vec3d p, Vec3d forward, float length, float width, int hot, boolean acid) {
            super(p, hot);
            this.forward = forward;
            this.length = length;
            this.width = width;
            this.acid = acid;
        }

        @Override
        void draw(Ctx ctx, float age, Vec3d p) {
            float t = age / lifeMs, alpha = alphaAt(age);
            if (alpha < 0.005F) return;
            double front = 0.05 + 0.95 * FxCurve.easeOutCubic(FxCurve.clamp01(t * (acid ? 2.35F : 3.2F)));
            int hue = colorAt(age);
            double[] prev = a, next = b;
            float last = 0, previousVisibility = 0;
            for (int i = 0; i <= 14; i++) {
                double u = i / 14.0;
                double d = length * u * front;
                double wave = acid ? Math.sin(22 * u) : 0;
                double w = width * Math.sqrt(4 * u * (1 - u)) * (1 + wave * 0.17);
                double crest = Math.max(0, 1 - Math.abs(u - 0.85) * 5.2) * (1 - front * front);
                next[0] = p.x + forward.x * d + forward.z * wave * 0.06;
                next[1] = p.y + (acid ? 0.44 : 0.26) * crest;
                next[2] = p.z + forward.z * d - forward.x * wave * 0.06;
                next[3] = forward.z * w;
                next[4] = -crest * 0.11;
                next[5] = -forward.x * w;
                float visibility = visibility(ctx, next);
                float light = alpha * (float) (0.64 + crest * 0.72) * visibility;
                if (previousVisibility > 0 && visibility > 0) {
                    band(ctx, prev, next, last, light, -1, hue, 0, -0.68, hot, 0.77F);
                    band(ctx, prev, next, last, light, -0.68, hot, 0.77F, -0.50, hue, 0.22F);
                    band(ctx, prev, next, last, light, -0.50, hue, 0.22F, 0, hue, acid ? 0.47F : 0.95F);
                    band(ctx, prev, next, last, light, 0, hue, acid ? 0.47F : 0.95F, 0.60, hue, 0.17F);
                    band(ctx, prev, next, last, light, 0.60, hue, 0.17F, 0.77, hot, 0.92F);
                    band(ctx, prev, next, last, light, 0.77, hot, 0.92F, 1, hue, 0);
                }
                last = light;
                previousVisibility = visibility;
                double[] swap = prev;
                prev = next;
                next = swap;
            }
        }
    }
}
