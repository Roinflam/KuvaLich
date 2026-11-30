package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.EnumDifficulty;

import javax.annotation.Nullable;
import java.util.function.Predicate;

// 1.20.1 TargetingConditions 照搬；用到的几个 1.20.1 实体判断（能不能被看见、能不能被当成敌人、隐身折算）在下面按原样写出来
public class TargetingConditions {

    public static final TargetingConditions DEFAULT = forCombat();
    private static final double MIN_VISIBILITY_DISTANCE_FOR_INVISIBLE_TARGET = 2.0D;

    private final boolean isCombat;
    private double range = -1.0D;
    private boolean checkLineOfSight = true;
    private boolean testInvisible = true;
    @Nullable
    private Predicate<EntityLivingBase> selector;

    private TargetingConditions(boolean isCombat) {
        this.isCombat = isCombat;
    }

    public static TargetingConditions forCombat() {
        return new TargetingConditions(true);
    }

    public static TargetingConditions forNonCombat() {
        return new TargetingConditions(false);
    }

    public TargetingConditions copy() {
        TargetingConditions c = this.isCombat ? forCombat() : forNonCombat();
        c.range = this.range;
        c.checkLineOfSight = this.checkLineOfSight;
        c.testInvisible = this.testInvisible;
        c.selector = this.selector;
        return c;
    }

    public TargetingConditions range(double range) {
        this.range = range;
        return this;
    }

    public TargetingConditions ignoreLineOfSight() {
        this.checkLineOfSight = false;
        return this;
    }

    public TargetingConditions ignoreInvisibilityTesting() {
        this.testInvisible = false;
        return this;
    }

    public TargetingConditions selector(@Nullable Predicate<EntityLivingBase> selector) {
        this.selector = selector;
        return this;
    }

    public boolean test(@Nullable EntityLivingBase attacker, EntityLivingBase target) {
        if (attacker == target) {
            return false;
        }
        if (!canBeSeenByAnyone(target)) {
            return false;
        }
        if (this.selector != null && !this.selector.test(target)) {
            return false;
        }
        if (attacker == null) {
            return !this.isCombat || canBeSeenAsEnemy(target) && target.world.getDifficulty() != EnumDifficulty.PEACEFUL;
        }
        if (this.isCombat && (!canAttack(attacker, target) || !canAttackType(attacker, target)
                || attacker.isOnSameTeam(target))) {
            return false;
        }
        if (this.range > 0.0D) {
            double visibility = this.testInvisible ? visibilityPercent(target, attacker) : 1.0D;
            double r = Math.max(this.range * visibility, MIN_VISIBILITY_DISTANCE_FOR_INVISIBLE_TARGET);
            if (attacker.getDistanceSq(target.posX, target.posY, target.posZ) > r * r) {
                return false;
            }
        }
        return !this.checkLineOfSight || !(attacker instanceof EntityLiving mob) || mob.getEntitySenses().canSee(target);
    }

    // 1.20.1 LivingEntity#canBeSeenByAnyone
    public static boolean canBeSeenByAnyone(EntityLivingBase e) {
        return !(e instanceof EntityPlayer p && p.isSpectator()) && e.isEntityAlive();
    }

    // 1.20.1 LivingEntity#canBeSeenAsEnemy，玩家另看能力里的无敌
    public static boolean canBeSeenAsEnemy(EntityLivingBase e) {
        if (e instanceof EntityPlayer p && p.capabilities.disableDamage) {
            return false;
        }
        return !e.getIsInvulnerable() && canBeSeenByAnyone(e);
    }

    // 1.20.1 LivingEntity#canAttack(LivingEntity)
    public static boolean canAttack(EntityLivingBase attacker, EntityLivingBase target) {
        if (target instanceof EntityPlayer && attacker.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            return false;
        }
        return canBeSeenAsEnemy(target);
    }

    private static boolean canAttackType(EntityLivingBase attacker, EntityLivingBase target) {
        return !(attacker instanceof EntityLiving mob) || mob.canAttackClass(target.getClass());
    }

    // 1.20.1 LivingEntity#getVisibilityPercent：潜行 0.8，隐身按护甲覆盖折算，戴着对方同类的头颅减半
    public static double visibilityPercent(EntityLivingBase target, @Nullable Entity looker) {
        double d = 1.0D;
        if (target.isSneaking()) {
            d *= 0.8D;
        }
        if (target.isInvisible()) {
            float cover = armorCoverPercentage(target);
            if (cover < 0.1F) {
                cover = 0.1F;
            }
            d *= 0.7D * cover;
        }
        if (looker != null) {
            ItemStack head = target.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
            if (head.getItem() == Items.SKULL) {
                // 头颅的元数据：0 骷髅、2 僵尸、4 苦力怕；1.20.1 按实体类型比，不含流浪者、尸壳这些变种
                int meta = head.getMetadata();
                Class<?> type = looker.getClass();
                if (type == EntitySkeleton.class && meta == 0 || type == EntityZombie.class && meta == 2
                        || type == EntityCreeper.class && meta == 4) {
                    d *= 0.5D;
                }
            }
        }
        return d;
    }

    // 1.20.1 LivingEntity#getArmorCoverPercentage；1.12.2 只有玩家有这个方法
    private static float armorCoverPercentage(EntityLivingBase e) {
        int total = 0;
        int worn = 0;
        for (ItemStack stack : e.getArmorInventoryList()) {
            if (!stack.isEmpty()) {
                worn++;
            }
            total++;
        }
        return total > 0 ? (float) worn / (float) total : 0.0F;
    }
}
