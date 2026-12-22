package pers.roinflam.kuvalich.client.fx.script;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.client.fx.BlastShapes;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;

/** 不带爆炸余迹的十二把枪：枪口那一下和飞行中的弹丸。 */
public final class KuvaShotFx {
    private static final RandomSource RANDOM = RandomSource.create();
    // 子弹一刻能飞二十格，等弹体露面人已经挨打了。快枪这一段直接从枪口连到准星。
    private static final double REACH = 14;
    private static final int STEEL_SMOKE = 0xB8B0AA, DARK_SMOKE = 0x5A5452;

    public enum Shot {
        KOHM(FxPalette.ACCENT, FxPalette.HEAT_EDGE, .95F, .055F, 0, 90),
        HEK(FxPalette.KUVA_HOT, FxPalette.KUVA, .95F, .075F, 0, 120),
        SOBEK(FxPalette.EMBER, FxPalette.HEAT_EDGE, .8F, .065F, 0, 100),
        BRAKK(0xFF9A5A, FxPalette.KUVA, 1.05F, .055F, 0, 90),
        // 弹片飞得慢，看得见一粒一粒的
        DRAKGOON(FxPalette.EMBER, 0xE8481E, .9F, .11F, .2F, 170),
        KARAK(FxPalette.EMBER, FxPalette.KUVA_HOT, .8F, .06F, 0, 80),
        HIND(FxPalette.KUVA_HOT, FxPalette.KUVA, .95F, .06F, 0, 90),
        QUARTAKK(FxPalette.ACCENT, FxPalette.EMBER, 1.1F, .055F, 0, 80),
        STUBBAS(FxPalette.KUVA, FxPalette.KUVA_DEEP, .85F, .06F, 0, 90),
        KRAKEN(FxPalette.EMBER, FxPalette.KUVA, .7F, .06F, 0, 90),
        CHAKKHURR(FxPalette.KUVA_HOT, FxPalette.KUVA, 1.25F, .12F, .22F, 260),
        SEER(0xF2E27A, 0xA8B84A, .7F, .1F, .3F, 200);

        final int main, edge;
        final float bore, width, head;
        final int span;

        Shot(int main, int edge, float bore, float width, float head, int span) {
            this.main = main;
            this.edge = edge;
            this.bore = bore;
            this.width = width;
            this.head = head;
            this.span = span;
        }
    }

    private KuvaShotFx() {
    }

    public static void round(Shot shot, Entity shell, boolean own) {
        KuvaFxGeometry.trail(shell).clear(!own ? 1.2 : shot.head > 0 ? 3.2 : REACH).width(shot.width).head(shot.head, FxPalette.HEAT_CORE)
                .span(shot.span).color(shot.main).color2(shot.edge).alphaFn(ms -> .9F).rawAdditive(true).add();
    }

    /** 只画本人第一人称的枪口。旁人看到的枪口火光由 TaCZ 画。 */
    public static void muzzle(Shot shot, Vec3 origin) {
        Minecraft mc = Minecraft.getInstance();
        Camera cam = KuvaFxDirector.camera();
        if (origin == null || cam == null || mc.player == null || cam.getEntity() != mc.player
                || !mc.options.getCameraType().isFirstPerson()) return;
        Vec3 eye = cam.getPosition(), forward = new Vec3(cam.getLookVector());
        double depth = origin.subtract(eye).dot(forward);
        if (depth < .2) return;
        float k = (float) Math.min(1.55, depth) * shot.bore;
        Vec3 lip = origin.add(forward.scale(.085));
        KuvaFxGeometry.flash(lip).radius(k * .26F, 12).core(FxPalette.HEAT_CORE).color(shot.main).color2(FxPalette.HEAT_EDGE)
                .alpha(.55F, FxCurve.FADE_SQ).life(80).add();
        if (EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.MINIMAL
                || mc.options.particles().get() == ParticleStatus.MINIMAL) return;
        boolean rich = EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.FULL
                && mc.options.particles().get() == ParticleStatus.ALL;
        double reach = depth + (shot.head > 0 ? 3.6 : REACH);
        if (mc.hitResult != null) reach = Math.min(reach, eye.distanceTo(mc.hitResult.getLocation()) - .09);
        double room = reach - depth;
        if (room < .3) return;
        Vec3 left = new Vec3(cam.getLeftVector()), up = new Vec3(cam.getUpVector()), tip = eye.add(forward.scale(reach));
        fire(shot, lip, forward, k);
        switch (shot) {
            case HEK, SOBEK, BRAKK, KOHM -> {
                pellets(shot, lip, tip, left, up, room, shot == Shot.KOHM ? 2 : rich ? 6 : 3, k);
                if (rich && shot != Shot.KOHM) smoke(lip, forward, left, 2, k, STEEL_SMOKE, 14);
            }
            case DRAKGOON -> {
                if (rich) {
                    smoke(lip, forward, left, 2, k, STEEL_SMOKE, 14);
                    embers(lip, forward, left, up, 7, k);
                }
            }
            case QUARTAKK -> {
                for (int i = 0; i < 4; i++) {
                    Vec3 side = left.scale(i % 2 == 0 ? .05 : -.05).add(up.scale(i < 2 ? .05 : -.05));
                    streak(shot, lip.add(side), tip.add(side.scale(2.2)), .2F * k, room);
                }
            }
            case CHAKKHURR -> {
                streak(shot, lip, tip, .6F * k, room);
                smoke(lip, forward, left, rich ? 6 : 3, k, STEEL_SMOKE, 26);
                if (rich) embers(lip, forward, left, up, 6, k);
            }
            case SEER -> {
                streak(shot, lip, tip, .6F * k, room);
                for (int i = 0; i < 2; i++) {
                    KuvaFxGeometry.ring(lip.add(forward.scale(.1 + i * .22))).normal(forward)
                            .radius(.34F * k * (1 - i * .35F), .06F * k, FxCurve.OUT_CUBIC).thick(.06F * k, .016F)
                            .color(FxPalette.HEAT_CORE).color2(shot.edge).alpha(.8F, FxCurve.FADE_SQ).life(150 + i * 50).add();
                }
            }
            case HIND, KARAK, STUBBAS, KRAKEN -> {
                streak(shot, lip, tip, .36F * k, room);
                if (rich && shot == Shot.KRAKEN) smoke(lip, forward, left, 1, k, STEEL_SMOKE, 14);
            }
        }
    }

    // 发光叠加的图元在大白天几乎看不出来，枪口火用和爆炸同一套实心的像素火。
    private static void fire(Shot shot, Vec3 lip, Vec3 forward, float k) {
        BlastShapes.Blast b = BlastShapes.blast(lip, k);
        switch (shot) {
            case HEK -> b.star(.3F, 45).jets(forward, 8, .8F, .55F, .2F, 105);
            case SOBEK -> b.star(.27F, 40).jets(forward, 7, .75F, .5F, .19F, 95);
            case BRAKK -> b.star(.28F, 40).jets(forward, 9, .6F, .85F, .17F, 85);
            case KOHM -> b.star(.24F, 40).jets(forward, 5, .7F, .5F, .15F, 75);
            case DRAKGOON -> b.star(.3F, 50).jets(forward, 10, .75F, .8F, .22F, 130).fire(3, .1F, .5F, .06F, .32F, 190, 20, 20, 1);
            case CHAKKHURR -> b.star(.3F, 60).jets(forward, 8, .85F, .6F, .2F, 130).fire(4, .14F, .4F, .12F, .34F, 260, 15, 30, 1);
            case SEER -> b.star(.3F, 60).tint(shot.main);
            case QUARTAKK -> b.star(.26F, 40).jets(forward, 4, .6F, .4F, .17F, 70);
            case HIND, KARAK -> b.star(.24F, 35).jets(forward, 4, .8F, .28F, .16F, 60);
            case STUBBAS, KRAKEN -> b.star(.22F, 35).jets(forward, 3, .7F, .45F, .16F, 60);
        }
        b.add();
    }

    private static void streak(Shot shot, Vec3 from, Vec3 to, float scale, double room) {
        KuvaFxGeometry.comet(from, to, 0).scale(scale).life((int) (44 + 6 * room)).color(FxPalette.HEAT_CORE).color2(shot.main)
                .alpha(.88F, FxCurve.HOLD_THEN_FADE).add();
    }

    private static void pellets(Shot shot, Vec3 lip, Vec3 tip, Vec3 left, Vec3 up, double room, int count, float k) {
        double phase = RANDOM.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double a = phase + i * 2.4, r = room * .06 * Math.sqrt((i + .2) / count);
            streak(shot, lip, tip.add(left.scale(r * Math.cos(a))).add(up.scale(r * Math.sin(a))), .3F * k, room * (1 - .08 * (i % 3)));
        }
    }

    private static void smoke(Vec3 lip, Vec3 forward, Vec3 left, int count, float k, int rgb, int life) {
        for (int i = 0; i < count; i++) {
            Vec3 at = lip.add(forward.scale(.1 + .09 * i));
            double side = (i % 2 == 0 ? 1 : -1) * (.012 + RANDOM.nextDouble() * .016);
            KuvaParticles.mist(at.x, at.y, at.z)
                    .vel(forward.x * .07 + left.x * side, forward.y * .07 + .012 + left.y * side, forward.z * .07 + left.z * side)
                    .drag(.84F).size(.16F * k, .55F * k).color(rgb).color2(DARK_SMOKE).alpha(.3F)
                    .alphaCurve(FxCurve.HOLD_THEN_FADE).spin(i % 2 == 0 ? .05F : -.04F).life(life - i % 3 * 2).spawn();
        }
    }

    private static void embers(Vec3 lip, Vec3 forward, Vec3 left, Vec3 up, int count, float k) {
        for (int i = 0; i < count; i++) {
            Vec3 v = forward.scale(.16 + RANDOM.nextDouble() * .12).add(left.scale((RANDOM.nextDouble() - .5) * .16))
                    .add(up.scale((RANDOM.nextDouble() - .3) * .12));
            KuvaParticles.spark(lip.x, lip.y, lip.z).vel(v.x, v.y, v.z).drag(.88F).gravity(.04F).size(.22F * k, .03F)
                    .color(FxPalette.HEAT_CORE).color2(FxPalette.HEAT_EDGE).life(7 + RANDOM.nextInt(5))
                    .orient(KuvaParticles.Orient.VELOCITY).spawn();
        }
    }
}
