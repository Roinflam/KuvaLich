package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import javax.annotation.Nullable;

/**
 * Forge：LivingChangeTargetEvent；NeoForge 1.21.1：LivingChangeTargetEvent（成员改叫 getNewAboutToBeSetTarget 等）。
 * 成员照 Forge 1.20.1 的名字。取消则不换目标。
 */
public class LivingChangeTargetEvent extends LivingEvent implements ICancellableEvent {

    @Nullable
    private final EntityLivingBase originalTarget;
    @Nullable
    private EntityLivingBase newTarget;

    public LivingChangeTargetEvent(EntityLivingBase entity, @Nullable EntityLivingBase originalTarget) {
        super(entity);
        this.originalTarget = originalTarget;
        this.newTarget = originalTarget;
    }

    @Nullable
    public EntityLivingBase getOriginalTarget() {
        return originalTarget;
    }

    @Nullable
    public EntityLivingBase getNewTarget() {
        return newTarget;
    }

    public void setNewTarget(@Nullable EntityLivingBase newTarget) {
        this.newTarget = newTarget;
    }
}
