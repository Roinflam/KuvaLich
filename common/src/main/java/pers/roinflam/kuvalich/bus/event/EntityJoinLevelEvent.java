package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：EntityJoinLevelEvent；NeoForge 1.21.1：EntityJoinLevelEvent。取消则实体不进世界。 */
public class EntityJoinLevelEvent extends EntityEvent implements ICancellableEvent {

    private final Level level;
    private final boolean loadedFromDisk;

    public EntityJoinLevelEvent(Entity entity, Level level) {
        this(entity, level, false);
    }

    public EntityJoinLevelEvent(Entity entity, Level level, boolean loadedFromDisk) {
        super(entity);
        this.level = level;
        this.loadedFromDisk = loadedFromDisk;
    }

    public Level getLevel() {
        return level;
    }

    public boolean loadedFromDisk() {
        return loadedFromDisk;
    }
}
