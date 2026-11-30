package pers.roinflam.kuvalich.bus.event;

import net.minecraft.entity.player.EntityPlayer;

/**
 * Forge：TickEvent.PlayerTickEvent；NeoForge 1.21.1：PlayerTickEvent。两端都发；
 * Forge 的 {@code side} 字段没有了，要分端用 {@code getEntity().level().isClientSide()}。
 */
public abstract class PlayerTickEvent extends PlayerEvent {

    protected PlayerTickEvent(EntityPlayer player) {
        super(player);
    }

    /** Forge：TickEvent.PlayerTickEvent（START）；NeoForge 1.21.1：PlayerTickEvent.Pre。 */
    public static class Pre extends PlayerTickEvent {

        public Pre(EntityPlayer player) {
            super(player);
        }
    }

    /** Forge：TickEvent.PlayerTickEvent（END）；NeoForge 1.21.1：PlayerTickEvent.Post。 */
    public static class Post extends PlayerTickEvent {

        public Post(EntityPlayer player) {
            super(player);
        }
    }
}
