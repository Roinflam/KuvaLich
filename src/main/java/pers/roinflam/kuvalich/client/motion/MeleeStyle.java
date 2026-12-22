package pers.roinflam.kuvalich.client.motion;

import pers.roinflam.kuvalich.client.motion.MeleeMove.Pose;
import com.github.bsideup.jabel.Desugar;

enum MeleeStyle {
    SWORD(draw(k(3, -6.5, 2, -60, 0, -330, 0),
            3, k(-2, 2.5, -2.2, -34, 0, -150, 0), 5.4F, k(.6, .7, 0, 6, 0, 9, 0), 7.5F)),
    RAPIER(draw(k(2, -6.5, 2, -120, 0, -20, 0),
            2.5F, k(-3, 3, -6, -72, 18, 0, 0), 4.5F, k(0, 1, 0, 10, 0, -4, 0), 6.5F)),
    GREATSWORD(draw(k(3, -7, 2, -140, 0, -40, 0),
            5, k(-3, 2, -1.5, -50, 10, 30, 0), 8, k(.5, -1, 0, 6, 0, -4, 0), 10)),
    CURVED_GREATSWORD(draw(k(10, -11, -1, -16, 0, -92, -32),
            4.35F, k(2.1, -2.2, -.7, -9, 0, -38, -12), 7.6F, k(-.52, .3, 0, 1, 0, 4, 5), 10)),
    POLEARM(draw(k(-6, -8, 0, -40, 0, 170, 0),
            4, k(-6, 2.5, -3, -30, 0, 78, 0), 7.2F, k(-1, 1, -1, -5, 0, -8, 0), 9.5F)),
    HAMMER(draw(k(2, -7, 0, -150, 0, 10, 0),
            5, k(-3, -1.5, -3, -95, 6, 6, 0), 8, k(0, 1.2, 0, 6, 0, -2, 0), 10)),
    SCYTHE(draw(k(-8, -8, 0, -60, 0, 120, 0),
            4, k(-6, 2, -2.2, -40, 8, 60, 0), 7, k(-.5, .8, -.5, -4, 0, -8, 0), 9)),
    LOW_SCYTHE(draw(k(2, -9, 1.2, -37, 12, 28, 33),
            4, k(1.4, -2, -1.7, -16, 5, 8, 12), 7, k(-.2, .43, -.5, 2, -1, -3, -2), 9)),
    SAW(draw(k(2, -8, 2, -70, 0, -30, 0),
            4, k(-1, .5, -1.5, -25, 0, 8, 10), 6.5F, k(0, .4, 0, 4, 0, -2, 0), 8));

    final Path draw;
    final Pose stow;

    MeleeStyle(Draw draw) {
        this.stow = draw.stow;
        this.draw = draw.path;
    }

    static Pose k(double x, double y, double z, double pitch, double yaw, double roll, double twist) {
        return k(x, y, z, pitch, yaw, roll, twist, 0);
    }

    static Pose k(double x, double y, double z, double pitch, double yaw, double roll, double twist, double slide) {
        return new Pose((float) x, (float) y, (float) z, (float) pitch, (float) yaw, (float) roll, (float) twist, (float) slide);
    }

    private @Desugar record Draw(Pose stow, Path path) {}

    private static Draw draw(Pose stow, float mid, Pose rise, float late, Pose settle, float end) {
        return new Draw(stow, new Path(new float[]{mid, late, end}, new Pose[]{rise, settle, Pose.NEUTRAL}));
    }

    /** 命中那一下给镜头的角度（度）和顿帧 tick。只有打中东西才顿帧。 */
    @Desugar record Kick(float pitch, float yaw, float roll, float stop) {
        static final Kick NONE = new Kick(0, 0, 0, 0);
    }

    /** 镜头随挥动方向带过去的角度（度），sink 是命中时视点下沉的量，surge 是身体跟着往前送的量（像素）。 */
    @Desugar record Lean(float pitch, float yaw, float roll, float sink, float surge) {
        static final Lean NONE = new Lean(0, 0, 0, 0, 0);
    }

    enum Link { THRUST, POLE_THRUST, HEAVY_THRUST, ARC, HEAVY_ARC, SWEEP, HEAVY_SWEEP, BITE, LAST_BITE }

    @Desugar record Wind(float first, Pose start, float second, Pose rise) {}

    static final class Stroke {
        // 转角比握点晚半拍发力、收得更快，看上去是手腕把刀甩过去的。
        private static final float WHIP = 1.3F;
        private static final float SAG = .05F;
        private static final float RECOIL = .2F;
        private static final float OVERSWING = .25F;
        // 抡到头时手上还剩的速度，收势接着它往外多带一点再折回来，中间不停。
        private static final float COAST = .6F;

        final Pose lift, meet, past, guard;
        final float antic, strike, follow, recover, relax;
        final float hit, drift, settle, cancel;
        final float heft, drag;
        final boolean grinds, sweep;
        private final boolean arc;
        final Kick kick;
        final Lean lean;
        private final float power, carry, whip;
        private final Path approach, withdraw, finish, home;
        private final float[] leave, through, arrive;

        Stroke(Link link, float antic, float strike, float follow, float recover, float relax,
               float heft, float drag, Wind wind, Pose lift, Pose meet, Pose past, Pose guard,
               Kick kick, Lean lean, Path finish) {
            this.approach = new Path(new float[]{wind.first, wind.second, 1}, new Pose[]{wind.start, wind.rise, lift});
            // 长柄先抽回，再换侧接下一段。
            this.withdraw = link == Link.POLE_THRUST
                    ? new Path(new float[]{.39F, 1}, new Pose[]{lift.mix(guard, .18F), guard}) : null;
            this.finish = finish;
            this.sweep = link == Link.SWEEP || link == Link.HEAVY_SWEEP;
            this.home = sweep ? new Path(new float[]{recover, recover + finish.at[0] * relax, recover + finish.at[1] * relax,
                    recover + relax}, new Pose[]{guard, finish.key(0), finish.key(1), Pose.NEUTRAL}) : null;
            this.antic = antic;
            this.strike = strike;
            this.follow = follow;
            this.recover = recover;
            this.relax = relax;
            this.hit = antic + strike;
            this.drift = hit + follow;
            this.settle = drift + recover;
            // 咬合时间另计，最后一段等锯盘抽回再接招。
            this.cancel = switch (link) {
                case THRUST, POLE_THRUST, ARC, SWEEP, BITE -> hit + follow * .6F;
                case HEAVY_THRUST, HEAVY_ARC, HEAVY_SWEEP -> (float) ((double) antic + strike + follow + recover * .3);
                case LAST_BITE -> drift;
            };
            this.lift = lift;
            this.meet = meet;
            this.past = past;
            this.guard = guard;
            this.kick = kick;
            this.lean = lean;
            this.grinds = link == Link.BITE || link == Link.LAST_BITE;
            this.heft = heft;
            this.drag = drag;
            // 横越两侧时整条手臂带动剑身，转角紧跟握点，避免最后一刻才甩腕。
            this.arc = sweep || link == Link.ARC || link == Link.HEAVY_ARC;
            this.whip = arc ? 1.09F : WHIP;
            this.power = switch (link) {
                case ARC, SWEEP -> 1.5F;
                case HEAVY_ARC, HEAVY_SWEEP -> 1.68F;
                default -> 1.7F + .5F * heft;
            };
            this.carry = Math.max(arc ? 1.24F : 2, Math.min(6, power * follow / strike));
            float[] a = lift.values(), b = meet.values(), d = past.values();
            int n = a.length;
            leave = new float[n];
            through = new float[n];
            arrive = new float[n];
            for (int i = 0; i < n; i++) {
                leave[i] = .5F * (b[i] - a[i]);
                arrive[i] = sweep ? COAST * (d[i] - b[i]) : arc ? 0 : .5F * (d[i] - b[i]);
                through[i] = shared(b[i] - a[i], d[i] - b[i]);
            }
        }

        // 同向穿过时两段共用切线，取大的一侧让落点处不减速，再限幅保证不冲过关键姿势；方向掉头的分量在这里停一下。
        private static float shared(float before, float after) {
            if (before * after <= 0) return 0;
            float limit = 3 * Math.min(Math.abs(before), Math.abs(after));
            return Math.signum(before) * Math.min(limit, Math.max(Math.abs(before), Math.abs(after)));
        }

        /** 从点击到完全回到待机的节拍数，hold 是架势撑住的时长。 */
        float whole(float hold) {
            return settle + hold + relax;
        }

        private float coil(float t) {
            float slow = (float) Math.pow(t, 1 + .8F * heft);
            return 1 - (float) Math.pow(1 - slow, 2.4F);
        }

        private float drive(float age) {
            return (float) Math.pow((age - antic) / strike, power);
        }

        private static float rebound(float t) {
            float wave = (float) Math.sin(Math.PI * t);
            return MeleeMove.ease(t) + .55F * t * wave * wave;
        }

        private Pose curve(Pose from, Pose to, float[] out, float[] in, float place, float turn) {
            float[] a = from.values(), b = to.values(), v = new float[a.length];
            for (int i = 0; i < v.length; i++) {
                float s = i >= 3 && i <= 6 ? turn : place;
                float whole = b[i] - a[i];
                v[i] = a[i] + s * (out[i] + s * ((3 * whole - 2 * out[i] - in[i]) + s * (out[i] + in[i] - 2 * whole)));
            }
            return Pose.of(v);
        }

        private static float roll(float t, float speed) {
            return t * (speed + t * (3 - 2 * speed - COAST + t * (speed + COAST - 2)));
        }

        private Pose swept(float age, boolean solid) {
            float left = 1 - Math.min(1, (age - hit) / follow);
            if (sweep) {
                Pose out = curve(meet, past, through, arrive, roll(1 - left, carry), roll(1 - left, carry * whip));
                return solid ? meet.mix(out, drag) : out;
            }
            Pose out = curve(meet, past, through, arrive, 1 - (float) Math.pow(left, carry),
                    1 - (float) Math.pow(left, carry * whip));
            return solid ? meet.mix(out, drag) : out;
        }

        private Pose returned(float age, boolean solid) {
            float since = age - drift, glide = .6F * recover;
            Pose back = home.sample(swept(drift, solid), since);
            if (since >= glide) return back;
            float left = 1 - since / glide;
            float carried = COAST * COAST * (solid ? drag : 1) * since * left * left / follow;
            float[] v = back.values(), a = meet.values(), b = past.values();
            for (int i = 0; i < v.length; i++) v[i] += carried * (b[i] - a[i]);
            return Pose.of(v);
        }

        Pose sample(Pose from, float age, float hold, boolean solid) {
            if (age <= 0) return from;
            if (age < antic) {
                float t = age / antic;
                // 快速连点或回位中续招时，避免用起手的第一小段跨过整个画面。
                if (Math.abs(from.x() - approach.key(0).x()) > 10
                        || Math.abs(from.roll() - approach.key(0).roll()) > 55) {
                    return from.mix(lift, MeleeMove.ease(t));
                }
                return approach.sample(from, t);
            }
            if (age < hit) {
                float u = drive(age);
                return curve(lift, meet, leave, through, u, (float) Math.pow(u, whip));
            }
            if (age < drift) return swept(age, solid);
            if (sweep) return age >= settle + relax ? Pose.NEUTRAL : returned(age, solid);
            if (age < settle) {
                float t = (age - drift) / recover;
                Pose end = swept(drift, solid);
                Pose back = withdraw != null ? withdraw.sample(end, t)
                        : end.mix(guard, arc ? MeleeMove.ease(t) : rebound(t));
                // 打实了的那一下先往回弹一点再放下，越钝的武器弹得越明显。
                return solid ? back.mix(lift, (1 - drag) * RECOIL * 6.75F * t * (1 - t) * (1 - t)) : back;
            }
            float rest = age - settle;
            if (rest >= hold + relax) return Pose.NEUTRAL;
            float sag = hold > 0 ? SAG * MeleeMove.ease(rest / hold) : 0;
            if (finish != null && rest > hold) {
                return finish.sample(guard.mix(Pose.NEUTRAL, sag), (rest - hold) / relax);
            }
            if (rest > hold) sag += (1 - sag) * MeleeMove.ease((rest - hold) / relax);
            return guard.mix(Pose.NEUTRAL, sag);
        }

        /** 镜头随挥的进度：预备时往反方向带，越重带得越多；命中时到位，收招时回正。挥空没东西挡着，人被武器多带出去一截。 */
        float sway(float age, boolean solid) {
            if (age <= 0 || age >= settle) return 0;
            float back = .3F + .25F * heft;
            if (age < antic) return -back * coil(age / antic);
            if (age < hit) return -back + (1 + back) * drive(age);
            float home = 1 - MeleeMove.ease((age - hit) / (settle - hit));
            if (solid || age >= drift) return home;
            return home + OVERSWING * (float) Math.sin(Math.PI * (age - hit) / (drift - hit));
        }
    }

    /** 拔出、起手、收招和技能用的关键帧路径。相邻两段共享切线，方向改变时切线归零，同向穿过关键姿势时保持速度。 */
    static final class Path {
        final float[] at;
        private final Pose[] keys;
        final float end;

        Path(float[] at, Pose[] keys) {
            this.at = at;
            this.keys = keys;
            this.end = at[at.length - 1];
        }

        Pose key(int index) {
            return keys[index];
        }

        private static float slope(float before, float after) {
            return before * after <= 0 ? 0 : 2 * before * after / (before + after);
        }

        private float time(int node) {
            return node <= 0 ? 0 : at[node - 1];
        }

        Pose sample(Pose from, float age) {
            if (age <= 0) return from;
            if (age >= end) return keys[keys.length - 1];
            int i = 0;
            while (age >= at[i]) i++;
            Pose b = i == 0 ? from : keys[i - 1], c = keys[i];
            Pose a = i <= 1 ? from : keys[i - 2];
            Pose d = i + 1 < keys.length ? keys[i + 1] : c;
            float span = at[i] - time(i);
            float before = i == 0 ? 0 : 1 / (time(i) - time(i - 1));
            float after = i + 1 < keys.length ? 1 / (at[i + 1] - at[i]) : 0;
            float t = (age - time(i)) / span;
            float[] av = a.values(), bv = b.values(), cv = c.values(), dv = d.values(), out = new float[bv.length];
            for (int n = 0; n < out.length; n++) {
                float delta = (cv[n] - bv[n]) / span;
                float m = slope((bv[n] - av[n]) * before, delta) * span;
                float e = slope(delta, (dv[n] - cv[n]) * after) * span;
                float whole = cv[n] - bv[n];
                out[n] = bv[n] + t * (m + t * ((3 * whole - 2 * m - e) + t * (m + e - 2 * whole)));
            }
            return Pose.of(out);
        }
    }
}
