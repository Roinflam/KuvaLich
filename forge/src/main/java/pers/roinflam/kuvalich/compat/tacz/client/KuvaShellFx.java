package pers.roinflam.kuvalich.compat.tacz.client;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import pers.roinflam.kuvalich.client.fx.script.KuvaBlastFx;
import pers.roinflam.kuvalich.client.fx.script.KuvaEnergyFx;
import pers.roinflam.kuvalich.client.fx.script.KuvaShotFx;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.mixin.tacz.EntityKineticBulletAccessor;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 爆炸包里没有枪的编号。客户端按爆心附近还在飞的弹体认枪，顺带给弹体挂余迹。 */
public final class KuvaShellFx {
    private static final Map<String, KuvaBlastFx.Style> STYLES = Map.of(
            "kuva_zarr", KuvaBlastFx.Style.CANNON, "kuva_bramma", KuvaBlastFx.Style.BOW,
            "kuva_ogris", KuvaBlastFx.Style.ROCKET, "kuva_tonkor", KuvaBlastFx.Style.GRENADE,
            "kuva_ayanga", KuvaBlastFx.Style.SLUG, "kuva_grattler", KuvaBlastFx.Style.FLAK);
    private static final Map<String, KuvaShotFx.Shot> SHOTS = Map.ofEntries(
            Map.entry("kuva_kohm", KuvaShotFx.Shot.KOHM), Map.entry("kuva_hek", KuvaShotFx.Shot.HEK),
            Map.entry("kuva_sobek", KuvaShotFx.Shot.SOBEK), Map.entry("kuva_brakk", KuvaShotFx.Shot.BRAKK),
            Map.entry("kuva_drakgoon", KuvaShotFx.Shot.DRAKGOON), Map.entry("kuva_karak", KuvaShotFx.Shot.KARAK),
            Map.entry("kuva_hind", KuvaShotFx.Shot.HIND), Map.entry("kuva_quartakk", KuvaShotFx.Shot.QUARTAKK),
            Map.entry("kuva_twin_stubbas", KuvaShotFx.Shot.STUBBAS), Map.entry("kuva_kraken", KuvaShotFx.Shot.KRAKEN),
            Map.entry("kuva_chakkhurr", KuvaShotFx.Shot.CHAKKHURR), Map.entry("kuva_seer", KuvaShotFx.Shot.SEER));
    // 同屏弹体的上限。多重射击加连射时超出的不挂余迹，爆炸照认。
    private static final int TRAILS = 24;

    private static final int ROUNDS = 32;

    private final List<EntityKineticBullet> rounds = new ArrayList<>();
    private final List<EntityKineticBullet> fresh = new ArrayList<>();
    private final List<Flight> flights = new ArrayList<>();

    private static final class Flight {
        final EntityKineticBullet shell;
        final KuvaBlastFx.Style style;
        final boolean own;
        Vec3 last;

        Flight(EntityKineticBullet shell, KuvaBlastFx.Style style, boolean own) {
            this.shell = shell;
            this.style = style;
            this.own = own;
            last = shell.position();
        }
    }

    private KuvaShellFx() {
    }

    static void register() {
        var fx = new KuvaShellFx();
        MinecraftForge.EVENT_BUS.register(fx);
        KuvaEnergyFx.setShellSource(fx::styleAt);
    }

    static KuvaBlastFx.Style style(ResourceLocation gun) {
        return gun != null && Reference.MOD_ID.equals(gun.getNamespace()) ? STYLES.get(gun.getPath()) : null;
    }

    static KuvaShotFx.Shot shot(ResourceLocation gun) {
        return gun != null && Reference.MOD_ID.equals(gun.getNamespace()) ? SHOTS.get(gun.getPath()) : null;
    }

    /** 这颗弹体归这里画，不要 TaCZ 的粒子。沙皇的散射弹丸除外。 */
    public static boolean tracked(EntityKineticBullet shell) {
        return shot(shell.getGunId()) != null || style(shell.getGunId()) != null && ((EntityKineticBulletAccessor) shell).kuvalich$isExplosive();
    }

    @SubscribeEvent
    public void join(EntityJoinLevelEvent event) {
        // 枪的编号在附加生成数据里，进世界这一刻还没读到，留到下一刻再看。
        if (event.getLevel().isClientSide && event.getEntity() instanceof EntityKineticBullet shell && fresh.size() < 64) {
            fresh.add(shell);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            fresh.clear();
            flights.clear();
            rounds.clear();
            return;
        }
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        rounds.removeIf(Entity::isRemoved);
        for (EntityKineticBullet shell : fresh) {
            KuvaShotFx.Shot shot = shell.isRemoved() || shell.level() != mc.level ? null : shot(shell.getGunId());
            if (shot != null) {
                if (rounds.size() < ROUNDS && EffectsDisplayConfig.intensity() != EffectsDisplayConfig.Intensity.MINIMAL) {
                    rounds.add(shell);
                    KuvaShotFx.round(shot, shell, firstPerson && shell.getOwner() == mc.player);
                }
                continue;
            }
            KuvaBlastFx.Style style = shell.isRemoved() || shell.level() != mc.level ? null : style(shell.getGunId());
            // 沙皇的散射模式不带爆炸，弹丸不挂炮弹的余迹。
            if (style == null || !tracked(shell)) continue;
            boolean own = firstPerson && shell.getOwner() == mc.player;
            Flight flight = new Flight(shell, style, own);
            flights.add(flight);
            if (flights.size() <= TRAILS && EffectsDisplayConfig.intensity() != EffectsDisplayConfig.Intensity.MINIMAL) {
                KuvaBlastFx.shell(style, shell, own);
            }
        }
        fresh.clear();
        if (flights.isEmpty() || mc.isPaused()) return;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        boolean smoke = EffectsDisplayConfig.intensity() == EffectsDisplayConfig.Intensity.FULL;
        for (var it = flights.iterator(); it.hasNext(); ) {
            Flight flight = it.next();
            if (flight.shell.isRemoved() || flight.shell.level() != mc.level) {
                it.remove();
                continue;
            }
            Vec3 now = flight.shell.position();
            if (smoke) KuvaBlastFx.wake(flight.style, flight.last, now, flight.own, eye);
            flight.last = now;
        }
    }

    private KuvaBlastFx.Style styleAt(Vec3 point) {
        KuvaBlastFx.Style found = null;
        double best = Double.MAX_VALUE;
        // 贴脸开火时弹体进世界的同一刻就炸了，还没轮到挂余迹。
        for (EntityKineticBullet shell : fresh) {
            KuvaBlastFx.Style style = style(shell.getGunId());
            double reach = shell.getDeltaMovement().length() * 3 + 4;
            double gap = shell.position().distanceToSqr(point);
            if (style != null && gap < reach * reach && gap < best) {
                best = gap;
                found = style;
            }
        }
        for (Flight flight : flights) {
            // 客户端的弹体不做碰撞，爆炸包到的时候它可能已经穿过落点一两刻的路程。
            double reach = flight.shell.getDeltaMovement().length() * 3 + 4;
            double gap = Math.min(flight.shell.position().distanceToSqr(point), flight.last.distanceToSqr(point));
            if (gap < reach * reach && gap < best) {
                best = gap;
                found = flight.style;
            }
        }
        return found;
    }
}
