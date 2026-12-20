package pers.roinflam.kuvalich.client.fx.script;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.fx.KuvaCluster;

/** 六种爆炸各自的层次。冲击环的终点半径就是伤害半径，其余层按它缩放。 */
public final class KuvaBlastFx {
    public enum Style {
        CANNON, BOW, ROCKET, GRENADE, SLUG, FLAK;

        /** 连射武器每发都炸，层数和留烟都压到最少。 */
        public boolean rapid() {
            return this == SLUG || this == FLAK;
        }
    }

    private static final RandomSource RANDOM = RandomSource.create();
    private static final int SOOT = 0x3A3030, SOOT_RED = 0x6E2A22, DUST = 0x8C7F72;

    private KuvaBlastFx() {
    }

    static boolean main(Style style, Vec3 end, float radius, double dist, boolean minimal, boolean rich, boolean overlap) {
        Vec3 p = style == Style.FLAK ? end : end.add(0, 0.09, 0);
        float near = Math.min(1F, (float) dist / 3.6F);
        float extent = Math.min(radius, (float) dist * .92F);
        float k = (float) Math.sqrt(extent / KuvaCluster.MAIN_RADIUS) * near;
        boolean drawn = flash(style, p, k);
        if (minimal || dist > KuvaFxDirector.LOD_CORE_DIST) return drawn;
        if (overlap) {
            // 同处引爆时保留每一圈冲击波，避免多层火球把刚分裂的弹头照白。
            ring(p, radius, extent, 310, .55F, FxPalette.HEAT_EDGE, FxPalette.KUVA, .58F);
            sparks(p, 5, k, .65F);
            return drawn;
        }
        switch (style) {
            case CANNON -> cannon(p, extent, radius, k, rich);
            case BOW -> bow(p, extent, radius, k, rich);
            case ROCKET -> rocket(p, extent, radius, k, rich);
            case GRENADE -> grenade(p, extent, radius, k, rich);
            case SLUG -> slug(p, extent, radius, k, rich);
            case FLAK -> flak(p, extent, radius, k, rich);
        }
        return drawn;
    }

    static boolean child(Style style, Vec3 end, float radius, double dist, boolean minimal, boolean rich) {
        if (dist < 0.42D || dist > (style == Style.CANNON ? 48 : KuvaFxDirector.LOD_CORE_DIST)) return false;
        Vec3 p = end.add(0, 0.09, 0);
        float near = Math.min(1F, (float) dist / 3.6F);
        float extent = Math.min(radius, (float) dist * .92F);
        float k = (float) Math.sqrt(extent / KuvaCluster.MAIN_RADIUS) * near;
        boolean bow = style == Style.BOW;
        boolean drawn = KuvaFxGeometry.flash(p).radius(1.75F * k, 15).core(FxPalette.HEAT_CORE)
                .color(bow ? FxPalette.KUVA_HOT : FxPalette.EMBER).color2(bow ? FxPalette.KUVA : FxPalette.HEAT_EDGE)
                .alpha(.62F, FxCurve.FADE_SQ).life(140).add();
        if (minimal) return drawn;
        var fire = KuvaFxGeometry.fireball(p, extent * 1.2F, rich ? 6 : 4).dome(bow ? .55F : .35F).lift(bow ? .18F : .1F);
        // 子爆比主爆短而艳，一下一下分得开；外沿压到赤红，不和主爆的橙黄糊成一片。
        if (bow) fire.palette(0xFFE9CF, 0xFF8A4A, 0xF0312B, FxPalette.KUVA_DEEP);
        else fire.palette(0xFFF2CC, 0xFF8C30, 0xE8341C, 0x5E100A);
        fire.life(bow ? 330 : 290).alpha(bow ? .62F : .74F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
        ring(p, radius, extent, 230, .75F, bow ? FxPalette.KUVA_HOT : FxPalette.HEAT_CORE, FxPalette.KUVA, .85F);
        if (!bow) embers(p, rich ? 4 : 2, extent * .8F, k, 11);
        KuvaFxGeometry.burst(p, extent, rich ? 9 : 5).color(FxPalette.HEAT_CORE).color2(FxPalette.HEAT_EDGE)
                .alpha(.8F, FxCurve.HOLD_THEN_FADE).life(220).add();
        sparks(p, rich ? 6 : 3, k, .9F);
        smoke(p, rich ? 3 : 2, extent * .5F, SOOT_RED, SOOT, bow ? 15 : 24, .06F, .7F);
        return drawn;
    }

    private static boolean flash(Style style, Vec3 p, float k) {
        float size = switch (style) {
            case BOW -> 2.05F;
            case ROCKET -> 1.85F;
            case CANNON -> 1.7F;
            case GRENADE -> 1.55F;
            case SLUG -> 1.2F;
            case FLAK -> 1.0F;
        };
        boolean heavy = !style.rapid();
        return KuvaFxGeometry.flash(p).radius(size * k, heavy ? 23 : 14)
                .core(style == Style.GRENADE ? 0xFFFBEA : FxPalette.HEAT_CORE)
                .color(style == Style.FLAK ? FxPalette.KUVA_HOT : FxPalette.EMBER)
                .color2(style == Style.FLAK || style == Style.BOW ? FxPalette.KUVA : FxPalette.HEAT_EDGE)
                .alpha(heavy ? .64F : .5F, FxCurve.FADE_SQ).life(heavy ? 190 : 120).coreIf(heavy).add();
    }

    // 沙皇：先一团白黄高温核撑开，外层橙红火团贴地铺到伤害半径，冲击环推出去，赤红的烟柱最后升起。
    private static void cannon(Vec3 p, float extent, float radius, float k, boolean rich) {
        KuvaFxGeometry.fireball(p, extent * .72F, rich ? 6 : 4).dome(.6F).lift(.05F)
                .palette(0xFFFCEC, 0xFFE6A8, 0xFFA848, 0xC0501C).life(220)
                .alpha(.82F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
        KuvaFxGeometry.fireball(p, extent * 1.35F, rich ? 11 : 7).dome(.3F).lift(.16F)
                .palette(0xFFEEC4, 0xFF9634, 0xE23C1A, 0x641208).life(500)
                .alpha(.62F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
        ring(p, radius, extent, 420, 1.25F, FxPalette.HEAT_CORE, FxPalette.KUVA, 1F);
        ring(p, radius * .62F, extent * .62F, 560, .8F, FxPalette.HEAT_EDGE, FxPalette.KUVA_DEEP, .55F);
        skirt(p, extent, rich ? 12 : 6, 0x7A4A3A, SOOT, .5F);
        KuvaFxGeometry.burst(p, extent, rich ? 17 : 8).color(FxPalette.HEAT_CORE).color2(FxPalette.HEAT_EDGE)
                .alpha(.79F, FxCurve.HOLD_THEN_FADE).life(310).add();
        if (rich) {
            KuvaFxGeometry.plume(p, extent * .61F, true).color(FxPalette.HEAT_EDGE).color2(0xA72D0D)
                    .alpha(.32F, FxCurve.FADE_SQ).rawAdditive(true).life(356).add();
            KuvaFxGeometry.flare(p).width(.52F * k, 4.5F * k, FxCurve.OUT_QUART)
                    .color(FxPalette.HEAT_CORE).color2(FxPalette.EMBER).alpha(.4F, FxCurve.FADE_SQ).life(134).add();
        }
        embers(p, rich ? 11 : 7, extent, k, 17);
        sparks(p, rich ? 14 : 7, k, 1F);
        KuvaFxDirector.start("kuva blast cannon", p, FxTier.B)
                .at(110, () -> {
                    if (rich) debris(p, 6, k, FxPalette.EMBER);
                })
                .at(160, () -> smoke(p, rich ? 8 : 4, extent * .46F, SOOT_RED, SOOT, 30, .05F, .8F))
                .at(280, () -> smoke(p.add(0, extent * .2, 0), rich ? 5 : 2, extent * .26F, 0x5A2420, SOOT, 40, .1F, .72F));
    }

    // 布拉玛：火团往上堆成球，地面一道环、迎着镜头再一道，烟比沙皇高。
    private static void bow(Vec3 p, float extent, float radius, float k, boolean rich) {
        KuvaFxGeometry.fireball(p, extent * 1.2F, rich ? 12 : 8).dome(.85F).lift(.24F)
                .palette(0xFFF4DA, 0xFFA04A, 0xF23A20, FxPalette.KUVA_DEEP).life(560)
                .alpha(.6F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
        ring(p, radius, extent, 400, 1.1F, FxPalette.HEAT_CORE, FxPalette.KUVA, .95F);
        KuvaFxGeometry.ring(p.add(0, extent * .22, 0)).normal(KuvaFxGeometry.Normal.CAMERA)
                .radius(extent * .12F, extent * .85F, FxCurve.OUT_QUART).thick(extent * .16F, extent * .03F)
                .color(FxPalette.KUVA_HOT).color2(FxPalette.KUVA).alpha(.6F, FxCurve.FADE_SQ).rawAdditive(true).life(280).add();
        skirt(p, extent, rich ? 12 : 6, 0x8A3A30, SOOT, .5F);
        KuvaFxGeometry.burst(p.add(0, extent * .1, 0), extent * .9F, rich ? 15 : 8)
                .color(FxPalette.HEAT_CORE).color2(FxPalette.KUVA_HOT)
                .alpha(.8F, FxCurve.HOLD_THEN_FADE).life(330).add();
        if (rich) {
            KuvaFxGeometry.flare(p).width(.6F * k, 5.2F * k, FxCurve.OUT_QUART)
                    .color(FxPalette.HEAT_CORE).color2(FxPalette.KUVA_HOT).alpha(.42F, FxCurve.FADE_SQ).life(150).add();
        }
        embers(p.add(0, extent * .12, 0), rich ? 10 : 6, extent, k, 18);
        sparks(p, rich ? 12 : 6, k, 1.25F);
        if (rich) {
            KuvaFxDirector.start("kuva blast bow", p, FxTier.B)
                    .at(120, () -> debris(p, 5, k, FxPalette.KUVA_HOT))
                    .at(180, () -> smoke(p.add(0, extent * .18, 0), 9, extent * .42F, SOOT_RED, SOOT, 32, .085F, .8F));
        }
    }

    // 食人女魔：火团翻成蘑菇，燃烧的碎片拖得最长，地上留一圈火，黑烟柱最久。
    private static void rocket(Vec3 p, float extent, float radius, float k, boolean rich) {
        KuvaFxGeometry.fireball(p, extent * 1.25F, rich ? 11 : 7).dome(.45F).lift(.34F)
                .palette(0xFFF6D2, 0xFFB548, 0xF8641A, 0x7A2408).life(600)
                .alpha(.6F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
        ring(p, radius, extent, 320, .7F, FxPalette.EMBER, FxPalette.HEAT_EDGE, .7F);
        skirt(p, extent, rich ? 10 : 5, 0x6A5A4E, SOOT, .46F);
        KuvaFxGeometry.burst(p, extent, rich ? 22 : 10).color(FxPalette.HEAT_CORE).color2(FxPalette.EMBER)
                .alpha(.85F, FxCurve.HOLD_THEN_FADE).life(400).add();
        KuvaFxGeometry.flames(p, extent * .56F, rich ? 11 : 6).color(FxPalette.EMBER).color2(FxPalette.HEAT_EDGE)
                .alpha(.7F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).life(1900).add();
        embers(p, rich ? 9 : 6, extent, k, 20);
        sparks(p, rich ? 12 : 6, k, 1.1F);
        debris(p, rich ? 8 : 4, k, FxPalette.EMBER);
        if (rich) {
            KuvaFxDirector.start("kuva blast rocket", p, FxTier.B)
                    .at(150, () -> smoke(p.add(0, extent * .1, 0), 7, extent * .4F, 0x4A4240, 0x1E1C1E, 36, .1F, .82F))
                    .at(420, () -> smoke(p.add(0, extent * .32, 0), 6, extent * .32F, 0x4A4240, 0x1E1C1E, 38, .09F, .74F));
        }
    }

    // 通克尔：白亮的一闪带横向耀斑，火少，一圈贴地的尘环推到边，灰白的烟。
    private static void grenade(Vec3 p, float extent, float radius, float k, boolean rich) {
        KuvaFxGeometry.fireball(p, extent * .85F, rich ? 6 : 4).dome(.3F).lift(.1F)
                .palette(0xFFFCEB, 0xFFC873, 0xF57A2A, 0x7A2A10).life(300)
                .alpha(.55F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
        ring(p, radius, extent, 280, 1F, FxPalette.HEAT_CORE, FxPalette.EMBER, 1F);
        ring(p, radius * .7F, extent * .7F, 400, 1.3F, FxPalette.HEAT_EDGE, FxPalette.KUVA, .5F);
        KuvaFxGeometry.burst(p, extent * .8F, rich ? 11 : 6).color(FxPalette.HEAT_CORE).color2(FxPalette.EMBER)
                .alpha(.8F, FxCurve.HOLD_THEN_FADE).life(230).add();
        KuvaFxGeometry.flare(p).width(.7F * k, 6.2F * k, FxCurve.OUT_QUART)
                .color(0xFFFBEA).color2(FxPalette.EMBER).alpha(.5F, FxCurve.FADE_SQ).life(150).add();
        sparks(p, rich ? 10 : 5, k, 1.15F);
        skirt(p, extent, rich ? 14 : 7, DUST, 0x55504C, .62F);
        smoke(p, rich ? 5 : 3, extent * .36F, 0x9A8E86, 0x4A4648, 22, .07F, .62F);
    }

    // 怒雷：小而亮，四分之一秒收完，几乎不留烟。
    private static void slug(Vec3 p, float extent, float radius, float k, boolean rich) {
        KuvaFxGeometry.fireball(p, extent * .8F, rich ? 4 : 3).dome(.5F).lift(.12F)
                .palette(0xFFF6DC, 0xFFAE52, 0xF5521C, 0x7E200A).life(240)
                .alpha(.6F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
        ring(p, radius, extent, 230, .5F, FxPalette.EMBER, FxPalette.KUVA, .55F);
        KuvaFxGeometry.burst(p, extent * .7F, rich ? 7 : 4).color(FxPalette.HEAT_CORE).color2(FxPalette.HEAT_EDGE)
                .alpha(.75F, FxCurve.HOLD_THEN_FADE).life(200).add();
        sparks(p, rich ? 4 : 2, k, .9F);
        smoke(p, rich ? 2 : 1, extent * .3F, SOOT_RED, SOOT, 12, .05F, .5F);
    }

    // 葛拉特勒：空中一团黑烟裹着红芯，破片朝各个方向飞，烟团留在原地慢慢散。
    private static void flak(Vec3 p, float extent, float radius, float k, boolean rich) {
        KuvaFxGeometry.fireball(p, extent * .55F, 3).dome(-1F)
                .palette(0xFFE8D0, 0xFF7C4A, 0xE82C2C, FxPalette.KUVA_DEEP).life(200)
                .alpha(.62F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
        KuvaFxGeometry.ring(p).normal(KuvaFxGeometry.Normal.CAMERA)
                .radius(extent * .1F, extent, FxCurve.OUT_QUART).thick(extent * .08F, extent * .02F)
                .color(FxPalette.KUVA_HOT).color2(FxPalette.KUVA).alpha(.4F, FxCurve.FADE_SQ).rawAdditive(true).life(240).add();
        KuvaFxGeometry.burst(p, extent * .72F, rich ? 12 : 6).color(FxPalette.KUVA_PALE).color2(FxPalette.KUVA_HOT)
                .alpha(.78F, FxCurve.HOLD_THEN_FADE).life(240).add();
        int puffs = rich ? 4 : 2;
        for (int i = 0; i < puffs; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, h = RANDOM.nextDouble() * 2 - 1;
            double flat = Math.sqrt(1 - h * h), v = extent * .028;
            float size = extent * (.2F + .08F * RANDOM.nextFloat());
            KuvaParticles.mist(p.x, p.y, p.z).vel(Math.cos(a) * flat * v, h * v, Math.sin(a) * flat * v)
                    .drag(.82F).gravity(.0015F).size(size * .5F, size * 1.5F).color(0x4A3838).color2(0x222024)
                    .alpha(.74F).alphaCurve(FxCurve.HOLD_THEN_FADE).spin(i % 2 == 0 ? .04F : -.05F)
                    .life(22 + i * 2).spawn();
        }
    }

    // 压着地面推到伤害半径。镜头在圈里时终点跟着收，免得一道环糊住全屏。
    private static void ring(Vec3 p, float radius, float extent, int ms, float thick, int from, int to, float alpha) {
        float reach = Math.min(radius, extent * 1.4F);
        KuvaFxGeometry.ring(p.add(0, .06, 0)).normal(KuvaFxGeometry.Normal.UP)
                .radius(reach * .16F, reach, FxCurve.OUT_QUART).thick(thick, thick * .28F)
                .color(from).color2(to).alpha(alpha, FxCurve.FADE_SQ).rawAdditive(true).life(ms).add();
    }

    // 贴着地面往外推的一圈尘，停在伤害半径上。阻力 0.8 时总位移是初速的五倍。
    private static void skirt(Vec3 p, float extent, int count, int from, int to, float alpha) {
        double turn = RANDOM.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double a = turn + i * Math.PI * 2 / count;
            double v = extent * (.15 + .04 * RANDOM.nextDouble());
            KuvaParticles.mist(p.x + Math.cos(a) * extent * .18, p.y + .14, p.z + Math.sin(a) * extent * .18)
                    .vel(Math.cos(a) * v, .014, Math.sin(a) * v).drag(.8F)
                    .size(extent * .12F, extent * .34F).color(from).color2(to)
                    .alpha(alpha).alphaCurve(FxCurve.HOLD_THEN_FADE).spin(i % 2 == 0 ? .05F : -.06F)
                    .life(16 + i % 5).spawn();
        }
    }

    private static void embers(Vec3 p, int count, float extent, float k, int life) {
        double roll = RANDOM.nextDouble() * Math.PI * 2;
        for (int j = 0; j < count; j++) {
            double a = roll + j * 2.399963;
            double r = (.07 + .12 * RANDOM.nextDouble()) * extent;
            double dx = Math.cos(a) * r, dz = Math.sin(a) * r;
            double lift = (.04D + .16D * RANDOM.nextDouble()) * k;
            float cloud = (.32F + .21F * RANDOM.nextFloat()) * extent;
            KuvaParticles.mist(p.x + dx * .2, p.y + lift, p.z + dz * .2)
                    .vel(dx, lift, dz).drag(.74F).gravity(-.005F)
                    .size(cloud * .34F, cloud * 1.16F).color(0xD8562A).color2(0x2E2428)
                    .alpha(.78F).alphaCurve(FxCurve.HOLD_THEN_FADE).spin((j % 2 == 0 ? 1 : -1) * .116F)
                    .life(life + j % 6).spawn();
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

    private static void debris(Vec3 p, int count, float k, int hue) {
        double phase = RANDOM.nextDouble() * Math.PI;
        for (int i = 0; i < count; i++) {
            double angle = phase + i * 2.4D;
            double x = Math.cos(angle) * k, z = Math.sin(angle) * k;
            Vec3 foot = p.add(x * 0.61D, 0.12D * k, z * 0.61D);
            double lift = 0.12D + 0.17D * RANDOM.nextDouble();
            KuvaParticles.shard(foot.x, foot.y, foot.z).vel(x * 0.213D, lift * k, z * 0.213D)
                    .size(0.18F * k, 0.052F * k).color(hue).color2(FxPalette.CINDER)
                    .gravity(0.052F).drag(0.92F).spin(i % 2 == 0 ? 0.31F : -0.24F)
                    .alphaCurve(FxCurve.HOLD_THEN_FADE).life(8 + i).spawn();
            KuvaParticles.mote(foot.x, foot.y, foot.z).vel(x * 0.123D, lift * k * 0.7D, z * 0.123D)
                    .drag(0.94F).gravity(0.013F).color(FxPalette.MURMUR).color2(FxPalette.KUVA)
                    .size(0.114F * k, 0.027F).life(12 + i).spawn();
        }
    }

    private static void smoke(Vec3 center, int count, float reach, int from, int to, int life, float rise, float alpha) {
        double phase = RANDOM.nextDouble() * Math.PI;
        for (int i = 0; i < count; i++) {
            double a = phase + i * 2.4D;
            double dx = Math.cos(a) * reach, dz = Math.sin(a) * reach;
            double radius = .3 + .6 * RANDOM.nextDouble();
            double lift = rise * (.7 + .6 * RANDOM.nextDouble());
            KuvaParticles.mist(center.x + dx * radius, center.y + .1 + lift * 2, center.z + dz * radius)
                    .vel(dx * .03, lift, dz * .03).gravity(-.004F).drag(.9F)
                    .size(reach * .5F, reach * (.9F + .4F * RANDOM.nextFloat()))
                    .color(from).color2(to).spin(i % 2 == 0 ? .038F : -.054F)
                    .alpha(alpha).alphaCurve(FxCurve.HOLD_THEN_FADE).life(life + i).spawn();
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
