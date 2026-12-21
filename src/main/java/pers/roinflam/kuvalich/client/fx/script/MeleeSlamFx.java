package pers.roinflam.kuvalich.client.fx.script;

import pers.roinflam.kuvalich.mc112.render.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.SoundEvent;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.fx.KuvaFxGeometry;
import pers.roinflam.kuvalich.client.fx.KuvaParticles;
import pers.roinflam.kuvalich.client.fx.WeaponStrikeGeometry;
import pers.roinflam.kuvalich.client.sound.KuvaSoundPlayer;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.init.KuvaLichSounds;
import pers.roinflam.kuvalich.item.weapon.WeaponTrait;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;
import com.github.bsideup.jabel.Desugar;

/** 俯冲只在起点留下短风线，只有服务端确认落地才从实际落点向外展开。 */
public final class MeleeSlamFx {
    private static final int PALE_GOLD = 0xF4E6A9;

    private MeleeSlamFx() {
    }

    public static void play(KuvaFxPacket p) {
        int phase = p.a >>> 8;
        if (phase > 1) return; // 取消时没有跟随、循环声或待触发的落地段要收回
        WeaponTrait trait = WeaponTrait.byId(p.a & 0xFF);
        Minecraft mc = Minecraft.getMinecraft();
        Camera camera = KuvaFxDirector.camera();
        if (trait == null || mc.world == null || camera == null) return;
        Vec3d origin = p.pos();
        double distance = camera.getPosition().distanceTo(origin);
        if (!(distance <= KuvaFxDirector.LOD_CULL_DIST)) return;
        boolean local = CombatFx.isLocal(p.entityId());
        boolean close = distance < 2.35 || (local && !camera.isDetached());
        Style style = Style.of(trait);
        style.sound(origin, distance, local, phase == 0);
        // 1.12.2 的粒子档位：0 全部、1 减少、2 最少
        int particles = mc.gameSettings.particleSetting;
        EffectsDisplayConfig.Intensity intensity = EffectsDisplayConfig.intensity();
        boolean minimal = particles == 2 || intensity == EffectsDisplayConfig.Intensity.MINIMAL
                || distance > KuvaFxDirector.LOD_CORE_DIST;
        boolean full = particles == 0 && intensity == EffectsDisplayConfig.Intensity.FULL
                && distance < 20.0;
        Entity player = mc.world.getEntityByID(p.entityId());
        Vec3d forward = Vec3d.fromPitchYaw(0, player == null ? 0 : player.rotationYaw);
        Vec3d left = new Vec3d(forward.z, 0, -forward.x);
        if (phase == 0) {
            if (!minimal) style.wind(origin, forward, left, close, full);
            return;
        }

        // 外沿按服务端的百分之一格还原。镜头贴近时只收窄高光与内侧碎片，范围不缩。
        float radius = p.b > 0 ? Math.min(p.b, 1600) / 100F : style.baseRadius;
        float strength = minimal ? 0.58F : 0.92F;
        Vec3d floor = origin.addVector(0, 0.055, 0);
        KuvaFxGeometry.ring(floor).radius(0.16F, radius, FxCurve.OUT_QUART)
                .thick(minimal ? 0.12F : 0.35F, 0.086F).color(style.hot).color2(style.color)
                .alphaFn(ms -> strength * FxCurve.HOLD_THEN_FADE.eval(ms - 130F, 280F))
                .life(410).tier(FxTier.B).core().add();
        if (minimal) return;
        KuvaFxGeometry.flash(floor.addVector(0, 0.10, 0)).radius(close ? 0.36F : 0.78F, 38)
                .core(style.hot).color(style.color).alpha(close ? 0.62F : 0.91F, FxCurve.HOLD_THEN_FADE)
                .life(165).tier(FxTier.B).add();
        if (!full) return;

        Landing impact = new Landing(trait, floor, forward, left, radius, style.color, style.hot, close);
        KuvaFxDirector.start("melee slam", floor, FxTier.B)
                .at(0, impact::strike)
                .at(56, impact::aftershock)
                .at(97, impact::fragments);
    }

    /** 对应普通命中的四个声音事件，各武器取自己那组三段里的强化声。 */
    private @Desugar record Style(int color, int hot, SoundEvent hit, int take, float baseRadius) {
        static Style of(WeaponTrait trait) {
            return switch (trait) {
                case KUVA_SHILDEG -> new Style(0xFF3619, FxPalette.HEAT_CORE, KuvaLichSounds.WEAPON_STRIKE_SLAM.get(), 3, 4.10F);
                case ARCA_TITRON -> new Style(0x356EFF, 0xD5E8FF, KuvaLichSounds.WEAPON_STRIKE_SLAM.get(), 6, 4.10F);
                case SANCTI_MAGISTAR -> new Style(0x3DDB8A, 0xF2FFA4, KuvaLichSounds.WEAPON_STRIKE_SLAM.get(), 9, 4.10F);
                case GUANDAO_PRIME -> new Style(0xE2CA61, 0xFFF7C2, KuvaLichSounds.WEAPON_STRIKE_SWEEP.get(), 3, 3.45F);
                case CAUSTACYST -> new Style(0xAA45CE, 0xFFD3FC, KuvaLichSounds.WEAPON_STRIKE_SWEEP.get(), 6, 3.45F);
                case REAPER_PRIME -> new Style(0xD6C47D, 0xF5FBFF, KuvaLichSounds.WEAPON_STRIKE_SWEEP.get(), 9, 3.45F);
                case GRAM_PRIME -> new Style(0x7796E5, 0xD7F9FF, KuvaLichSounds.WEAPON_STRIKE_EDGE.get(), 3, 4.10F);
                case PARACESIS -> new Style(0x5F7BFA, 0xE5D7FF, KuvaLichSounds.WEAPON_STRIKE_EDGE.get(), 6, 4.10F);
                case PENNANT -> new Style(0xA1B1DE, 0xF7F7FF, KuvaLichSounds.WEAPON_STRIKE_EDGE.get(), 9, 3.45F);
                case PRISMA_VERITUX -> new Style(0x00BBFF, 0xC8F9FF, KuvaLichSounds.WEAPON_STRIKE_EDGE.get(), 12, 4.10F);
                case DESTREZA_PRIME -> new Style(0x20D5D6, 0xB0FFF3, KuvaLichSounds.WEAPON_STRIKE_FINE.get(), 3, 2.85F);
                case MACHETE -> new Style(0xFF541E, 0xFFE2C5, KuvaLichSounds.WEAPON_STRIKE_FINE.get(), 6, 2.85F);
                case VITRICA -> new Style(0x61DBD8, 0xE1FFFF, KuvaLichSounds.WEAPON_STRIKE_FINE.get(), 9, 4.10F);
            };
        }

        void sound(Vec3d at, double distance, boolean local, boolean dive) {
            if (!local && distance > (dive ? 14 : 24)) return;
            String key = dive ? "kuva.dive" : "kuva.slam";
            if (!KuvaSoundPlayer.gate(key + (local ? ".self" : ".near"), local ? 110 : 155)) return;
            float weight = (baseRadius - 2.85F) / 1.25F;
            if (dive) {
                CombatFx.playCombat(KuvaLichSounds.WEAPON_DASH.get(), at, distance, local,
                        0.62F, 1.19F - weight * 0.13F, FxTier.B);
                return;
            }
            CombatFx.playCombat(hit, at, distance, local, 1.04F,
                    KuvaSoundPlayer.jitter(1.02F - weight * 0.085F, 0.022F), FxTier.B, take);
            if (local || distance <= 14) {
                CombatFx.playCombat(KuvaLichSounds.WEAPON_DASH_HIT.get(), at, distance, local,
                        0.44F + weight * 0.35F, 0.96F - weight * 0.17F, FxTier.B);
            }
        }

        void wind(Vec3d feet, Vec3d forward, Vec3d left, boolean close, boolean full) {
            for (int i = 0; i < (full ? 4 : 2); i++) {
                int sign = (i & 1) == 0 ? 1 : -1;
                Vec3d radial = left.scale(sign * (i < 2 ? 0.52 : 0.76))
                        .add(forward.scale(i < 2 ? 0.34 : -0.27));
                Vec3d from = feet.add(radial).addVector(0, (close ? 1.12 : 2.37) + 0.09 * (i & 1), 0);
                // 前两道越过起跳高度，第一次向下移位后仍能在视野边缘看到尾端。
                Vec3d to = feet.add(radial.scale(0.76)).addVector(0, (i < 2 ? -1.88 : -0.24) - 0.09 * (i & 1), 0);
                KuvaFxGeometry.tether(from, to).draw(0, i * 9, 72).width(i < 2 ? 0.065F : 0.036F)
                        .color(hot).color2(color).alpha(0.74F, FxCurve.HOLD_THEN_FADE).life(162).tier(FxTier.B).add();
                if (full) {
                    KuvaParticles.spark(from.x, from.y, from.z).orient(KuvaParticles.Orient.VELOCITY)
                            .size(0.53F, 0.07F).vel(-radial.x * 0.04, -0.46, -radial.z * 0.04)
                            .color(hot).color2(color).alpha(0.82F).life(4).spawn();
                }
            }
        }
    }

    private @Desugar record Landing(WeaponTrait trait, Vec3d floor, Vec3d forward, Vec3d left, float radius,
                           int color, int hot, boolean close) {
        private void strike() {
            switch (trait) {
                case KUVA_SHILDEG, ARCA_TITRON, GRAM_PRIME, SANCTI_MAGISTAR, PARACESIS, PRISMA_VERITUX -> {
                    boolean hammer = trait == WeaponTrait.KUVA_SHILDEG;
                    float reach = radius * (close ? 0.39F : hammer ? 0.76F : 0.56F);
                    KuvaFxGeometry.groundSplit(floor, reach, hammer, hot).color(color).color2(hot)
                            .alpha(0.87F, FxCurve.HOLD_THEN_FADE).life(hammer ? 548 : 454).add();
                }
                case VITRICA -> WeaponStrikeGeometry.crystal(floor.addVector(0, close ? 0.21 : 0.47, 0), left, forward,
                                close ? 0.48F : 0.83F, close ? 0.23F : 0.51F, close ? 0.55F : 1.12F, hot, true)
                        .color(color).color2(hot).alpha(0.96F, FxCurve.HOLD_THEN_FADE).life(560).add();
                case DESTREZA_PRIME, MACHETE, GUANDAO_PRIME, REAPER_PRIME, CAUSTACYST, PENNANT ->
                        wake(forward, 0.64F, trait == WeaponTrait.DESTREZA_PRIME ? 0.10F : 0.23F, color, hot, false);
            }
        }

        private void aftershock() {
            switch (trait) {
                case KUVA_SHILDEG -> {
                    KuvaFxGeometry.burst(floor.addVector(0, 0.12, 0), close ? 0.94F : 1.80F, 13)
                            .color(color).color2(hot).alpha(0.86F, FxCurve.HOLD_THEN_FADE).life(292).add();
                    KuvaFxGeometry.column(floor).radius(0.21F, 0.04F, FxCurve.OUT_CUBIC)
                            .height(0.13F, close ? 0.55F : 1.53F, 90, FxCurve.OUT_QUART)
                            .color(color).core(hot).alpha(0.74F, FxCurve.FADE_SQ).life(280).add();
                }
                case ARCA_TITRON -> {
                    for (int i = 0; i < 4; i++) {
                        Vec3d ray = forward.rotateYaw(0.31F + i * 1.5708F);
                        Vec3d start = floor.add(ray.scale(0.19)).addVector(0, 0.14, 0);
                        Vec3d end = floor.add(ray.scale(radius * 0.82)).addVector(0, 0.11, 0);
                        KuvaFxGeometry.bolt(start, end).segments(9).forks(1).jitter(0.15F).rejitter(66)
                                .width(0.086F).core(hot).color(color).alpha(0.88F, FxCurve.HOLD_THEN_FADE).life(298).add();
                    }
                }
                case SANCTI_MAGISTAR -> {
                    arc(-98, 174, 0.39F, 0.24F, 1, hot);
                    arc(82, 174, 0.39F, 0.24F, 1, hot);
                }
                case GRAM_PRIME -> {
                    wake(forward, 0.91F, 0.56F, color, PALE_GOLD, false);
                    wake(forward.scale(-1), 0.66F, 0.35F, color, hot, false);
                }
                case PARACESIS -> {
                    wake(forward.rotateYaw(0.43F), 0.84F, 0.34F, color, hot, false);
                    wake(forward.rotateYaw(-0.43F), 0.84F, 0.34F, color, hot, false);
                }
                case PENNANT -> arc(-121, 237, 0.47F, 0.132F, 3, color);
                case PRISMA_VERITUX -> {
                    wake(left, 0.83F, 0.39F, color, 0xC6FFFF, false);
                    wake(left.scale(-1), 0.83F, 0.39F, 0x696CE5, hot, false);
                }
                case GUANDAO_PRIME -> arc(-144, 285, 0.61F, 0.20F, 2, color);
                case REAPER_PRIME -> {
                    arc(23, -162, 0.52F, 0.22F, 1, color);
                    arc(203, -162, 0.38F, 0.14F, 1, hot);
                }
                case CAUSTACYST -> {
                    wake(forward.rotateYaw(0.56F), 0.78F, 0.57F, 0x7CE855, 0xDEFF92, true);
                    wake(forward.rotateYaw(-0.56F), 0.78F, 0.57F, 0x89DB51, 0xCEFF95, true);
                }
                case DESTREZA_PRIME -> {
                    Vec3d tip = floor.add(forward.scale(radius * 0.89));
                    KuvaFxGeometry.tether(floor, tip).draw(0, 0, 90).snap(0, 148).width(0.073F)
                            .color(hot).color2(PALE_GOLD).alpha(0.90F, FxCurve.HOLD_THEN_FADE).life(295).add();
                    arc(-48, 96, 0.37F, 0.091F, 1, PALE_GOLD);
                }
                case MACHETE -> {
                    wake(forward.rotateYaw(1.17F), 0.58F, 0.18F, color, hot, false);
                    KuvaFxGeometry.burst(floor.addVector(0, 0.1, 0), 0.87F, 7)
                            .color(color).color2(hot).alpha(0.80F, FxCurve.HOLD_THEN_FADE).life(210).add();
                }
                case VITRICA -> wake(forward, 0.93F, 0.22F, color, hot, false);
            }
        }

        private void arc(float offset, float angle, float reach, float width, int lines, int tint) {
            float facing = (float) Math.toDegrees(Math.atan2(forward.z, forward.x));
            float r = close ? Math.min(1.06F, radius * reach * 0.56F) : radius * reach;
            KuvaFxGeometry.arc(floor.addVector(0, 0.047, 0)).start(facing + offset)
                    .sweep(angle, 198, FxCurve.OUT_CUBIC).radius(r).thick(width).parallel(lines, 0.17F)
                    .color(tint).color2(hot).alpha(0.92F, FxCurve.HOLD_THEN_FADE).life(357).add();
        }

        private void wake(Vec3d dir, float reach, float width, int hue, int edge, boolean acid) {
            WeaponStrikeGeometry.wake(floor.addVector(0, 0.024, 0), dir, radius * reach, width, edge, acid)
                    .color(hue).color2(acid ? 0x71C346 : color)
                    .alpha(0.85F, FxCurve.HOLD_THEN_FADE).life(acid ? 680 : 390).add();
        }

        private void fragments() {
            int n = radius >= 4 ? 12 : 9;
            for (int i = 0; i < n; i++) {
                Vec3d dir = forward.rotateYaw((float) (i * 2.399963));
                Vec3d p = floor.add(dir.scale(0.28 + 0.09 * (i % 4))).addVector(0, 0.08, 0);
                double speed = radius * (0.063 + 0.018 * (i % 3));
                double lift = (0.080 + 0.026 * (i % 4)) * (close ? 0.76 : 1.24);
                KuvaParticles.Builder particle = switch (trait) {
                    case VITRICA, PRISMA_VERITUX -> KuvaParticles.shard(p.x, p.y, p.z)
                            .size(0.22F, 0.04F).spin(0.35F).gravity(0.031F);
                    case CAUSTACYST -> KuvaParticles.bubble(p.x, p.y, p.z).size(0.16F, 0.03F).gravity(0.014F);
                    case SANCTI_MAGISTAR -> KuvaParticles.mote(p.x, p.y, p.z).size(0.14F, 0.04F);
                    default -> KuvaParticles.spark(p.x, p.y, p.z).orient(KuvaParticles.Orient.VELOCITY)
                            .size(0.37F, 0.04F).gravity(0.024F);
                };
                int hue = trait == WeaponTrait.CAUSTACYST && (i & 1) == 0 ? 0xB2FF78 : hot;
                particle.vel(speed * dir.x, lift, speed * dir.z).drag(0.83F).life(7 + i % 5)
                        .color(hue).color2(color).alpha(0.88F).alphaCurve(FxCurve.HOLD_THEN_FADE).spawn();
            }
        }
    }
}
