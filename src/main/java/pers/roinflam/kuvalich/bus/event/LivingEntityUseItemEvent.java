package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：LivingEntityUseItemEvent；NeoForge 1.21.1：LivingEntityUseItemEvent。 */
public abstract class LivingEntityUseItemEvent extends LivingEvent {

    private final ItemStack item;
    private int duration;

    protected LivingEntityUseItemEvent(EntityLivingBase entity, ItemStack item, int duration) {
        super(entity);
        this.item = item;
        this.duration = duration;
    }

    public ItemStack getItem() {
        return item;
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    /** Forge：LivingEntityUseItemEvent.Start；NeoForge 1.21.1：LivingEntityUseItemEvent.Start。取消则不开始用。 */
    public static class Start extends LivingEntityUseItemEvent implements ICancellableEvent {

        public Start(EntityLivingBase entity, ItemStack item, int duration) {
            super(entity, item, duration);
        }
    }

    /** Forge：LivingEntityUseItemEvent.Tick；NeoForge 1.21.1：LivingEntityUseItemEvent.Tick。两端都发。 */
    public static class Tick extends LivingEntityUseItemEvent implements ICancellableEvent {

        public Tick(EntityLivingBase entity, ItemStack item, int duration) {
            super(entity, item, duration);
        }
    }
}
