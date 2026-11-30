package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：ItemTossEvent；NeoForge 1.21.1：ItemTossEvent。取消则掉落物不进世界。 */
public class ItemTossEvent extends ItemEvent implements ICancellableEvent {

    private final EntityPlayer player;

    public ItemTossEvent(EntityItem itemEntity, EntityPlayer player) {
        super(itemEntity);
        this.player = player;
    }

    public EntityPlayer getPlayer() {
        return player;
    }
}
