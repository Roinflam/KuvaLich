package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：ItemTossEvent；NeoForge 1.21.1：ItemTossEvent。取消则掉落物不进世界。 */
public class ItemTossEvent extends ItemEvent implements ICancellableEvent {

    private final Player player;

    public ItemTossEvent(ItemEntity itemEntity, Player player) {
        super(itemEntity);
        this.player = player;
    }

    public Player getPlayer() {
        return player;
    }
}
