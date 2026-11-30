package pers.roinflam.kuvalich.bus.event;

import net.minecraft.util.DamageSource;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import java.util.Collection;

/**
 * Forge：LivingDropsEvent；NeoForge 1.21.1：LivingDropsEvent（没有掠夺等级）。
 * {@link #getDrops()} 是发事件的一方收好的那份列表，直接增删；取消则整份都不进世界。
 */
public class LivingDropsEvent extends LivingEvent implements ICancellableEvent {

    private final DamageSource source;
    private final Collection<EntityItem> drops;
    private final int lootingLevel;
    private final boolean recentlyHit;

    public LivingDropsEvent(EntityLivingBase entity, DamageSource source, Collection<EntityItem> drops, int lootingLevel,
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

    public Collection<EntityItem> getDrops() {
        return drops;
    }

    public int getLootingLevel() {
        return lootingLevel;
    }

    public boolean isRecentlyHit() {
        return recentlyHit;
    }
}
