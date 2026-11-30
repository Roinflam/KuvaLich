package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：AttackEntityEvent；NeoForge 1.21.1：AttackEntityEvent。玩家近战出手前（{@code Player#attack} 开头），取消则这一击不打。 */
public class AttackEntityEvent extends PlayerEvent implements ICancellableEvent {

    private final Entity target;

    public AttackEntityEvent(EntityPlayer player, Entity target) {
        super(player);
        this.target = target;
    }

    public Entity getTarget() {
        return target;
    }
}
