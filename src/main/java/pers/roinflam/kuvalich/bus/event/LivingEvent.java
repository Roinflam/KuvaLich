package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.EntityLivingBase;

/** Forge：LivingEvent；NeoForge 1.21.1：LivingEvent。 */
public abstract class LivingEvent extends EntityEvent {

    protected LivingEvent(EntityLivingBase entity) {
        super(entity);
    }

    @Override
    public EntityLivingBase getEntity() {
        return (EntityLivingBase) super.getEntity();
    }

    /** Forge：LivingEvent.LivingJumpEvent；NeoForge 1.21.1：LivingEvent.LivingJumpEvent。 */
    public static class LivingJumpEvent extends LivingEvent {

        public LivingJumpEvent(EntityLivingBase entity) {
            super(entity);
        }
    }
}
