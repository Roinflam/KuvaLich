package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/**
 * Forge：LivingHurtEvent（{@code actuallyHurt} 开头，护甲和抗性减免之前）；NeoForge 1.21.1 没有这一段，
 * 并进了 LivingIncomingDamageEvent。1.20.1 的监听靠前后三段各自的时机，所以照留。
 */
public class LivingHurtEvent extends LivingEvent implements ICancellableEvent {

    private final DamageSource source;
    private float amount;

    public LivingHurtEvent(LivingEntity entity, DamageSource source, float amount) {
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

    public void setAmount(float amount) {
        this.amount = amount;
    }
}
