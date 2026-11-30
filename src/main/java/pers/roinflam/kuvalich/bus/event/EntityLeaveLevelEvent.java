package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/** Forge：EntityLeaveLevelEvent；NeoForge 1.21.1：EntityLeaveLevelEvent。两端都发，客户端监听也用这个类。 */
public class EntityLeaveLevelEvent extends EntityEvent {

    private final World level;

    public EntityLeaveLevelEvent(Entity entity, World level) {
        super(entity);
        this.level = level;
    }

    public World getLevel() {
        return level;
    }
}
