package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：LivingDeathEvent；NeoForge 1.21.1：LivingDeathEvent。取消则不死。 */
public class LivingDeathEvent extends LivingEvent implements ICancellableEvent {

    private final DamageSource source;

    public LivingDeathEvent(LivingEntity entity, DamageSource source) {
        super(entity);
        this.source = source;
    }

    public DamageSource getSource() {
        return source;
    }
}
