package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/**
 * Forge：EntityItemPickupEvent / PlayerEvent.ItemPickupEvent；NeoForge 1.21.1：ItemEntityPickupEvent。
 * 成员照 Forge 的名字和继承关系（玩家是 {@link #getEntity()}）。
 */
public abstract class ItemEntityPickupEvent extends PlayerEvent {

    protected ItemEntityPickupEvent(EntityPlayer player) {
        super(player);
    }

    /** Forge：EntityItemPickupEvent；NeoForge 1.21.1：ItemEntityPickupEvent.Pre。取消则不捡。 */
    public static class Pre extends ItemEntityPickupEvent implements ICancellableEvent {

        private final EntityItem item;

        public Pre(EntityPlayer player, EntityItem item) {
            super(player);
            this.item = item;
        }

        public EntityItem getItem() {
            return item;
        }
    }

    /** Forge：PlayerEvent.ItemPickupEvent；NeoForge 1.21.1：ItemEntityPickupEvent.Post。 */
    public static class Post extends ItemEntityPickupEvent {

        private final EntityItem originalEntity;
        private final ItemStack stack;

        /** {@code stack} 是捡起的那份的拷贝，由发事件的一方拷好。 */
        public Post(EntityPlayer player, EntityItem originalEntity, ItemStack stack) {
            super(player);
            this.originalEntity = originalEntity;
            this.stack = stack;
        }

        public ItemStack getStack() {
            return stack;
        }

        public EntityItem getOriginalEntity() {
            return originalEntity;
        }
    }
}
