package pers.roinflam.kuvalich.client.fx.script;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.client.fx.BlastShapes;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.fx.KuvaCluster;

/**
 * 六种爆炸各自的层次。冲击环的终点半径就是伤害半径，其余层按它缩放。
 * 数值和 {@code tools/fx/preview_blast.py} 是同一套，可以先离线看。
 */
public final class KuvaBlastFx {
    public enum Style {
        CANNON, BOW, ROCKET, GRENADE, SLUG, FLAK;

        /** 连射武器每发都炸，不留焦痕和烟。 */
        public boolean rapid() {
            return this == SLUG || this == FLAK;
        }
    }

    private static final RandomSource RANDOM = RandomSource.create();
    private static final int STEEL = 0x6A6870, SOOT = 0x4A464C, BLACK = 0x3C3A40, ASH = 0xC8BEB2, RED_DUST = 0x8E6A62, BONE = 0xFFF0E0;

    private KuvaBlastFx() {
    }

    static boolean main(Style style, Vec3 end, float radius, double dist, boolean minimal, boolean rich, boolean overlap) {
        Vec3 p = style == Style.FLAK ? end : end.add(0, 0.09, 0);
        float near = Math.min(1F, (float) dist / 3.6F);
        float extent = Math.min(radius, (float) dist * .92F);
        float k = (float) Math.sqrt(extent / KuvaCluster.MAIN_RADIUS) * near;
        BlastShapes.Blast blast = BlastShapes.blast(p, size(extent) * near).coreIf(!style.rapid());
        if (minimal || dist > KuvaFxDirector.LOD_CORE_DIST) {
            return blast.star(.34F, 70).fire(4, .2F, .8F, .08F, .34F, 300, 0, 30, 0).add();
        }
        if (overlap) {
            // 同处引爆时保留每一圈冲击波，不再叠火球，免得盖住刚分裂的弹头。
            sparks(p, 5, k, .65F);
            return blast.fire(3, .16F, .6F, .08F, .24F, 280, 0, 30, 0).ring(310, .4F, FxPalette.HEAT_EDGE, 0xB81A26, .6F).add();
        }
        switch (style) {
            case CANNON -> cannon(blast, p, k, extent);
            case BOW -> bow(blast, p, k, extent);
            case ROCKET -> rocket(blast, p, k, extent);
            case GRENADE -> grenade(blast, p, k);
            case SLUG -> slug(blast, p, k);
            case FLAK -> flak(blast);
        }
        glint(p, extent * (style.rapid() ? .22F : .34F));
        int rays = switch (style) {
            case CANNON, ROCKET -> 9;
            case BOW -> 11;
            case GRENADE -> 7;
            case SLUG -> 4;
            case FLAK -> 8;
        };
        KuvaFxGeometry.burst(p, extent * (style.rapid() ? .6F : .85F), rich ? rays : rays / 2)
                .color(FxPalette.HEAT_CORE).color2(style == Style.BOW || style == Style.FLAK ? FxPalette.KUVA : FxPalette.HEAT_EDGE)
                .alpha(.7F, FxCurve.HOLD_THEN_FADE).life(style.rapid() ? 170 : 260).add();
        return blast.add();
    }

    static boolean child(Style style, Vec3 end, float radius, double dist, boolean minimal, boolean rich) {
        if (dist < 0.42D || dist > (style == Style.CANNON ? 48 : KuvaFxDirector.LOD_CORE_DIST)) return false;
        Vec3 p = end.add(0, 0.09, 0);
        float near = Math.min(1F, (float) dist / 3.6F);
        float extent = Math.min(radius, (float) dist * .92F);
        float k = (float) Math.sqrt(extent / KuvaCluster.MAIN_RADIUS) * near;
        boolean bow = style == Style.BOW;
        BlastShapes.Blast blast = BlastShapes.blast(p, size(extent) * near).core().star(.5F, 60);
        if (minimal) return blast.fire(3, .24F, .7F, .08F, .5F, 280, 0, 20, 0).add();
        // 子爆比主爆短，一下一下分得开。
        if (bow) {
            blast.fire(4, .3F, 1.2F, .16F, .46F, 290, 0, 30, 0).tongues(7, .85F, .3F, .95F, .17F, 190);
        } else {
            blast.fire(5, .42F, .6F, .12F, .52F, 310, 0, 35, 0).tongues(4, .75F, .15F, .7F, .22F, 170)
                    .dust(6, .7F, .3F, 280, RED_DUST, .7F).chunks(rich ? 2 : 0, .9F, .2F, SOOT);
        }
        glint(p, extent * .4F);
        sparks(p, rich ? 4 : 2, k, .9F);
        return blast.ring(220, .35F, BONE, bow ? FxPalette.KUVA : 0xE93A2A, .8F).add();
    }

    // 有的武器能把范围叠到二十多格，火团跟着一比一放大就糊满屏了。
    private static float size(float extent) {
        return extent <= 9 ? extent : 9 + (extent - 9) * .55F;
    }

    private static void glint(Vec3 p, float r) {
        KuvaFxGeometry.flash(p).radius(r, 10).core(FxPalette.HEAT_CORE).color(FxPalette.EMBER).color2(FxPalette.KUVA)
                .alpha(.34F, FxCurve.FADE_SQ).life(110).add();
    }

    // 沙皇：一圈火浪贴地滚出去，中间堆起一团，扬尘最重。
    private static void cannon(BlastShapes.Blast blast, Vec3 p, float k, float extent) {
        blast.star(.42F, 75).scorch(.42F, 1500, .8F).ring(330, .6F, BONE, 0xE93A2A, .9F)
                .dust(14, .74F, .24F, 400, RED_DUST, .8F)
                .fire(9, .50F, .25F, .10F, .36F, 400, 25, 60, 0)
                .fire(6, .22F, .9F, .16F, .42F, 480, 0, 30, 0)
                .tongues(7, .62F, .15F, .7F, .16F, 210)
                .smoke(4, .28F, .2F, .22F, .26F, 300, 560, SOOT, .7F)
                .chunks(6, 1F, .34F, SOOT);
        sparks(p, 7, k, 1F);
        KuvaFxDirector.start("kuva blast cannon", p, FxTier.B).at(260, () -> cinders(p, 7, extent * .6F, 26));
    }

    // 布拉玛：火舌像箭羽一样往上张开，火球细高，烟少。
    private static void bow(BlastShapes.Blast blast, Vec3 p, float k, float extent) {
        blast.star(.42F, 75).scorch(.30F, 1300, .7F).ring(300, .5F, BONE, FxPalette.KUVA, .85F)
                .fire(8, .30F, 1.25F, .16F, .33F, 420, 0, 60, 0)
                .tongues(12, .72F, .25F, .97F, .13F, 250)
                .dust(9, .5F, .17F, 350, RED_DUST, .7F)
                .chunks(5, 1.45F, .26F, 0x7A4A48);
        sparks(p, 7, k, 1.25F);
        KuvaFxDirector.start("kuva blast bow", p, FxTier.B).at(260, () -> cinders(p, 6, extent * .5F, 24));
    }

    // 食人女魔：火球翻成蘑菇往上走，黑烟最久，地上留火。
    private static void rocket(BlastShapes.Blast blast, Vec3 p, float k, float extent) {
        blast.star(.38F, 75).scorch(.40F, 1900, .85F).ring(260, .4F, 0xFFC890, 0xB81A26, .7F)
                .fire(8, .34F, .5F, .10F, .36F, 390, 0, 50, 0)
                .fire(7, .26F, 1F, .42F, .40F, 540, 35, 70, 0)
                .tongues(5, .5F, .1F, .5F, .16F, 200)
                .dust(11, .58F, .2F, 380, STEEL, .75F)
                .smoke(6, .36F, .16F, .40F, .30F, 260, 760, BLACK, .85F)
                .chunks(7, 1.15F, .32F, SOOT).flames(8, .36F, .8F, 1700);
        sparks(p, 7, k, 1.1F);
        KuvaFxDirector.start("kuva blast rocket", p, FxTier.B).at(300, () -> cinders(p, 9, extent * .6F, 34));
    }

    // 通克尔：星芒最大，火少，一圈灰白的尘推到边。
    private static void grenade(BlastShapes.Blast blast, Vec3 p, float k) {
        blast.star(.52F, 85).scorch(.32F, 1200, .7F).ring(260, .6F, FxPalette.WHITE, 0xD8C8B8, .95F)
                .fire(6, .24F, .7F, .08F, .30F, 300, 0, 35, 0)
                .dust(18, .84F, .23F, 430, ASH, .85F)
                .smoke(4, .15F, .2F, .16F, .26F, 170, 460, 0x9A948E, .7F)
                .chunks(6, .8F, .24F, ASH);
        sparks(p, 6, k, 1.15F);
    }

    // 怒雷：一小团，四分之一秒收完。
    private static void slug(BlastShapes.Blast blast, Vec3 p, float k) {
        blast.star(.34F, 60).ring(200, .3F, 0xFFE2B4, 0xE93A2A, .7F)
                .fire(5, .20F, .8F, .08F, .28F, 260, 0, 30, 0).dust(6, .45F, .14F, 240, STEEL, .65F);
        sparks(p, 3, k, .9F);
    }

    // 葛拉特勒：空中炸开，黑烟夹着红火，火舌朝各个方向。
    private static void flak(BlastShapes.Blast blast) {
        blast.star(.3F, 60).tongues(9, .5F, -.8F, .9F, .09F, 170).shell(7, .2F, .21F, 310);
    }

    // 火退了以后地上还亮着的火星，慢慢浮起来熄掉。
    private static void cinders(Vec3 p, int count, float extent, int life) {
        for (int i = 0; i < count; i++) {
            double a = i * 2.399963 + RANDOM.nextDouble(), r = extent * Math.sqrt((i + .5) / count);
            KuvaParticles.mote(p.x + Math.cos(a) * r, p.y + .05 + RANDOM.nextDouble() * .25, p.z + Math.sin(a) * r)
                    .vel((RANDOM.nextDouble() - .5) * .02, .014 + RANDOM.nextDouble() * .03, (RANDOM.nextDouble() - .5) * .02)
                    .drag(.97F).size(.19F, .06F).color(FxPalette.ACCENT).color2(FxPalette.KUVA)
                    .alphaCurve(FxCurve.FLICKER).life(life - RANDOM.nextInt(12)).spawn();
        }
    }

    private static void sparks(Vec3 p, int count, float k, float throwUp) {
        double phase = RANDOM.nextDouble() * Math.PI;
        for (int i = 0; i < count; i++) {
            double a = phase + i * 2.4D;
            double v = (0.17D + RANDOM.nextDouble() * 0.32D) * k;
            double x = Math.cos(a) * v, z = Math.sin(a) * v;
            double lift = (0.08D + RANDOM.nextDouble() * (i % 3 == 0 ? 0.46D : 0.23D)) * k * throwUp;
            KuvaParticles.spark(p.x, p.y, p.z).vel(x, lift, z)
                    .drag(0.86F).gravity(0.041F).size((i % 3 == 0 ? 0.79F : 0.42F) * k, 0.042F)
                    .color(FxPalette.HEAT_CORE).color2(FxPalette.HEAT_EDGE)
                    .life(6 + RANDOM.nextInt(6)).orient(KuvaParticles.Orient.VELOCITY).spawn();
        }
    }

    /** 飞行中的弹体：亮头和余迹交给一个图元，烟由 {@link #wake} 每刻补。 */
    public static void shell(Style style, Entity shell, boolean own) {
        var trail = KuvaFxGeometry.trail(shell).clear(own ? 3.2 : 1.2).alphaFn(ms -> .92F);
        switch (style) {
            case CANNON -> trail.width(.26F).head(.62F, FxPalette.HEAT_CORE).span(300)
                    .color(FxPalette.HEAT_EDGE).color2(FxPalette.KUVA);
            case BOW -> trail.width(.1F).head(.26F, 0xFFE6DC).span(380)
                    .color(FxPalette.KUVA_HOT).color2(FxPalette.KUVA);
            case ROCKET -> trail.width(.3F).head(.74F, 0xFFFBE0).span(190)
                    .color(FxPalette.ACCENT).color2(FxPalette.HEAT_EDGE);
            case GRENADE -> trail.width(.08F).head(.34F, 0xFFD8C8).span(220).blink(7)
                    .color(FxPalette.KUVA).color2(FxPalette.KUVA_DEEP);
            case SLUG -> trail.width(.13F).head(.32F, FxPalette.HEAT_CORE).span(170)
                    .color(FxPalette.EMBER).color2(FxPalette.HEAT_EDGE);
            case FLAK -> trail.width(.11F).head(.24F, FxPalette.KUVA_PALE).span(130)
                    .color(FxPalette.KUVA_HOT).color2(FxPalette.KUVA);
        }
        trail.rawAdditive(true).add();
    }

    /** 每个客户端刻沿上一段位移补烟。只有炮弹、火箭、榴弹留烟。 */
    public static void wake(Style style, Vec3 from, Vec3 to, boolean own, Vec3 eye) {
        int count = switch (style) {
            case ROCKET -> 3;
            case CANNON -> 2;
            case GRENADE -> 1;
            default -> 0;
        };
        for (int i = 0; i < count; i++) {
            Vec3 at = from.lerp(to, (i + RANDOM.nextDouble()) / count);
            if (own && at.distanceToSqr(eye) < 9) continue;
            double jx = (RANDOM.nextDouble() - .5) * .04, jz = (RANDOM.nextDouble() - .5) * .04;
            if (style == Style.ROCKET) {
                KuvaParticles.mist(at.x, at.y, at.z).vel(jx, .012, jz).drag(.93F)
                        .size(.34F, 1.05F).color(0xD8C8B8).color2(0x5A5654).alpha(.5F)
                        .alphaCurve(FxCurve.HOLD_THEN_FADE).spin(i % 2 == 0 ? .05F : -.04F).life(24 + i * 3).spawn();
            } else if (style == Style.CANNON) {
                KuvaParticles.mist(at.x, at.y, at.z).vel(jx, .008, jz).drag(.92F)
                        .size(.26F, .78F).color(FxPalette.HEAT_SMOKE).color2(SOOT).alpha(.46F)
                        .alphaCurve(FxCurve.HOLD_THEN_FADE).spin(i % 2 == 0 ? .06F : -.05F).life(15 + i * 2).spawn();
            } else {
                KuvaParticles.mist(at.x, at.y, at.z).vel(jx, .006, jz).drag(.92F)
                        .size(.14F, .42F).color(0xA09890).color2(0x4E4A4A).alpha(.3F)
                        .alphaCurve(FxCurve.HOLD_THEN_FADE).life(12).spawn();
            }
        }
        if (style == Style.CANNON || style == Style.ROCKET) {
            Vec3 back = from.subtract(to).normalize().scale(.12);
            Vec3 at = from.lerp(to, RANDOM.nextDouble());
            if (!own || at.distanceToSqr(eye) >= 9) {
                KuvaParticles.spark(at.x, at.y, at.z)
                        .vel(back.x + (RANDOM.nextDouble() - .5) * .08, back.y + .02, back.z + (RANDOM.nextDouble() - .5) * .08)
                        .drag(.9F).gravity(.03F).size(.36F, .04F).color(FxPalette.HEAT_CORE).color2(FxPalette.HEAT_EDGE)
                        .life(6 + RANDOM.nextInt(4)).orient(KuvaParticles.Orient.VELOCITY).spawn();
            }
        }
    }
}
