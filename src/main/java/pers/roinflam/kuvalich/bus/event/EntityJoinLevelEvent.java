package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：EntityJoinLevelEvent；NeoForge 1.21.1：EntityJoinLevelEvent。取消则实体不进世界。 */
public class EntityJoinLevelEvent extends EntityEvent implements ICancellableEvent {

    private final World level;
    private final boolean loadedFromDisk;

    public EntityJoinLevelEvent(Entity entity, World level) {
        this(entity, level, false);
    }

    public EntityJoinLevelEvent(Entity entity, World level, boolean loadedFromDisk) {
        super(entity);
        this.level = level;
        this.loadedFromDisk = loadedFromDisk;
    }

    public World getLevel() {
        return level;
    }

    public boolean loadedFromDisk() {
        return loadedFromDisk;
    }
}
