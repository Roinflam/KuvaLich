package pers.roinflam.kuvalich.base.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.entity.AllyGoals;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.nemesis.KuvaAppearance;
import pers.roinflam.kuvalich.nemesis.KuvaArmory;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

import java.util.EnumSet;

/**
 * 共用现有选敌。近身、失去视线或停用枪包时把移动权还给近战目标。
 * 目标在 {@value #ENGAGE} 格外才开始端枪，端起来以后退到 {@value #DISENGAGE} 格内才收枪，免得在门槛上来回切。
 */
public final class KuvaRangedGoal extends Goal {
    // KUVA_ENERGY 的低两位 10 已用于玩家的微波热度。
    public static final int WINDUP = 5, CAST = 7, CANCEL = 9, BURST = 11;
    public static final int FLIGHT_TICKS = 3;
    private static final double ENGAGE = 4.0D, DISENGAGE = 3.0D;
    public enum Style {
        TROOPER(16, 11, 30, 0.34F, 0.64),
        ZARR(22, 19, 56, 0.58F, 2.35),
        NUKOR(15, 13, 32, 0.36F, 0.85);

        public final int reach, anticipation, interval;
        final float power;
        final double radius;

        Style(int reach, int anticipation, int interval, float power, double radius) {
            this.reach = reach;
            this.anticipation = anticipation;
            this.interval = interval;
            this.power = power;
            this.radius = radius;
        }
    }

    private final AbstractKuva mob;
    private LivingEntity target;
    private Style style;
    private long next;
    private int elapsed;
    private int flight;
    private Vec3 focus;
    private boolean winding;
    private boolean engaged;
    private KuvaGunKind kind;
    private int rounds = -1;
    private int burstLeft, burstIn;
    private long reloadUntil;

    KuvaRangedGoal(AbstractKuva mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
    }

    static Style style(AbstractKuva mob) {
        if (mob instanceof KuvaLarvlingEntity) return null;
        if (mob instanceof KuvaMasterEntity lich) {
            int index = lich.getLichWeaponIndex();
            if (!KuvaArmory.ranged(index) || !KuvaArmory.gunsEnabled()) return null;
            return switch (KuvaGun.byIndex(index)) {
                case NUKOR -> Style.NUKOR;
                case ZARR, BRAMMA, OGRIS, TONKOR, AYANGA, GRATTLER -> Style.ZARR;
                default -> Style.TROOPER;
            };
        }
        return mob instanceof KuvaSlaveEntity && KuvaAppearance.of(mob) == KuvaAppearance.TROOPER
                && KuvaArmory.gunsEnabled() ? Style.TROOPER : null;
    }

    private boolean allowed(LivingEntity victim) {
        if (victim == null || !victim.isAlive() || victim.isRemoved() || victim.level() != mob.level()
                || !mob.canAttack(victim) || mob.isAlliedTo(victim) || victim.isSpectator()
                || victim instanceof OwnableEntity pet && pet.getOwnerUUID() != null
                || victim instanceof KuvaLarvlingEntity
                || victim instanceof AbstractKuva kuva && (kuva.isDemo() || kuva.isDamageProtected())) return false;
        if (mob instanceof KuvaMasterEntity lich && lich.isAlly()) {
            var owner = lich.getAllyOwnerPlayer();
            return owner != null && !MercyServer.isBusy(owner) && AllyGoals.isFoe(lich, victim);
        }
        if (victim instanceof Player player) {
            return player instanceof ServerPlayer server && !player.isCreative() && !MercyServer.isBusy(server);
        }
        return !(victim instanceof AbstractKuva);
    }

    private boolean ready() {
        if (!mob.isAlive() || mob.isNoAi() || mob.isRemoved() || mob.isDemo() || mob.isDamageProtected()
                || mob.isInWaterOrBubble() || mob.isLeaving()
                || mob instanceof KuvaMasterEntity lich && (lich.isAppearing() || lich.isDeparting())) return false;
        if (target == null || target != mob.getTarget() || !allowed(target)) return false;
        double distance = mob.distanceToSqr(target);
        double near = engaged ? DISENGAGE : ENGAGE;
        return distance >= near * near && distance <= style.reach * style.reach && mob.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canUse() {
        target = null;
        if (mob.getTarget() == null || !(mob.level() instanceof ServerLevel)) return false;
        style = style(mob);
        target = mob.getTarget();
        if (style != null && ready()) return true;
        target = null;
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return style != null && ready() && style(mob) == style;
    }

    @Override
    public void start() {
        mob.getNavigation().stop();
        mob.setAggressive(true);
        engaged = true;
        KuvaGunKind held = KuvaGunKind.of(mob);
        if (held != kind || rounds < 0) {
            kind = held;
            rounds = held == null ? 0 : held.rounds;
            reloadUntil = 0;
        }
        long now = mob.level().getGameTime();
        if (kind != null && kind.rounds > 0 && rounds <= 0) {
            // 上次没换完就被打断了，重新换
            reloadUntil = now + kind.reload;
            next = Math.max(next, reloadUntil + 4);
        }
        mob.setGunStance(reloadUntil > now ? AbstractKuva.GUN_RELOAD : AbstractKuva.GUN_READY);
    }

    @Override
    public void stop() {
        if (winding) signal(CANCEL, mob.position());
        mob.setAggressive(false);
        mob.setGunStance(AbstractKuva.GUN_NONE);
        engaged = false;
        burstLeft = 0;
        target = null;
        focus = null;
        style = null;
        flight = 0;
        winding = false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!canContinueToUse()) return;
        Vec3 point = winding || flight > 0 ? focus : target.getBoundingBox().getCenter();
        // 停止巡逻后，原版的注视控制只会转头。先转身，再以锁定的位置为准抬手。
        double dx = point.x - mob.getX(), dz = point.z - mob.getZ();
        float heading = dx * dx + dz * dz < 1.0E-6 ? mob.getYRot() : (float) Math.toDegrees(Math.atan2(-dx, dz));
        float yaw = Mth.approachDegrees(mob.getYRot(), heading, 30F);
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.getLookControl().setLookAt(point.x, point.y, point.z, 30F, 26F);
        if (flight > 0) {
            if (--flight == 0 && clear(focus)) burst();
            return;
        }
        long now = mob.level().getGameTime();
        if (burstLeft > 0 && --burstIn <= 0) {
            burstLeft--;
            burstIn = kind.gap;
            if (clear(focus)) signal(CAST, focus);
        }
        if (reloadUntil > 0) {
            if (now >= reloadUntil) {
                reloadUntil = 0;
                rounds = kind.rounds;
                mob.setGunStance(AbstractKuva.GUN_READY);
            } else if (now >= reloadUntil - kind.reload) {
                mob.setGunStance(AbstractKuva.GUN_RELOAD);
            }
        }
        if (!winding) {
            if (now < next || Math.abs(Mth.wrapDegrees(heading - yaw)) > 12F) return;
            focus = point;
            elapsed = 0;
            winding = true;
            next = now + style.interval;
            signal(WINDUP, focus);
            return;
        }
        // 提示落点固定，玩家有一段完整的躲避时间。出手时重新查遮挡与同伴关系。
        if (++elapsed < style.anticipation) return;
        winding = false;
        if (!clear(focus)) {
            signal(CANCEL, mob.position());
            return;
        }
        signal(CAST, focus);
        if (kind != null) {
            burstLeft = kind.burst - 1;
            burstIn = kind.gap;
            if (kind.rounds > 0 && --rounds <= 0) {
                reloadUntil = now + kind.burst * kind.gap + 6 + kind.reload;
                next = Math.max(next, reloadUntil + 4);
            }
        }
        if (style == Style.ZARR) {
            flight = FLIGHT_TICKS;
        } else if (target.getBoundingBox().inflate(style.radius).contains(focus)) {
            hit(target);
        }
    }

    private void burst() {
        signal(BURST, focus);
        boolean ally = mob instanceof KuvaMasterEntity lich && lich.isAlly();
        for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(focus, focus).inflate(style.radius))) {
            if (!LichBlast.splashes(e == target, ally, e instanceof net.minecraft.world.entity.monster.Enemy, e instanceof Player)) {
                continue;
            }
            Vec3 end = e.getBoundingBox().getCenter();
            if (allowed(e) && end.distanceToSqr(focus) <= style.radius * style.radius && clear(end)
                    && mob.level().clip(new ClipContext(focus, end, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS) hit(e);
        }
    }

    private void hit(LivingEntity victim) {
        double attack = mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float damage = (float) (KuvaMasterEntity.hitDamage(attack, mob.level().getDifficulty()) * style.power);
        if (damage > 0) victim.hurt(mob.damageSources().mobProjectile(mob, mob), damage);
    }

    private boolean clear(Vec3 end) {
        return mob.level().clip(new ClipContext(mob.getEyePosition(), end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }

    private void signal(int action, Vec3 point) {
        KuvaFx.near((ServerLevel) mob.level(), point, 48, FxId.KUVA_ENERGY, mob, action, style.ordinal());
    }
}
