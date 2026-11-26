package pers.roinflam.kuvalich.bus.event;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Forge：PlayerContainerEvent；NeoForge 1.21.1：PlayerContainerEvent。 */
public abstract class PlayerContainerEvent extends PlayerEvent {

    private final AbstractContainerMenu container;

    protected PlayerContainerEvent(Player player, AbstractContainerMenu container) {
        super(player);
        this.container = container;
    }

    public AbstractContainerMenu getContainer() {
        return container;
    }

    /** Forge：PlayerContainerEvent.Open；NeoForge 1.21.1：PlayerContainerEvent.Open。 */
    public static class Open extends PlayerContainerEvent {

        public Open(Player player, AbstractContainerMenu container) {
            super(player, container);
        }
    }
}
