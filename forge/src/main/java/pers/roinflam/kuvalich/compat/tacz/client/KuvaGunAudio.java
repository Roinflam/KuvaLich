package pers.roinflam.kuvalich.compat.tacz.client;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import pers.roinflam.kuvalich.base.entity.KuvaRangedGoal;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.script.KuvaBlastFx;
import pers.roinflam.kuvalich.client.fx.script.KuvaEnergyFx;
import pers.roinflam.kuvalich.client.fx.script.KuvaShotFx;
import pers.roinflam.kuvalich.client.sound.KuvaSoundInstance;
import pers.roinflam.kuvalich.client.sound.KuvaSoundPlayer;
import pers.roinflam.kuvalich.compat.tacz.KuvaEnergyEvents;
import pers.roinflam.kuvalich.fx.KuvaCluster;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

/** 本人击发跟随 TaCZ 的本地动画，落点只认服务端已确认的特效包。 */
public final class KuvaGunAudio {
    private static final ResourceLocation ZARR = KuvaIds.of(Reference.MOD_ID, "kuva_zarr");
    private static final ResourceLocation NUKOR = KuvaIds.of(Reference.MOD_ID, "kuva_nukor");
    private static final SoundEvent CANNON = cue("zarr.cannon");
    private static final SoundEvent BARRAGE = cue("zarr.barrage");
    private static final SoundEvent HIT = cue("zarr.impact");
    private static final SoundEvent SPLIT = cue("zarr.cluster");
    private static final SoundEvent BOW_HIT = cue("blast.bow");
    private static final SoundEvent SHARD = cue("blast.shard");
    private static final SoundEvent ROCKET_HIT = cue("blast.rocket");
    private static final SoundEvent GRENADE_HIT = cue("blast.grenade");
    private static final SoundEvent SLUG = cue("blast.slug");
    private static final SoundEvent FLAK = cue("blast.flak");
    private static final SoundEvent SCATTER = cue("zarr.scatter");
    private static final SoundEvent INSERT = cue("zarr.insert");
    private static final SoundEvent START = cue("nukor.start");
    private static final SoundEvent BEAM = cue("nukor.beam");
    private static final SoundEvent STOP = cue("nukor.stop");
    private static final SoundEvent ARC = cue("nukor.arc");

    private final KuvaCluster.Flashes pending = new KuvaCluster.Flashes();
    private KuvaSoundInstance beam;
    private KuvaEnergyEvents.Beam charge;
    private int owner;
    private int reloadingId, reloadingSlot, rounds = -1, lastInsert;

    private KuvaGunAudio() {}

    static void register() {
        var audio = new KuvaGunAudio();
        MinecraftForge.EVENT_BUS.register(audio);
        KuvaEnergyFx.setImpactSound(audio::impact);
    }

    // 仅客户端播放，无须增加服务端注册项或网络消息。
    private static SoundEvent cue(String path) {
        return SoundEvent.createVariableRangeEvent(KuvaIds.of("kuvalich_audio", path));
    }

    private static void direct(SoundEvent sound, float gain, float pitch) {
        KuvaSoundPlayer.play(KuvaSoundPlayer.self(sound, SoundSource.PLAYERS, gain, pitch).tier(FxTier.A));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void fire(GunFireEvent event) {
        if (event.getLogicalSide() != LogicalSide.CLIENT) return;
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack gun = event.getGunItemStack();
        if (player == null || event.getShooter() != player || !(gun.getItem() instanceof IGun item)) return;
        ResourceLocation id = item.getGunId(gun);
        if (ZARR.equals(id)) {
            boolean barrage = item.getFireMode(gun) == FireMode.BURST;
            KuvaGunMaterials.ZARR.fire();
            KuvaEnergyFx.launch(barrage);
            direct(barrage ? BARRAGE : CANNON, barrage ? 0.83F : 0.91F, KuvaSoundPlayer.jitter(1, 0.024F));
        } else if (NUKOR.equals(id)) {
            KuvaGunMaterials.NUKOR.fire();
            // 松手时停声。短暂停火后的余热与服务端使用同一条曲线。
            charge = KuvaEnergyEvents.Beam.fire(player.tickCount, owner == player.getId() ? charge : null);
            if (beam == null || beam.isStopped() || owner != player.getId()) {
                if (beam != null) beam.fadeOut(60);
                owner = player.getId();
                direct(START, 0.58F, 1);
                beam = KuvaSoundPlayer.play(KuvaSoundPlayer.self(BEAM, SoundSource.PLAYERS,
                        beamVolume(charge.heat()), beamPitch(charge.heat())).tier(FxTier.B).loop(true).fadeIn(100));
            }
            beam.stopAfter(550);
        } else {
            KuvaBlastFx.Style style = KuvaShellFx.style(id);
            if (style != null) KuvaEnergyFx.launch(false, style);
            KuvaShotFx.Shot shot = KuvaShellFx.shot(id);
            if (shot != null) {
                Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
                KuvaShotFx.muzzle(shot, shot == KuvaShotFx.Shot.STUBBAS
                        ? KuvaBeamOrigin.twin(camera, KuvaTwinInput.pendingLeft()) : KuvaBeamOrigin.at(camera));
            }
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        LocalPlayer player = Minecraft.getInstance().player;
        KuvaReload.tick(player);
        reload(player);
        Minecraft mc = Minecraft.getInstance();
        if (player == null) {
            KuvaGunMaterials.clear();
        } else if (!mc.isPaused()) {
            ItemStack main = player.getMainHandItem();
            ResourceLocation id = main.getItem() instanceof IGun gun ? gun.getGunId(main) : null;
            KuvaGunMaterials.ZARR.update(mc, player.tickCount, ZARR.equals(id));
            KuvaGunMaterials.NUKOR.update(mc, player.tickCount, NUKOR.equals(id));
        }
        if (charge == null) return;
        if (player == null || player.getId() != owner || player.tickCount < charge.tick() || !player.isAlive()) {
            if (beam != null) beam.end();
            beam = null;
            charge = null;
            return;
        }
        if (beam == null) return;
        ItemStack held = player.getMainHandItem();
        float heat = charge.heat();
        if (player.tickCount - charge.tick() >= 4 || !(held.getItem() instanceof IGun gun) || !NUKOR.equals(gun.getGunId(held))) {
            beam.fadeOut(100);
            beam = null;
            direct(STOP, 0.39F + 0.11F * heat, 0.94F + 0.1F * heat);
        } else {
            beam.setBasePitch(beamPitch(heat));
            beam.setBaseVolume(beamVolume(heat));
        }
    }

    private static float beamVolume(float heat) {
        return 0.39F + 0.16F * heat;
    }

    private static float beamPitch(float heat) {
        return 0.93F + 0.18F * heat;
    }

    private void reload(LocalPlayer player) {
        if (player != null && player.isAlive()) {
            ItemStack held = player.getMainHandItem();
            if (held.getItem() instanceof IGun gun && ZARR.equals(gun.getGunId(held))) {
                int ammo = gun.getCurrentAmmoCount(held);
                // 只跟随实际增加的弹数，中断或换手后不再预排剩下的声音。
                if (rounds >= 0 && player.getId() == reloadingId && player.getInventory().selected == reloadingSlot && ammo > rounds) {
                    lastInsert = lastInsert == 0 ? 1 + player.getRandom().nextInt(3)
                            : 1 + (lastInsert + player.getRandom().nextInt(2)) % 3;
                    KuvaSoundPlayer.play(KuvaSoundPlayer.self(INSERT, SoundSource.PLAYERS, 0.64F,
                            KuvaSoundPlayer.jitter(1, 0.045F)).variant(lastInsert).tier(FxTier.A));
                }
                reloadingId = player.getId();
                reloadingSlot = player.getInventory().selected;
                rounds = IGunOperator.fromLivingEntity(player).getSynReloadState().getStateType().isReloading()
                        ? ammo : -1;
                return;
            }
        }
        rounds = -1;
    }

    private void impact(KuvaFxPacket packet) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Vec3 pos = packet.pos();
        switch (Math.max(0, packet.a)) {
            case KuvaRangedGoal.CAST -> {
                var source = level.getEntity(packet.entityId());
                if (source == null) return;
                boolean beam = packet.b == KuvaRangedGoal.Style.NUKOR.ordinal();
                boolean heavy = packet.b == KuvaRangedGoal.Style.ZARR.ordinal();
                at(beam ? START : heavy ? CANNON : BARRAGE, source.getEyePosition(), heavy ? 0.78F : 0.52F, 0.08F);
            }
            case KuvaRangedGoal.BURST -> at(SPLIT, pos, 0.70F, 0.06F);
            case 0 -> {
                pending.mark(System.identityHashCode(level), level.getGameTime(), pos);
                float radius = KuvaCluster.radius(packet.b, packet.a);
                KuvaBlastFx.Style style = KuvaEnergyFx.heard();
                if (style != null && style.rapid()) {
                    if (KuvaSoundPlayer.gate("kuva.blast.rapid", 110)) {
                        at(style == KuvaBlastFx.Style.FLAK ? FLAK : SLUG, pos, radius < 4F ? 0.54F : 0.66F, 0.07F);
                    }
                } else if (radius < 4F) {
                    at(style == KuvaBlastFx.Style.BOW ? SHARD : FLAK, pos, 0.54F, 0.12F);
                } else {
                    SoundEvent sound = style == null ? HIT : switch (style) {
                        case BOW -> BOW_HIT;
                        case ROCKET -> ROCKET_HIT;
                        case GRENADE -> GRENADE_HIT;
                        default -> HIT;
                    };
                    at(sound, pos, 0.87F, 0.045F);
                }
            }
            case 1 -> {
                boolean bow = KuvaEnergyFx.heard() == KuvaBlastFx.Style.BOW;
                int index = KuvaEnergyFx.childIndex();
                // 每个爆心分开计数。只跟随实际收到的落点，不提前预放。
                KuvaSoundPlayer.play(KuvaSoundPlayer.at(bow ? SHARD : SPLIT, SoundSource.PLAYERS, pos,
                        bow ? 0.82F : 0.95F, KuvaSoundPlayer.jitter(1, 0.03F))
                        .variant(index > 0 ? 1 + (index - 1) % 3 : 0).tier(FxTier.B));
            }
            case 4 -> at(SCATTER, pos, 0.61F, 0.06F);
            case 3 -> {
                if (KuvaSoundPlayer.gate("kuva.nukor.arc", 170)) at(ARC, pos, 0.30F, 0.08F);
            }
        }
    }

    private static void at(SoundEvent sound, Vec3 pos, float volume, float variation) {
        boolean main = sound == HIT || sound == BOW_HIT || sound == ROCKET_HIT || sound == GRENADE_HIT;
        KuvaSoundPlayer.play(KuvaSoundPlayer.at(sound, SoundSource.PLAYERS, pos,
                volume, KuvaSoundPlayer.jitter(1, variation)).tier(main ? FxTier.A : FxTier.B));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void vanillaExplosion(PlaySoundEvent event) {
        var sound = event.getSound();
        if (sound == null || !SoundEvents.GENERIC_EXPLODE.getLocation().equals(sound.getLocation())) return;
        var level = Minecraft.getInstance().level;
        // 单独消费一次匹配记录，保留方块爆炸、其他模组和烟雾自己的标记。
        if (level != null && pending.take(System.identityHashCode(level), level.getGameTime(),
                new Vec3(sound.getX(), sound.getY(), sound.getZ()))) {
            event.setSound(null);
        }
    }
}
