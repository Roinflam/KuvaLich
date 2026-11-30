package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAISwimming;

// 1.20.1 FloatGoal = 1.12.2 EntityAISwimming
public class FloatGoal extends EntityAISwimming {

    public FloatGoal(EntityLiving mob) {
        super(mob);
    }
}
