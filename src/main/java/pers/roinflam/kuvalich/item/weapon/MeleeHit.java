package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.mc112.entity.TargetingConditions;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import com.github.bsideup.jabel.Desugar;

@Desugar record MeleeHit(EntityPlayer player, EntityLivingBase target, LivingDamageEvent.Pre event) {
    float damage() {
        return event.getAmount();
    }

    void bonus(float fraction) {
        float result = damage() * (1 + fraction);
        if (Float.isFinite(result) && result > 0) event.setAmount(result);
    }

    boolean descending() {
        return !player.onGround && player.fallDistance > 0 && !player.isInWater()
                && !player.isOnLadder() && !player.isRiding() && !player.capabilities.isFlying;
    }

    boolean halfHealth() {
        return target.getHealth() <= target.getMaxHealth() * 0.5F;
    }

    float effectiveDamage() {
        return Math.min(target.getHealth(), damage());
    }

    static boolean friendly(EntityPlayer player, EntityLivingBase other) {
        return player == other || player.isOnSameTeam(other) || other.isOnSameTeam(player)
                || (other instanceof IEntityOwnable pet && pet.getOwnerId() != null)
                || (other instanceof KuvaMasterEntity lich && lich.isAlly());
    }

    static boolean enemy(EntityPlayer player, EntityLivingBase other) {
        if (!(other instanceof IMob) || other instanceof EntityPlayer || friendly(player, other)
                || !other.canBeAttackedWithItem() || !TargetingConditions.canAttack(player, other)) return false;
        if (other instanceof AbstractKuva kuva && (kuva.isDemo() || kuva.getMercyState() != MercyState.NONE)) {
            return false;
        }
        if (other instanceof KuvaMasterEntity lich && lich.getOwnerUUID() != null) {
            return player.getUniqueID().equals(lich.getOwnerUUID());
        }
        if (other instanceof KuvaLarvlingEntity larvling && larvling.getOwnerUUID() != null) {
            return player.getUniqueID().equals(larvling.getOwnerUUID());
        }
        return true;
    }

    // 先限制候选数，再排序和检测视线；怪堆里不为几次命中做几百次射线检测。
    static List<EntityLivingBase> nearby(EntityPlayer player, EntityLivingBase center, double radius, int limit,
                                     Predicate<EntityLivingBase> filter) {
        List<EntityLivingBase> candidates = new ArrayList<>(player.world.getEntitiesWithinAABB(EntityLivingBase.class,
                center.getEntityBoundingBox().grow(radius),
                e -> e != player && e.isEntityAlive() && !(e instanceof EntityPlayer p && p.isSpectator()) && e.getDistanceSq(center) <= radius * radius
                        && filter.test(e)));
        // 1.20.1 这里按遍历顺序最多收 32 个候选
        if (candidates.size() > 32) candidates = new ArrayList<>(candidates.subList(0, 32));
        candidates.sort(Comparator.comparingDouble(e -> e.getDistanceSq(center)));
        List<EntityLivingBase> hits = new ArrayList<>(limit);
        for (EntityLivingBase e : candidates) {
            if (player.canEntityBeSeen(e)) {
                hits.add(e);
                if (hits.size() == limit) break;
            }
        }
        return hits;
    }

    List<EntityLivingBase> around(double radius, int limit) {
        return nearby(player, target, radius, limit, e -> e != target && enemy(player, e));
    }

    static List<EntityLivingBase> ahead(EntityPlayer player, EntityLivingBase exclude, double range, double halfWidth, int limit) {
        Vec3d forward = Vec3d.fromPitchYaw(0, player.rotationYaw);
        return nearby(player, player, range, limit, e -> {
            if (e == exclude || !enemy(player, e)) return false;
            Vec3d offset = e.getPositionVector().subtract(player.getPositionVector());
            double lateral = offset.x * forward.z - offset.z * forward.x;
            return offset.dotProduct(forward) >= 0 && Math.abs(lateral) <= halfWidth && Math.abs(offset.y) <= 2.5;
        });
    }

    boolean secondary(EntityLivingBase e, float fraction) {
        return WeaponCombatHandler.secondaryHit(player, target, e, damage() * fraction);
    }
}
