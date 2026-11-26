package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/**
 * Forge：LivingAttackEvent（{@code hurt} 开头）；NeoForge 1.21.1：LivingIncomingDamageEvent。
 * 1.20.1 这一段伤害值只读，取消则这一下整个不算（没有受击、没有击退）。
 */
public class LivingIncomingDamageEvent extends LivingEvent implements ICancellableEvent {

    private final DamageSource source;
    private final float amount;

    public LivingIncomingDamageEvent(LivingEntity entity, DamageSource source, float amount) {
        super(entity);
        this.source = source;
        this.amount = amount;
    }

    public DamageSource getSource() {
        return source;
    }

    public float getAmount() {
        return amount;
    }
}
