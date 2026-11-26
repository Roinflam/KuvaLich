package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.LivingEntity;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import javax.annotation.Nullable;

/**
 * Forge：LivingChangeTargetEvent；NeoForge 1.21.1：LivingChangeTargetEvent（成员改叫 getNewAboutToBeSetTarget 等）。
 * 成员照 Forge 1.20.1 的名字。取消则不换目标。
 */
public class LivingChangeTargetEvent extends LivingEvent implements ICancellableEvent {

    @Nullable
    private final LivingEntity originalTarget;
    @Nullable
    private LivingEntity newTarget;

    public LivingChangeTargetEvent(LivingEntity entity, @Nullable LivingEntity originalTarget) {
        super(entity);
        this.originalTarget = originalTarget;
        this.newTarget = originalTarget;
    }

    @Nullable
    public LivingEntity getOriginalTarget() {
        return originalTarget;
    }

    @Nullable
    public LivingEntity getNewTarget() {
        return newTarget;
    }

    public void setNewTarget(@Nullable LivingEntity newTarget) {
        this.newTarget = newTarget;
    }
}
