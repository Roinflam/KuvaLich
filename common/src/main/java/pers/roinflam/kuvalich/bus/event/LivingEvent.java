package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.LivingEntity;

/** Forge：LivingEvent；NeoForge 1.21.1：LivingEvent。 */
public abstract class LivingEvent extends EntityEvent {

    protected LivingEvent(LivingEntity entity) {
        super(entity);
    }

    @Override
    public LivingEntity getEntity() {
        return (LivingEntity) super.getEntity();
    }

    /** Forge：LivingEvent.LivingJumpEvent；NeoForge 1.21.1：LivingEvent.LivingJumpEvent。 */
    public static class LivingJumpEvent extends LivingEvent {

        public LivingJumpEvent(LivingEntity entity) {
            super(entity);
        }
    }
}
