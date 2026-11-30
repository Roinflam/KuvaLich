package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import javax.annotation.Nullable;

// 1.20.1 TargetGoal 照搬到 1.12.2 的实体方法上，不借用 EntityAITarget（两边的判据不完全一样）
public abstract class TargetGoal extends Goal {

    private static final int EMPTY_REACH_CACHE = 0;
    private static final int CAN_REACH_CACHE = 1;
    private static final int CANT_REACH_CACHE = 2;

    protected final EntityLiving mob;
    protected final boolean mustSee;
    private final boolean mustReach;
    private int reachCache;
    private int reachCacheTime;
    private int unseenTicks;
    @Nullable
    protected EntityLivingBase targetMob;
    protected int unseenMemoryTicks = 60;

    public TargetGoal(EntityLiving mob, boolean mustSee) {
        this(mob, mustSee, false);
    }

    public TargetGoal(EntityLiving mob, boolean mustSee, boolean mustReach) {
        this.mob = mob;
        this.mustSee = mustSee;
        this.mustReach = mustReach;
    }

    @Override
    public boolean canContinueToUse() {
        EntityLivingBase target = this.mob.getAttackTarget();
        if (target == null) {
            target = this.targetMob;
        }
        if (target == null) {
            return false;
        }
        if (!TargetingConditions.canAttack(this.mob, target)) {
            return false;
        }
        Team team = this.mob.getTeam();
        Team other = target.getTeam();
        if (team != null && other == team) {
            return false;
        }
        double follow = this.getFollowDistance();
        if (this.mob.getDistanceSq(target) > follow * follow) {
            return false;
        }
        if (this.mustSee) {
            if (this.mob.getEntitySenses().canSee(target)) {
                this.unseenTicks = 0;
            } else if (++this.unseenTicks > this.unseenMemoryTicks) {
                // 1.20.1 每两 tick 判一次、上限折半；1.12.2 每 tick 都判，上限不折
                return false;
            }
        }
        this.mob.setAttackTarget(target);
        return true;
    }

    protected double getFollowDistance() {
        IAttributeInstance attr = this.mob.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE);
        return attr == null ? 16.0D : attr.getAttributeValue();
    }

    @Override
    public void start() {
        this.reachCache = EMPTY_REACH_CACHE;
        this.reachCacheTime = 0;
        this.unseenTicks = 0;
    }

    @Override
    public void stop() {
        this.mob.setAttackTarget(null);
        this.targetMob = null;
    }

    protected boolean canAttack(@Nullable EntityLivingBase target, TargetingConditions conditions) {
        if (target == null) {
            return false;
        }
        if (!conditions.test(this.mob, target)) {
            return false;
        }
        if (this.mob instanceof EntityCreature creature
                && !creature.isWithinHomeDistanceFromPosition(new BlockPos(target))) {
            return false;
        }
        if (this.mustReach) {
            if (--this.reachCacheTime <= 0) {
                this.reachCache = EMPTY_REACH_CACHE;
            }
            if (this.reachCache == EMPTY_REACH_CACHE) {
                this.reachCache = this.canReach(target) ? CAN_REACH_CACHE : CANT_REACH_CACHE;
            }
            return this.reachCache != CANT_REACH_CACHE;
        }
        return true;
    }

    private boolean canReach(EntityLivingBase target) {
        this.reachCacheTime = reducedTickDelay(10 + this.mob.getRNG().nextInt(5));
        Path path = this.mob.getNavigator().getPathToEntityLiving(target);
        if (path == null) {
            return false;
        }
        PathPoint end = path.getFinalPathPoint();
        if (end == null) {
            return false;
        }
        int dx = end.x - MathHelper.floor(target.posX);
        int dz = end.z - MathHelper.floor(target.posZ);
        return (double) (dx * dx + dz * dz) <= 2.25D;
    }

    public TargetGoal setUnseenMemoryTicks(int ticks) {
        this.unseenMemoryTicks = ticks;
        return this;
    }
}
