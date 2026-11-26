package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.LivingEntity;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：LivingHealEvent；NeoForge 1.21.1：LivingHealEvent。取消则不回血。 */
public class LivingHealEvent extends LivingEvent implements ICancellableEvent {

    private float amount;

    public LivingHealEvent(LivingEntity entity, float amount) {
        super(entity);
        this.amount = amount;
    }

    public float getAmount() {
        return amount;
    }

    public void setAmount(float amount) {
        this.amount = amount;
    }
}
