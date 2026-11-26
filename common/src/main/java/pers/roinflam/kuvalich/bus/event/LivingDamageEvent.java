package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：LivingDamageEvent；NeoForge 1.21.1：LivingDamageEvent。 */
public abstract class LivingDamageEvent extends LivingEvent {

    private final DamageSource source;

    protected LivingDamageEvent(LivingEntity entity, DamageSource source) {
        super(entity);
        this.source = source;
    }

    public DamageSource getSource() {
        return source;
    }

    /**
     * Forge：LivingDamageEvent（护甲、抗性、吸收之后，扣血之前）；NeoForge 1.21.1：LivingDamageEvent.Pre。
     * 1.20.1 可取消，取消或改到 0 及以下就不扣血；NeoForge 那边不可取消、改用 {@code setNewDamage}。
     */
    public static class Pre extends LivingDamageEvent implements ICancellableEvent {

        private float amount;

        public Pre(LivingEntity entity, DamageSource source, float amount) {
            super(entity, source);
            this.amount = amount;
        }

        public float getAmount() {
            return amount;
        }

        public void setAmount(float amount) {
            this.amount = amount;
        }
    }
}
