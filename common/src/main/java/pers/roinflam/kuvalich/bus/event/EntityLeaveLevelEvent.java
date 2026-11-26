package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Forge：EntityLeaveLevelEvent；NeoForge 1.21.1：EntityLeaveLevelEvent。两端都发，客户端监听也用这个类。 */
public class EntityLeaveLevelEvent extends EntityEvent {

    private final Level level;

    public EntityLeaveLevelEvent(Entity entity, Level level) {
        super(entity);
        this.level = level;
    }

    public Level getLevel() {
        return level;
    }
}
