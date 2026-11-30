package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIWatchClosest;

// 1.20.1 LookAtPlayerGoal = 1.12.2 EntityAIWatchClosest（默认概率 0.02，同 1.20.1）
public class LookAtPlayerGoal extends EntityAIWatchClosest {

    public LookAtPlayerGoal(EntityLiving mob, Class<? extends Entity> lookAtType, float lookDistance) {
        super(mob, lookAtType, lookDistance);
    }

    public LookAtPlayerGoal(EntityLiving mob, Class<? extends Entity> lookAtType, float lookDistance, float probability) {
        super(mob, lookAtType, lookDistance, probability);
    }
}
