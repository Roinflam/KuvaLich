package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import pers.roinflam.kuvalich.mc112.util.Reflect;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

// 1.20.1 GoalSelector 的几个方法落到 EntityAITasks 上
public final class GoalSelectors {

    private static final Field TICK_RATE = Reflect.field(EntityAITasks.class, "tickRate", "field_75779_e");

    private GoalSelectors() {
    }

    public static void addGoal(EntityAITasks selector, int priority, EntityAIBase goal) {
        selector.addTask(priority, goal);
    }

    public static void removeGoal(EntityAITasks selector, EntityAIBase goal) {
        selector.removeTask(goal);
    }

    // 1.20.1：先停掉在跑的，再整个移除；removeTask 两件事一起做
    public static void removeAllGoals(EntityAITasks selector, Predicate<EntityAIBase> filter) {
        List<EntityAIBase> matched = new ArrayList<>();
        for (EntityAITasks.EntityAITaskEntry entry : selector.taskEntries) {
            if (filter.test(entry.action)) {
                matched.add(entry.action);
            }
        }
        for (EntityAIBase goal : matched) {
            selector.removeTask(goal);
        }
    }

    // 1.20.1 每两 tick 判一次哪些目标该开始，1.12.2 默认每三 tick；改成两 tick，
    // 照 1.20.1 写的间隔、冷却（canUse 里数次数的那些）才和 1.20.1 一样长
    public static void matchTickRate(EntityAITasks selector) {
        Reflect.set(TICK_RATE, selector, 2);
    }
}
