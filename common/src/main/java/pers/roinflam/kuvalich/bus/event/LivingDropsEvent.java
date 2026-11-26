package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import java.util.Collection;

/**
 * Forge：LivingDropsEvent；NeoForge 1.21.1：LivingDropsEvent（没有掠夺等级）。
 * {@link #getDrops()} 是发事件的一方收好的那份列表，直接增删；取消则整份都不进世界。
 */
public class LivingDropsEvent extends LivingEvent implements ICancellableEvent {

    private final DamageSource source;
    private final Collection<ItemEntity> drops;
    private final int lootingLevel;
    private final boolean recentlyHit;

    public LivingDropsEvent(LivingEntity entity, DamageSource source, Collection<ItemEntity> drops, int lootingLevel,
                            boolean recentlyHit) {
        super(entity);
        this.source = source;
        this.drops = drops;
        this.lootingLevel = lootingLevel;
        this.recentlyHit = recentlyHit;
    }

    public DamageSource getSource() {
        return source;
    }

    public Collection<ItemEntity> getDrops() {
        return drops;
    }

    public int getLootingLevel() {
        return lootingLevel;
    }

    public boolean isRecentlyHit() {
        return recentlyHit;
    }
}
