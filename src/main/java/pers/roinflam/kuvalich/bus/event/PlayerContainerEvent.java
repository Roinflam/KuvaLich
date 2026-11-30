package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;

/** Forge：PlayerContainerEvent；NeoForge 1.21.1：PlayerContainerEvent。 */
public abstract class PlayerContainerEvent extends PlayerEvent {

    private final Container container;

    protected PlayerContainerEvent(EntityPlayer player, Container container) {
        super(player);
        this.container = container;
    }

    public Container getContainer() {
        return container;
    }

    /** Forge：PlayerContainerEvent.Open；NeoForge 1.21.1：PlayerContainerEvent.Open。 */
    public static class Open extends PlayerContainerEvent {

        public Open(EntityPlayer player, Container container) {
            super(player, container);
        }
    }
}
