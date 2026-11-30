package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.util.EnumHand;

// 追击、寻路沿用 1.12.2 的 EntityAIAttackMelee，冷却照 1.20.1：冷却就是父类的 attackTick，
// 开始时清零、出手后 20 tick、每 tick 先减一再判出手。子类照 1.20.1 的方法名覆写
public class MeleeAttackGoal extends EntityAIAttackMelee {

    // 1.20.1 两次 canUse 之间至少隔 20 tick
    private static final long COOLDOWN_BETWEEN_CAN_USE_CHECKS = 20L;

    protected final EntityCreature mob;
    private long lastCanUseCheck;

    public MeleeAttackGoal(EntityCreature mob, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(mob, speedModifier, followingTargetEvenIfNotSeen);
        this.mob = mob;
    }

    public boolean canUse() {
        long now = this.mob.world.getTotalWorldTime();
        if (now - this.lastCanUseCheck < COOLDOWN_BETWEEN_CAN_USE_CHECKS) {
            return false;
        }
        this.lastCanUseCheck = now;
        return super.shouldExecute();
    }

    public boolean canContinueToUse() {
        return super.shouldContinueExecuting();
    }

    public void start() {
        super.startExecuting();
        this.attackTick = 0;
    }

    public void stop() {
        super.resetTask();
    }

    public boolean requiresUpdateEveryTick() {
        return true;
    }

    public void tick() {
        if (this.mob.getAttackTarget() != null) {
            super.updateTask();
        }
    }

    @Override
    public final boolean shouldExecute() {
        return this.canUse();
    }

    @Override
    public final boolean shouldContinueExecuting() {
        return this.canContinueToUse();
    }

    @Override
    public final void startExecuting() {
        this.start();
    }

    @Override
    public final void resetTask() {
        this.stop();
    }

    @Override
    public final void updateTask() {
        this.tick();
    }

    @Override
    protected void checkAndPerformAttack(EntityLivingBase target, double distSqr) {
        double reach = this.getAttackReachSqr(target);
        if (distSqr <= reach && this.attackTick <= 0) {
            this.resetAttackCooldown();
            this.mob.swingArm(EnumHand.MAIN_HAND);
            this.mob.attackEntityAsMob(target);
        }
    }

    protected void resetAttackCooldown() {
        this.attackTick = this.adjustedTickDelay(20);
    }

    protected boolean isTimeToAttack() {
        return this.attackTick <= 0;
    }

    protected int getTicksUntilNextAttack() {
        return this.attackTick;
    }

    protected int getAttackInterval() {
        return this.adjustedTickDelay(20);
    }

    // 1.20.1 是 Mob#getPerceivedTargetDistanceSquareForMeleeAttack，1.12.2 原版判出手用的就是这个距离
    protected double getPerceivedTargetDistanceSquareForMeleeAttack(EntityLivingBase target) {
        return this.mob.getDistanceSq(target.posX, target.getEntityBoundingBox().minY, target.posZ);
    }

    protected int adjustedTickDelay(int ticks) {
        return this.requiresUpdateEveryTick() ? ticks : Goal.reducedTickDelay(ticks);
    }
}
