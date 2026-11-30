package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIWander;

// 1.20.1 RandomStrollGoal = 1.12.2 EntityAIWander。1.20.1 每两 tick 抽一次、间隔先折半，这里同样折半，
// 实体的选择器配了 GoalSelectors.matchTickRate 时平均多久闲逛一次就和 1.20.1 一样
public class RandomStrollGoal extends EntityAIWander {

    public static final int DEFAULT_INTERVAL = 120;

    public RandomStrollGoal(EntityCreature mob, double speedModifier) {
        this(mob, speedModifier, DEFAULT_INTERVAL);
    }

    public RandomStrollGoal(EntityCreature mob, double speedModifier, int interval) {
        super(mob, speedModifier, Goal.reducedTickDelay(interval));
    }
}
