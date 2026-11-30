package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAILookIdle;

// 1.20.1 RandomLookAroundGoal = 1.12.2 EntityAILookIdle
public class RandomLookAroundGoal extends EntityAILookIdle {

    public RandomLookAroundGoal(EntityLiving mob) {
        super(mob);
    }
}
