package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/**
 * Forge：LivingEvent.LivingTickEvent；NeoForge 1.21.1：EntityTickEvent。
 * 1.20.1 只对生物发，所以挂在 {@link LivingEvent} 下、{@link #getEntity()} 是生物；NeoForge 对所有实体发，到那边监听要自己判类型。
 */
public abstract class EntityTickEvent extends LivingEvent {

    protected EntityTickEvent(EntityLivingBase entity) {
        super(entity);
    }

    /** Forge：LivingEvent.LivingTickEvent（{@code LivingEntity#tick} 开头）；NeoForge 1.21.1：EntityTickEvent.Pre。取消则这一 tick 不跑。 */
    public static class Pre extends EntityTickEvent implements ICancellableEvent {

        public Pre(EntityLivingBase entity) {
            super(entity);
        }
    }
}
