package pers.roinflam.kuvalich.client.mercy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.FxTimeline;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.client.fx.KuvaScreenFx;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;

/**
 * 接触点先迸出偏向一侧的火星，判定那一下才有金红余光。
 *
 * <p>由时间轴在刺入时刻调；顿帧时演出钟正好在真实的刺入时刻跨过去，几何和粒子各按自己的真实时间走，
 * 不跟着停。刀口那一下小闪光和碎光仍是 {@code RequiemFx.bladeSpark}。</p>
 */
public final class MercyImpactFx {

    /** 旁观者离得再远就不画了 */
    private static final double MAX_DIST = 32.0D;
    private static final RandomSource RANDOM = RandomSource.create();

    private MercyImpactFx() {
    }

    /** 刀光和火花共用同一处。绕到身后时玩家的实体仍在原地，取动作轨道上的来向。 */
    public static Vec3 contact(Entity target, int n, boolean last) {
        MercyClient.Exec x = MercyClient.byTarget(target.getId());
        Vec3 chest = MercyTimeline.chest(target);
        if (x == null) {
            return chest;
        }
        if (last || n < 1 || n > x.stabs.length || x.elapsed() > x.stabs[n - 1] + 300) {
            return chest.add(x.f.scale(0.30D));
        }
        MercyPose.Body body = new MercyPose.Body();
        Vec3 back = MercyPose.body(x, x.stabs[n - 1], body)
                ? horizontal(new Vec3(body.x - x.pl.x, 0, body.z - x.pl.z), x.f) : x.f;
        if (x.variant.thrall) {
            // 抓肩、锁喉、压颈的高度照 MercyPose 的 T1/T2/T3 目标点，幼体与奴仆共用比例。
            double height = switch (x.variant) {
                case THRALL_2 -> 17;
                case THRALL_3 -> 12;
                case THRALL_5 -> 23;
                default -> 18;
            };
            return target.position().add(0, height * 0.9375D / 16 * x.bodyScale, 0)
                    .add(back.scale(0.25D * x.bodyScale));
        }
        double drop = switch (x.variant) {
            case LICH_G -> n == 1 ? 0.80D : 0;
            case LICH_F, LICH_H -> n == 2 ? 0.51D : 0;
            default -> 0;
        };
        return chest.add(back.scale(0.35D)).subtract(0, drop, 0);
    }

    static void stab(MercyClient.Exec x, int n, boolean heavy) {
        Entity t = x.target();
        if (t == null) {
            return;
        }
        Vec3 tip = contact(t, n, false);
        Vec3 back = horizontal(tip.subtract(t.position()), x.f);
        Vec3 side = new Vec3(back.z, 0, -back.x).scale(x.side * (n == 2 ? -1 : 1));
        if (x.cinematic) {
            KuvaScreenFx.edgePulse(FxPalette.KUVA, heavy ? 0.32F : 0.22F, 40, heavy ? 420 : 280);
        }
        double dist = KuvaFxDirector.camDist(tip);
        ParticleStatus particles = Minecraft.getInstance().options.particles().get();
        if (dist > MAX_DIST || dist < 0.38D || particles == ParticleStatus.MINIMAL
                || EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.MINIMAL) {
            return;
        }
        boolean rich = particles == ParticleStatus.ALL && dist < 18.0D
                && EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.FULL;
        float size = Math.min(1.0F, (float) dist / 1.65F) * (heavy ? 1.30F : 1.0F);
        float shell = (x.variant.thrall ? 0.43F : 0.65F) * x.bodyScale;
        FxTimeline impact = KuvaFxDirector.start("mercy impact " + n, tip, FxTier.A);
        impact.at(0, () -> {
            if (rich) {
                Vec3 axis = side.add(0, n == 2 ? -0.61 : 0.40, 0);
                KuvaFxGeometry.meleeEdge(tip, axis, back.add(0, 0.83, 0), 1.39F * size, 0.22F * size,
                                0.19F * size, FxPalette.HEAT_CORE)
                        .color(heavy ? FxPalette.MURMUR : FxPalette.KUVA).color2(FxPalette.KUVA_HOT)
                        .alpha(0.91F, FxCurve.HOLD_THEN_FADE).surface(shell).rawAdditive(true)
                        .life(heavy ? 305 : 214).add();
                KuvaFxGeometry.burst(tip, 0.84F * size, heavy ? 14 : 8)
                        .color(FxPalette.MURMUR).color2(FxPalette.KUVA)
                        .alpha(0.86F, FxCurve.HOLD_THEN_FADE).surface(shell).rawAdditive(true)
                        .life(heavy ? 365 : 236).add();
            }
            KuvaFxGeometry.ring(tip).normal(KuvaFxGeometry.Normal.CAMERA)
                    .radius(0.07F, 0.56F * size, FxCurve.OUT_QUART).thick(0.084F * size, 0.016F)
                    .color(heavy ? FxPalette.ACCENT : FxPalette.KUVA_HOT).color2(FxPalette.KUVA)
                    .alpha(0.85F, FxCurve.FADE_SQ).surface(shell).life(heavy ? 285 : 195).add();
            int sparks = !rich ? 3 : heavy ? 9 : 5;
            for (int i = 0; i < sparks; i++) {
                double speed = (0.09D + RANDOM.nextDouble() * 0.15D) * size;
                Vec3 v = back.scale(speed * 0.54D).add(side.scale(speed * (i % 3 == 0 ? -1 : 1)))
                        .add(jitter(0.055D)).add(0, 0.04D + i * 0.012D, 0);
                KuvaParticles.spark(tip.x, tip.y, tip.z).vel(v.x, v.y, v.z).drag(0.82F).gravity(0.03F)
                        .color(heavy ? FxPalette.MURMUR : FxPalette.KUVA_HOT).color2(FxPalette.KUVA).size(0.34F * size, 0.06F)
                        .orient(KuvaParticles.Orient.VELOCITY).life(4 + RANDOM.nextInt(4)).spawn();
            }
        });
        if (rich && heavy) {
            impact.at(55, () -> {
                KuvaFxGeometry.ring(tip).normal(back).radius(0.10F, 0.63F * size, FxCurve.OUT_CUBIC)
                        .thick(0.056F, 0.014F).color(FxPalette.MURMUR).color2(FxPalette.KUVA)
                        .alpha(0.68F, FxCurve.FADE_SQ).surface(shell).life(360).add();
                for (int i = 0; i < 4; i++) {
                    Vec3 v = side.scale((i - 1.5D) * 0.041D).add(0, 0.043D + 0.022D * i, 0);
                    KuvaParticles.mote(tip.x, tip.y, tip.z).vel(v.x, v.y, v.z).drag(0.90F).gravity(0.006F)
                            .color(FxPalette.MURMUR).color2(FxPalette.KUVA).size(0.10F * size, 0.02F).life(8 + i).spawn();
                }
            });
        }
    }

    /** 水平单位向量；太短就用备用的 */
    private static Vec3 horizontal(Vec3 v, Vec3 fallback) {
        double len = Math.sqrt(v.x * v.x + v.z * v.z);
        return len < 1.0E-3D ? fallback : new Vec3(v.x / len, 0.0D, v.z / len);
    }

    private static Vec3 jitter(double r) {
        return new Vec3((RANDOM.nextDouble() * 2.0D - 1.0D) * r, (RANDOM.nextDouble() * 2.0D - 1.0D) * r,
                (RANDOM.nextDouble() * 2.0D - 1.0D) * r);
    }
}
