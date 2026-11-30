package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;

// 1.20.1 HurtByTargetGoal = 1.12.2 EntityAIHurtByTarget，不叫同伴帮忙（1.20.1 默认也不叫）。
// 1.20.1 的可变参数是「被这些类打了不还手」，1.12.2 原版的可变参数意思不同（不叫哪些同伴），这里自己判
public class HurtByTargetGoal extends EntityAIHurtByTarget {

    private final Class<?>[] toIgnoreDamage;

    public HurtByTargetGoal(EntityCreature mob, Class<?>... toIgnoreDamage) {
        super(mob, false);
        this.toIgnoreDamage = toIgnoreDamage;
    }

    @Override
    public boolean shouldExecute() {
        EntityLivingBase attacker = this.taskOwner.getRevengeTarget();
        if (attacker != null) {
            for (Class<?> c : this.toIgnoreDamage) {
                if (c.isAssignableFrom(attacker.getClass())) {
                    return false;
                }
            }
        }
        return super.shouldExecute();
    }
}
