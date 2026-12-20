package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

record MeleeHit(Player player, LivingEntity target, LivingDamageEvent.Pre event) {
    float damage() {
        return event.getAmount();
    }

    void bonus(float fraction) {
        float result = damage() * (1 + fraction);
        if (Float.isFinite(result) && result > 0) event.setAmount(result);
    }

    boolean descending() {
        return !player.onGround() && player.fallDistance > 0 && !player.isInWater()
                && !player.onClimbable() && !player.isPassenger() && !player.getAbilities().flying;
    }

    boolean halfHealth() {
        return target.getHealth() <= target.getMaxHealth() * 0.5F;
    }

    float effectiveDamage() {
        return Math.min(target.getHealth(), damage());
    }

    static boolean friendly(Player player, LivingEntity other) {
        return player == other || player.isAlliedTo(other) || other.isAlliedTo(player)
                || (other instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                || (other instanceof KuvaMasterEntity lich && lich.isAlly());
    }

    static boolean enemy(Player player, LivingEntity other) {
        if (!(other instanceof Enemy) || other instanceof Player || friendly(player, other)
                || !other.isAttackable() || !player.canAttack(other)) return false;
        if (other instanceof AbstractKuva kuva && (kuva.isDemo() || kuva.getMercyState() != MercyState.NONE)) {
            return false;
        }
        if (other instanceof KuvaMasterEntity lich && lich.getOwnerUUID() != null) {
            return player.getUUID().equals(lich.getOwnerUUID());
        }
        if (other instanceof KuvaLarvlingEntity larvling && larvling.getOwnerUUID() != null) {
            return player.getUUID().equals(larvling.getOwnerUUID());
        }
        return true;
    }

    // 先限制候选数，再排序和检测视线；怪堆里不为几次命中做几百次射线检测。
    static List<LivingEntity> nearby(Player player, LivingEntity center, double radius, int limit,
                                     Predicate<LivingEntity> filter) {
        List<LivingEntity> candidates = new ArrayList<>();
        player.level().getEntities(EntityTypeTest.forClass(LivingEntity.class), center.getBoundingBox().inflate(radius),
                e -> e != player && e.isAlive() && !e.isSpectator() && e.distanceToSqr(center) <= radius * radius
                        && filter.test(e), candidates, 32);
        candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(center)));
        List<LivingEntity> hits = new ArrayList<>(limit);
        for (LivingEntity e : candidates) {
            if (player.hasLineOfSight(e)) {
                hits.add(e);
                if (hits.size() == limit) break;
            }
        }
        return hits;
    }

    List<LivingEntity> around(double radius, int limit) {
        return nearby(player, target, radius, limit, e -> e != target && enemy(player, e));
    }

    static List<LivingEntity> ahead(Player player, LivingEntity exclude, double range, double halfWidth, int limit) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        return nearby(player, player, range, limit, e -> {
            if (e == exclude || !enemy(player, e)) return false;
            Vec3 offset = e.position().subtract(player.position());
            double lateral = offset.x * forward.z - offset.z * forward.x;
            return offset.dot(forward) >= 0 && Math.abs(lateral) <= halfWidth && Math.abs(offset.y) <= 2.5;
        });
    }

    boolean secondary(LivingEntity e, float fraction) {
        return WeaponCombatHandler.secondaryHit(player, target, e, damage() * fraction);
    }
}
