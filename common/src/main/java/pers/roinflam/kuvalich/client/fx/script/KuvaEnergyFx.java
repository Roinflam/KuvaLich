package pers.roinflam.kuvalich.client.fx.script;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.base.entity.KuvaRangedGoal;
import pers.roinflam.kuvalich.client.model.KuvaRangedPose;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaCluster;
import pers.roinflam.kuvalich.fx.ZarrPattern;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class KuvaEnergyFx {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Long2LongOpenHashMap LAST = new Long2LongOpenHashMap();
    private static final KuvaCluster.Flashes FLASHES = new KuvaCluster.Flashes();
    private static Function<Camera, Vec3> emitter = camera -> null;
    private static Consumer<KuvaFxPacket> sound = packet -> {};
    private static Function<Vec3, KuvaBlastFx.Style> shellAt = point -> null;
    private static final Vec3[] MAIN_AT = new Vec3[6];
    private static final KuvaBlastFx.Style[] MAIN_STYLE = new KuvaBlastFx.Style[6];
    private static final long[] MAIN_MS = new long[6];
    private static final int[] CHILD_COUNT = new int[MAIN_AT.length];
    private static int mains;
    private static KuvaBlastFx.Style heard;
    private static int childIndex;
    private static final int AMBER = FxPalette.EMBER;
    private static final int[] MAIN_SHELL = new int[MAIN_AT.length];
    private static long tick;
    private static int blasts, beams;
    private static int mainHit, forkA, forkB;
    private static long beamHitMs = -1000;

    static boolean localBeamHit(int victimId) {
        if (victimId < 0) return false;
        long elapsed = KuvaFxDirector.clockMs() - beamHitMs;
        return elapsed >= 0 && elapsed <= 150
                && (mainHit == victimId + 1 || forkA == victimId + 1 || forkB == victimId + 1);
    }

    private KuvaEnergyFx() {
    }

    public static void setEmitter(Function<Camera, Vec3> origin) {
        emitter = origin;
    }

    public static void setImpactSound(Consumer<KuvaFxPacket> listener) {
        sound = listener;
    }

    public static void setShellSource(Function<Vec3, KuvaBlastFx.Style> lookup) {
        shellAt = lookup;
    }

    /** 落点声音回调里用：这一包对应哪种爆炸。认不出时为空。 */
    public static KuvaBlastFx.Style heard() {
        return heard;
    }

    public static int childIndex() {
        return childIndex;
    }

    public static void launch(boolean barrage) {
        launch(barrage, KuvaBlastFx.Style.CANNON);
    }

    /** 只画从手持模型接到世界投射物的一小段，远处的弹道与命中仍由 TaCZ 决定。 */
    public static void launch(boolean barrage, KuvaBlastFx.Style style) {
        Minecraft mc = Minecraft.getInstance();
        Camera cam = KuvaFxDirector.camera();
        if (cam == null || mc.player == null || cam.getEntity() != mc.player || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        Vec3 origin = emitter.apply(cam);
        if (origin == null) return;
        Vec3 eye = cam.getPosition();
        Vec3 forward = new Vec3(cam.getLookVector());
        double depth = origin.subtract(eye).dot(forward);
        if (depth < 0.2D) return;
        float k = (float) Math.min(1.55D, depth);
        boolean minimal = EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.MINIMAL
                || mc.options.particles().get() == ParticleStatus.MINIMAL;
        boolean rich = EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.FULL
                && mc.options.particles().get() == ParticleStatus.ALL;
        Vec3 lip = origin.add(forward.scale(0.085D));
        // 炮弹和火箭口径大，其余几把枪口那一下收小，连射时不挡准星。
        float bore = barrage ? 0.8F : switch (style) {
            case CANNON -> 1F;
            case ROCKET -> 1.15F;
            case BOW -> 0.4F;
            case GRENADE -> 0.75F;
            case SLUG -> 0.6F;
            case FLAK -> 0.5F;
        };
        int hue = style == KuvaBlastFx.Style.BOW || style == KuvaBlastFx.Style.FLAK ? FxPalette.KUVA_HOT : AMBER;
        KuvaFxGeometry.flash(lip).radius(k * 0.132F * bore, 14)
                .core(FxPalette.HEAT_CORE).color(hue).color2(FxPalette.HEAT_EDGE)
                .alpha(0.74F, FxCurve.FADE_SQ).life(barrage || style.rapid() ? 95 : 126).add();
        if (minimal) return;
        double reach = depth + 3.9D;
        if (mc.hitResult != null) {
            reach = Math.min(reach, eye.distanceTo(mc.hitResult.getLocation()) - 0.09D);
        }
        if (reach <= depth + 0.28D) return;
        Vec3 tip = eye.add(forward.scale(reach));
        Vec3 dir = tip.subtract(lip).normalize();
        double span = reach - depth;
        int life = (int) (35 + 12 * span);
        if (!barrage) {
            KuvaFxGeometry.comet(lip, tip, 0.009F * (float) span).scale(0.53F * k * bore).life(life)
                    .color(FxPalette.HEAT_CORE).color2(hue).alpha(0.91F, FxCurve.HOLD_THEN_FADE).add();
            // 拖尾从第二个端点开始画。让它跟在弹头后面，空中只留一次余烬。
            if (!style.rapid()) KuvaFxGeometry.tether(tip, lip).draw(0, 0, 3 * life).width(0.067F * k * bore)
                    .color(hue).color2(FxPalette.HEAT_EDGE).alpha(0.57F, FxCurve.HOLD_THEN_FADE)
                    .life(life + 42).add();
        } else {
            Vec3 left = new Vec3(cam.getLeftVector()), up = new Vec3(cam.getUpVector());
            int count = rich ? 10 : 5;
            double phase = RANDOM.nextDouble() * Math.PI * 2;
            for (int i = 0; i < count; i++) {
                // 一条压中线，其余在椭圆截面上散开，远近错开半拍。
                double angle = phase + i * 2.4D;
                double radius = span * 0.148D * Math.sqrt((double) i / (count - 1));
                Vec3 end = tip.add(left.scale(radius * Math.cos(angle))).add(up.scale(radius * 0.72D * Math.sin(angle)));
                KuvaFxGeometry.comet(lip, end, 0).scale((i == 0 ? 0.215F : 0.143F) * k)
                        .life(life - i % 4 * 6).color(FxPalette.HEAT_CORE).color2(FxPalette.HEAT_EDGE)
                        .alpha(0.88F, FxCurve.HOLD_THEN_FADE).add();
            }
        }
        if (rich && !style.rapid() && style != KuvaBlastFx.Style.BOW) {
            Vec3 center = lip.add(dir.scale(Math.min(0.32D, span * 0.42D)));
            Vec3 lateral = new Vec3(cam.getLeftVector());
            for (int i = -1; i <= 1; i++) {
                Vec3 jet = dir.scale(i == 0 ? 0.135D : 0.074D).add(lateral.scale(i * 0.046D));
                KuvaParticles.mist(center.x, center.y, center.z)
                        .vel(jet.x, jet.y + 0.017D, jet.z).drag(0.82F).size(0.125F * k, 0.42F * k)
                        .color(i == 0 ? AMBER : FxPalette.HEAT_SMOKE).color2(FxPalette.CINDER).alpha(0.17F)
                        .spin(0.047F * i).life(i == 0 ? 5 : 8).spawn();
            }
        }
    }

    public static boolean takeFlash(Level level, Vec3 point) {
        return FLASHES.take(System.identityHashCode(level), level.getGameTime(), point);
    }

    static void play(KuvaFxPacket p) {
        ZarrPattern fan = null;
        if (p.fx == FxId.ZARR_SPLIT.id) {
            fan = new ZarrPattern(p.a, p.b);
            // 下面的主爆和音效仍用负千分格半径，落差数据只交给弹道。
            p = new KuvaFxPacket(FxId.KUVA_ENERGY.id, p.entity, p.x, p.y, p.z, -Math.round(fan.radius() * 1000), 0);
        }
        Minecraft mc = Minecraft.getInstance();
        Camera cam = KuvaFxDirector.camera();
        if (mc.level != null && cam != null && (p.a == KuvaRangedGoal.WINDUP || p.a == KuvaRangedGoal.CAST
                || p.a == KuvaRangedGoal.CANCEL || p.a == KuvaRangedGoal.BURST)) {
            if (mc.level.getEntity(p.entityId()) instanceof AbstractKuva mob) ranged(p, mob, cam);
            return;
        }
        if (mc.level == null || cam == null || (p.a > 4 && ((p.a & 3) != 2 || p.a > 50))) {
            return;
        }
        Vec3 end = p.pos();
        double dist = cam.getPosition().distanceTo(end);
        if (dist > KuvaFxDirector.LOD_CULL_DIST || !allow(p, mc.level.getGameTime())) {
            return;
        }
        long now = KuvaFxDirector.clockMs();
        KuvaBlastFx.Style style = null;
        boolean overlap = false;
        if (p.a <= 0) {
            style = shellAt.apply(end);
            if (fan != null) {
                style = KuvaBlastFx.Style.CANNON;
                double gap = fan.radius() * .32;
                for (int i = 0; i < MAIN_AT.length; i++) {
                    if (MAIN_SHELL[i] > 0 && MAIN_AT[i] != null && now >= MAIN_MS[i] && now - MAIN_MS[i] < 95
                            && MAIN_AT[i].distanceToSqr(end) < gap * gap) {
                        overlap = true;
                        break;
                    }
                }
            }
            int slot = mains;
            mains = (mains + 1) % MAIN_AT.length;
            CHILD_COUNT[slot] = 0;
            MAIN_AT[slot] = end;
            MAIN_SHELL[slot] = p.entity;
            MAIN_STYLE[slot] = style;
            MAIN_MS[slot] = now;
        } else if (p.a == 1) {
            // 同时打出的主炮会落在一起，按弹体编号归并各自的三次子爆。
            double best = p.entity > 0 ? Double.POSITIVE_INFINITY : 14 * 14;
            int parent = -1;
            for (int i = 0; i < MAIN_AT.length; i++) {
                if (MAIN_AT[i] == null || MAIN_SHELL[i] != p.entity || now - MAIN_MS[i] > 1500) continue;
                double gap = MAIN_AT[i].distanceToSqr(end);
                if (gap < best) {
                    best = gap;
                    style = MAIN_STYLE[i];
                    parent = i;
                }
            }
            if (parent >= 0) childIndex = ++CHILD_COUNT[parent];
        }
        heard = style;
        try {
            sound.accept(p);
        } finally {
            heard = null;
            childIndex = 0;
        }
        ParticleStatus particles = mc.options.particles().get();
        EffectsDisplayConfig.Intensity intensity = EffectsDisplayConfig.intensity();
        boolean minimal = intensity == EffectsDisplayConfig.Intensity.MINIMAL || particles == ParticleStatus.MINIMAL;
        boolean rich = !minimal && intensity == EffectsDisplayConfig.Intensity.FULL
                && particles == ParticleStatus.ALL && dist < KuvaFxDirector.LOD_CORE_DIST;
        if (p.a < 2) {
            float radius = p.a <= 0 ? KuvaCluster.radius(p.b, p.a)
                    : p.b > 0 ? Math.min(24F, p.b / 100F) : KuvaCluster.CHILD_RADIUS;
            // 认不出是哪把枪打的（别的爆炸武器、弹体已经不在视野里）按榴弹那套中性的画。
            KuvaBlastFx.Style look = style != null ? style
                    : p.a <= 0 ? KuvaBlastFx.Style.GRENADE : KuvaBlastFx.Style.CANNON;
            boolean drawn = dist >= 0.42D && (p.a <= 0 ? KuvaBlastFx.main(look, end, radius, dist, minimal, rich, overlap)
                    : KuvaBlastFx.child(look, end, radius, dist, minimal, rich));
            if (drawn && p.a <= 0) {
                FLASHES.mark(System.identityHashCode(mc.level), mc.level.getGameTime(), end);
            }
            if (fan != null && !minimal && dist >= 0.65 && dist < 48) {
                float scale = Math.min(1F, (float) dist / 3.6F) * (float) Math.sqrt(radius / KuvaCluster.MAIN_RADIUS);
                for (int i = 0; i < KuvaCluster.COUNT; i++) {
                    Vec3 target = fan.destination(end, i);
                    if (target.distanceToSqr(end) < 0.0225) continue;
                    KuvaFxGeometry.comet(end, target, fan.rise(i)).shell().scale(scale).core()
                            .life(fan.ticks(i) * 50).color(AMBER).color2(FxPalette.KUVA)
                            .alphaFn(age -> 1F).rawAdditive(true).add();
                }
            } else if (p.a <= 0 && !minimal && dist >= 0.65 && dist < KuvaFxDirector.LOD_CORE_DIST) {
                boolean bow = look == KuvaBlastFx.Style.BOW;
                for (int i = 0; i < KuvaCluster.COUNT; i++) {
                    Vec3 destination = KuvaCluster.destination(end, p.b, i, radius);
                    float reach = (float) end.subtract(destination).horizontalDistance();
                    if (reach < 0.15F) continue;
                    float size = Math.min(1.0F, (float) dist / 3.6F) * (float) Math.sqrt(radius / KuvaCluster.MAIN_RADIUS);
                    float rise = KuvaCluster.rise(i, reach, radius) * (bow ? 1.9F : 1F);
                    KuvaFxGeometry.comet(end, destination, rise).filament()
                            .scale((i == 0 ? 2.13F : i == 1 ? 1.68F : 1.93F) * size * (bow ? .8F : 1F))
                            .life(KuvaCluster.delay(i) * 50)
                            .color(FxPalette.HEAT_CORE).color2(bow ? FxPalette.KUVA : i == 2 ? AMBER : FxPalette.HEAT_EDGE)
                            .alpha(1.0F, FxCurve.HOLD_THEN_FADE).rawAdditive(true).add();
                }
            }
        } else if (p.a == 4) {
            scatter(end, cam, dist, minimal, rich);
        } else {
            Entity from = p.b > 0 ? mc.level.getEntity(p.b - 1) : null;
            if (p.entity > 0) {
                if (p.a != 3 && from != null && from == mc.player) {
                    mainHit = p.entity;
                    forkA = forkB = 0;
                    beamHitMs = KuvaFxDirector.clockMs();
                } else if (p.a == 3 && p.b == mainHit) {
                    if (forkA == 0) forkA = p.entity;
                    else forkB = p.entity;
                }
            }
            beam(from, end, cam, p.a == 3, (p.a >>> 2) / 12F, dist, minimal, rich, p.entity);
        }
    }

    private static void ranged(KuvaFxPacket p, AbstractKuva mob, Camera cam) {
        var variants = KuvaRangedGoal.Style.values();
        if (p.b < 0 || p.b >= variants.length) return;
        var style = variants[p.b];
        KuvaRangedPose.cue(mob, p.a, style, p.pos());
        Vec3 end = p.pos();
        if (p.a == KuvaRangedGoal.CANCEL || cam.getPosition().distanceToSqr(end) > 48 * 48) return;
        boolean cannon = style == KuvaRangedGoal.Style.ZARR;
        boolean microwave = style == KuvaRangedGoal.Style.NUKOR;
        int hue = microwave ? FxPalette.KUVA : cannon ? FxPalette.HEAT_EDGE : FxPalette.TECH;
        Vec3 chest = mob.position().add(0, mob.getBbHeight() * 0.73, 0);
        Vec3 ahead = end.subtract(chest).normalize();
        Vec3 fallback = chest.add(ahead.scale(0.91)).add(-ahead.z * 0.27, 0, ahead.x * 0.27);
        Vec3 lip = KuvaRangedPose.tip(mob, fallback);
        boolean minimal = EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.MINIMAL
                || Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
        if (p.a == KuvaRangedGoal.WINDUP) {
            int duration = style.anticipation * 50;
            KuvaFxGeometry.ring(lip).anchor(() -> KuvaRangedPose.tip(mob, fallback))
                    .normal(ahead).radius(cannon ? 0.56F : 0.36F, 0.09F, FxCurve.IN_OUT_CUBIC)
                    .thick(0.042F, 0.074F).color(hue).color2(microwave ? FxPalette.KUVA_DEEP : FxPalette.MURMUR)
                    .alpha(0.90F, FxCurve.HOLD_THEN_FADE).life(duration).add();
            if (!minimal) KuvaFxGeometry.glow(lip).anchor(() -> KuvaRangedPose.tip(mob, fallback))
                    .size(0.12F, 0.63F, FxCurve.IN_CUBIC)
                    .color(hue).color2(FxPalette.HEAT_CORE).alpha(0.76F, FxCurve.HOLD_THEN_FADE).life(duration).add();
            return;
        }
        sound.accept(p);
        double distance = end.distanceTo(cam.getPosition());
        if (p.a == KuvaRangedGoal.BURST) {
            KuvaBlastFx.child(KuvaBlastFx.Style.CANNON, end, 2.35F, distance, minimal, !minimal && distance < 18);
            return;
        }
        // 避开第一人称近裁面，玩家中招时也能看见起手方位。
        Vec3 tip = end.subtract(ahead.scale(distance < 1.5 ? 1.25 : 0.10));
        KuvaFxGeometry.flash(lip).radius(cannon ? 0.58F : 0.32F, 24).core(FxPalette.HEAT_CORE)
                .color(hue).color2(FxPalette.KUVA).alpha(0.81F, FxCurve.FADE_SQ).life(175).add();
        if (microwave) {
            KuvaFxGeometry.nukor(mob, 0, lip, tip, () -> KuvaRangedPose.tip(mob, fallback), 0.8F, 285, minimal);
            if (!minimal) sparks(tip, 5);
            return;
        }
        KuvaFxGeometry.tether(lip, tip).draw(0, 0, cannon ? 115 : 58).width(0.064F)
                .color(FxPalette.HEAT_CORE).color2(hue).alpha(0.9F, FxCurve.HOLD_THEN_FADE)
                .life(166).add();
        if (!minimal) KuvaFxGeometry.comet(lip, tip, cannon ? 0.44F : 0F).scale(cannon ? 0.85F : 0.42F)
                .color(hue).color2(FxPalette.HEAT_CORE).life(cannon ? KuvaRangedGoal.FLIGHT_TICKS * 50 : 72).add();
    }

    private static boolean allow(KuvaFxPacket p, long now) {
        if (tick != now) {
            tick = now;
            beams = blasts = 0;
            if (LAST.size() > 128) {
                LAST.clear();
            }
        }
        boolean ray = p.a >= 2 && p.a != 4;
        if (ray ? beams >= 12 : blasts >= 6) {
            return false;
        }
        // 连锁按两端合并，延时小爆按落点区分，不把同一批的不同落点吞掉。
        long key = ray ? (long) p.b << 32 | (p.entity & 0xFFFFFFFFL) : p.entity;
        if (!ray || p.entity == 0) {
            key = ((key * 31 + Float.floatToIntBits(p.x)) * 31 + Float.floatToIntBits(p.y)) * 31 + Float.floatToIntBits(p.z);
        }
        key = key * 64 + p.a;
        long ms = KuvaFxDirector.clockMs();
        long elapsed = ms - LAST.getOrDefault(key, -1000L);
        if (elapsed >= 0 && elapsed < (ray ? 40 : 80)) {
            return false;
        }
        LAST.put(key, ms);
        if (ray) {
            beams++;
        } else {
            blasts++;
        }
        return true;
    }

    private static void scatter(Vec3 end, Camera cam, double dist, boolean minimal, boolean rich) {
        if (dist <= 0.5D || dist >= KuvaFxDirector.LOD_CORE_DIST) return;
        Vec3 face = end.lerp(cam.getPosition(), Math.min(0.22D, 0.45D / dist));
        float k = Math.min(1.0F, (float) dist / 2.6F);
        KuvaFxGeometry.flash(face).radius(0.48F * k, 18).core(FxPalette.HEAT_CORE).color(AMBER)
                .color2(FxPalette.HEAT_EDGE).alpha(0.77F, FxCurve.FADE_SQ).life(149).add();
        if (minimal) return;
        // 服务端一簇只发一个接触点，细碎的火丝从这个点散开。
        KuvaFxGeometry.burst(face, 1.36F * k, rich ? 13 : 6).color(FxPalette.MURMUR)
                .color2(FxPalette.HEAT_EDGE).alpha(0.89F, FxCurve.HOLD_THEN_FADE)
                .rawAdditive(rich).life(235).add();
        if (rich) {
            Vec3 left = new Vec3(cam.getLeftVector()), up = new Vec3(cam.getUpVector());
            Vec3[] fan = new Vec3[5];
            double roll = RANDOM.nextDouble() * Math.PI;
            for (int i = 0; i < fan.length; i++) {
                double a = roll + i * 2.4D;
                double r = (0.36D + 0.16D * i) * k;
                fan[i] = face.add(left.scale(r * Math.cos(a))).add(up.scale(0.68D * r * Math.sin(a)));
            }
            KuvaFxGeometry.tether(face, fan).width(0.056F * k).snap(-1, 28)
                    .color(FxPalette.HEAT_CORE).color2(AMBER).alpha(0.82F, FxCurve.FADE_SQ).life(143).add();
            KuvaFxGeometry.glow(face).size(0.29F * k, 1.27F * k, FxCurve.OUT_CUBIC)
                    .color(AMBER).color2(FxPalette.KUVA).alpha(0.53F, FxCurve.FADE_SQ).life(241).add();
        }
    }

    private static void beam(Entity from, Vec3 end, Camera cam, boolean fork, float heat, double dist,
                             boolean minimal, boolean rich, int contact) {
        int hue = FxPalette.KUVA;
        if (from != null) {
            Vec3 start = fork ? from.getBoundingBox().getCenter()
                    : from.position().add(0.0D, from.getBbHeight() * 0.74D, 0.0D);
            Minecraft mc = Minecraft.getInstance();
            Supplier<Vec3> muzzle = null;
            if (!fork && from == mc.player && mc.options.getCameraType().isFirstPerson()) {
                double side = mc.player.getMainArm() == HumanoidArm.LEFT ? 0.21D : -0.21D;
                muzzle = () -> {
                    Vec3 point = emitter.apply(cam);
                    return point != null ? point : cam.getPosition().add(new Vec3(cam.getLookVector()).scale(1.25D))
                            .add(new Vec3(cam.getLeftVector()).scale(side)).add(new Vec3(cam.getUpVector()).scale(-0.27D));
                };
                start = muzzle.get();
            }
            double len = start.distanceTo(end);
            if (len > 0.15D && len <= (fork ? 12.0D : 33.0D)) {
                // 持续照射偶尔隔三刻才收到下一包，主束与分叉一起续亮。
                KuvaFxGeometry.nukor(from, fork ? contact : 0, start, end, muzzle, heat, 218, minimal);
            }
        }
        if (minimal || dist < 0.60D) {
            return;
        }
        // 命中包给的是实体中心。只将光斑向可见外沿推，束流与连锁端点保持相接。
        float offset = contact > 0 ? 0.43F : 0.035F;
        float size = (fork ? 0.57F : 0.65F + heat * 0.39F) * Math.min(1.0F, (float) dist / 2.4F);
        KuvaFxGeometry.glow(end).surface(offset).size(size, 0.09F, FxCurve.OUT_CUBIC)
                .color(hue).color2(FxPalette.KUVA_DEEP)
                .alpha(fork ? 0.74F : 0.84F, FxCurve.FADE_SQ).life(fork ? 182 : 216 + (int) (heat * 95)).add();
        Vec3 face = end.add(cam.getPosition().subtract(end).normalize().scale(offset));
        sparks(face, fork ? 2 : rich ? 4 : 3);
        if (rich) KuvaFxGeometry.burst(face, fork ? 0.68F : 0.94F, fork ? 4 : 8)
                .color(0xFF263A).color2(FxPalette.KUVA_DEEP)
                .alpha(0.96F, FxCurve.HOLD_THEN_FADE).life(fork ? 144 : 177).rawAdditive(true).add();
        if (rich) {
            KuvaFxGeometry.ring(end).surface(offset).normal(KuvaFxGeometry.Normal.CAMERA)
                    .radius(0.036F, size * 0.47F, FxCurve.OUT_QUART).thick(0.048F, 0.009F)
                    .color(FxPalette.KUVA).color2(FxPalette.KUVA_DEEP).alpha(0.65F, FxCurve.FADE_SQ).life(163).add();
        }
    }

    private static void sparks(Vec3 p, int count) {
        double phase = RANDOM.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double a = phase + i * 2.4;
            double speed = 0.09 + RANDOM.nextDouble() * 0.17;
            KuvaParticles.spark(p.x, p.y, p.z).vel(Math.cos(a) * speed, RANDOM.nextDouble() * 0.42 - 0.09, Math.sin(a) * speed)
                    .drag(0.83F).gravity(0.035F).size(0.32F, 0.025F)
                    .color(FxPalette.KUVA).color2(FxPalette.KUVA_DEEP)
                    .life(4 + RANDOM.nextInt(4)).orient(KuvaParticles.Orient.VELOCITY).spawn();
        }
    }
}
