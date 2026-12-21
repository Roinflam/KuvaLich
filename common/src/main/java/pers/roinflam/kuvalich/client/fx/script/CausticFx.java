package pers.roinflam.kuvalich.client.fx.script;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.FxTimeline;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.init.KuvaLichSounds;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;

public final class CausticFx {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final int ACID = 0xB4E636, PALE = 0xF1FFA6, DEEP = 0x5C8C1A, SLUDGE = 0x3A5412, FUME = 0x9A5CC4;
    private static final float HALF_WIDTH = 1.5F;
    // 逻辑上伤害是瞬发的，波只是给人看；十二格走半秒不到，再慢就和扣血对不上了。
    private static final double SPEED = 26;

    private CausticFx() {
    }

    public static void wave(KuvaFxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 end = p.pos();
        double dist = KuvaFxDirector.camDist(end);
        if (dist > KuvaFxDirector.LOD_CULL_DIST) return;
        Entity who = p.entityId() >= 0 ? mc.level.getEntity(p.entityId()) : null;
        float radius = p.a / 100F;
        int poolMs = p.b * 50;
        EffectsDisplayConfig.Intensity intensity = EffectsDisplayConfig.intensity();
        ParticleStatus particles = mc.options.particles().get();
        boolean minimal = intensity == EffectsDisplayConfig.Intensity.MINIMAL || particles == ParticleStatus.MINIMAL;
        boolean rich = !minimal && intensity == EffectsDisplayConfig.Intensity.FULL && particles == ParticleStatus.ALL
                && dist < KuvaFxDirector.LOD_CORE_DIST;

        Vec3 path = who == null ? Vec3.ZERO : end.subtract(who.position());
        double length = path.length();
        int travel = 0;
        if (length >= 1) {
            Vec3 step = path.scale(1 / length);
            Vec3 from = who.position().add(step.scale(.9));
            Vec3 side = new Vec3(-step.z, 0, step.x);
            travel = (int) (length / SPEED * 1000);
            int flight = travel;
            float glow = minimal ? .5F : .82F;
            KuvaFxGeometry.wave(from, end, HALF_WIDTH, travel).tall(minimal ? 1F : 1.45F).crest(PALE)
                    .color(ACID).color2(DEEP).alphaFn(ms -> glow * Mth.clamp((flight + 200 - ms) / 200F, 0F, 1F))
                    .rawAdditive(true).life(travel + 200).tier(FxTier.B).core().add();
            if (!minimal) {
                FxTimeline run = KuvaFxDirector.start("caustic wave", from, FxTier.B);
                Vec3 sweep = end.subtract(from);
                run.every(0, travel, 50, ms -> churn(from.add(sweep.scale(ms / (double) Math.max(1, flight))), step, side, rich));
            }
        }
        if (radius <= 0 || poolMs <= 0) return;
        Vec3 floor = end.add(0, .03, 0);
        int land = travel;
        FxTimeline pool = KuvaFxDirector.start("caustic pool", floor, FxTier.B);
        pool.at(land, () -> splash(floor, radius, poolMs - land, minimal, rich));
        pool.sound(land, KuvaLichSounds.ELEMENT_CORROSION_PROC.get(), SoundSource.PLAYERS, .8F, .82F);
        if (!minimal) {
            pool.every(land + 250, poolMs - 500, rich ? 150 : 300, ms -> simmer(floor, radius, rich));
        }
        pool.until(poolMs);
    }

    private static void churn(Vec3 head, Vec3 step, Vec3 side, boolean rich) {
        int puffs = rich ? 3 : 2;
        for (int i = 0; i < puffs; i++) {
            double s = (i + .5) / puffs * 2 - 1 + (RANDOM.nextDouble() - .5) * .4;
            Vec3 at = head.add(side.scale(s * HALF_WIDTH * .85));
            KuvaParticles.mist(at.x, at.y + .35, at.z)
                    .vel(step.x * .1, .02 + RANDOM.nextDouble() * .02, step.z * .1).drag(.86F)
                    .size(.7F, 1.5F).color(ACID).color2(DEEP).alpha(.5F).alphaCurve(FxCurve.HOLD_THEN_FADE)
                    .spin(i % 2 == 0 ? .04F : -.05F).life(13 + RANDOM.nextInt(5)).tier(FxTier.B).spawn();
        }
        // 波过之后地上只留一层很快就干的湿痕，免得让人以为整条路都还在伤人
        Vec3 wet = head.add(side.scale((RANDOM.nextDouble() - .5) * HALF_WIDTH * 1.5));
        KuvaParticles.splat(wet.x, wet.y + .02, wet.z).color(SLUDGE).alpha(.6F)
                .size(.9F, 1.3F).life(22).tier(FxTier.B).spawn();
        int drops = rich ? 3 : 1;
        for (int i = 0; i < drops; i++) {
            double s = RANDOM.nextDouble() * 2 - 1;
            Vec3 at = head.add(side.scale(s * HALF_WIDTH));
            KuvaParticles.drop(at.x, at.y + .5, at.z)
                    .vel(step.x * .22 + side.x * s * .1, .16 + RANDOM.nextDouble() * .12, step.z * .22 + side.z * s * .1)
                    .color(PALE).color2(ACID).size(.11F, .08F).life(24).tier(FxTier.B).spawn();
        }
    }

    private static void splash(Vec3 floor, float radius, int ms, boolean minimal, boolean rich) {
        int fade = Math.min(600, ms / 3);
        KuvaFxGeometry.puddle(floor, radius).rim(ACID).color(DEEP)
                .alphaFn(age -> .62F * Mth.clamp((ms - age) / fade, 0F, 1F))
                .rawAdditive(true).life(ms).tier(FxTier.B).core().add();
        KuvaFxGeometry.ring(floor.add(0, .05, 0)).normal(KuvaFxGeometry.Normal.UP)
                .radius(radius * .2F, radius, FxCurve.OUT_QUART).thick(.5F, .12F)
                .color(PALE).color2(ACID).alpha(.85F, FxCurve.FADE_SQ).rawAdditive(true).life(300).tier(FxTier.B).add();
        if (minimal) return;
        int ticks = ms / 50;
        int blots = rich ? 11 : 6;
        double turn = RANDOM.nextDouble() * Math.PI * 2;
        for (int i = 0; i < blots; i++) {
            double a = turn + i * 2.399963;
            double r = radius * .78 * Math.sqrt((i + .4) / blots);
            float size = radius * (.5F + .2F * RANDOM.nextFloat());
            KuvaParticles.splat(floor.x + Math.cos(a) * r, floor.y, floor.z + Math.sin(a) * r)
                    .color(i % 3 == 0 ? DEEP : SLUDGE).alpha(.72F).size(size * .6F, size)
                    .sizeCurve(FxCurve.OUT_QUART).life(ticks - RANDOM.nextInt(8)).tier(FxTier.B).spawn();
        }
        int drops = rich ? 12 : 6;
        for (int i = 0; i < drops; i++) {
            double a = turn + i * Math.PI * 2 / drops;
            double v = .1 + RANDOM.nextDouble() * .12;
            KuvaParticles.drop(floor.x + Math.cos(a) * .4, floor.y + .3, floor.z + Math.sin(a) * .4)
                    .vel(Math.cos(a) * v, .22 + RANDOM.nextDouble() * .16, Math.sin(a) * v)
                    .color(PALE).color2(ACID).size(.13F, .09F).life(26).tier(FxTier.B).spawn();
        }
        for (int i = 0; i < (rich ? 5 : 3); i++) {
            double a = turn + i * 1.7;
            KuvaParticles.mist(floor.x + Math.cos(a) * radius * .4, floor.y + .4, floor.z + Math.sin(a) * radius * .4)
                    .vel(Math.cos(a) * .05, .03, Math.sin(a) * .05).drag(.9F)
                    .size(1F, 2.1F).color(ACID).color2(DEEP).alpha(.42F).alphaCurve(FxCurve.HOLD_THEN_FADE)
                    .spin(.03F).life(22).tier(FxTier.B).spawn();
        }
    }

    private static void simmer(Vec3 floor, float radius, boolean rich) {
        for (int i = 0; i < (rich ? 2 : 1); i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, r = radius * .88 * Math.sqrt(RANDOM.nextDouble());
            KuvaParticles.bubble(floor.x + Math.cos(a) * r, floor.y + .06, floor.z + Math.sin(a) * r)
                    .vel(0, .012 + RANDOM.nextDouble() * .012, 0).color(i == 0 ? PALE : ACID)
                    .size(.14F + RANDOM.nextFloat() * .1F, .2F).life(10 + RANDOM.nextInt(8)).tier(FxTier.B).spawn();
        }
        if (RANDOM.nextInt(rich ? 2 : 4) == 0) {
            double a = RANDOM.nextDouble() * Math.PI * 2, r = radius * .7 * Math.sqrt(RANDOM.nextDouble());
            KuvaParticles.mist(floor.x + Math.cos(a) * r, floor.y + .25, floor.z + Math.sin(a) * r)
                    .vel(0, .028, 0).drag(.95F).size(.5F, 1.3F).color(DEEP).color2(FUME).alpha(.26F)
                    .alphaCurve(FxCurve.HOLD_THEN_FADE).spin(.02F).life(26).tier(FxTier.B).spawn();
        }
    }
}
