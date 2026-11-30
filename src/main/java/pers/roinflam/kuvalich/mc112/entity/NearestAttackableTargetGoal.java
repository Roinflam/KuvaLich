package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;

import javax.annotation.Nullable;
import java.util.function.Predicate;

// 1.20.1 NearestAttackableTargetGoal = 1.12.2 EntityAINearestAttackableTarget；mustReach 对 1.12.2 的 nearbyOnly。
// 抽签间隔照 1.20.1 先折半（同 RandomStrollGoal）
public class NearestAttackableTargetGoal<T extends EntityLivingBase> extends EntityAINearestAttackableTarget<T> {

    private static final int DEFAULT_RANDOM_INTERVAL = 10;

    public NearestAttackableTargetGoal(EntityCreature mob, Class<T> targetType, boolean mustSee) {
        this(mob, targetType, DEFAULT_RANDOM_INTERVAL, mustSee, false, null);
    }

    public NearestAttackableTargetGoal(EntityCreature mob, Class<T> targetType, boolean mustSee, boolean mustReach) {
        this(mob, targetType, DEFAULT_RANDOM_INTERVAL, mustSee, mustReach, null);
    }

    public NearestAttackableTargetGoal(EntityCreature mob, Class<T> targetType, int randomInterval, boolean mustSee,
                                       boolean mustReach, @Nullable Predicate<EntityLivingBase> targetPredicate) {
        super(mob, targetType, Goal.reducedTickDelay(randomInterval), mustSee, mustReach,
                targetPredicate == null ? null : t -> t != null && targetPredicate.test(t));
    }
}
