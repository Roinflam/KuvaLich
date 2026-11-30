package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.bus.Event;

// Forge: TickEvent.RenderTickEvent（phase START / END）；NeoForge 1.21.1: RenderFrameEvent.Pre / Post
public abstract class RenderFrameEvent extends Event {

    /** Forge 的 {@code renderTickTime}。 */
    public abstract float getPartialTick();

    public abstract static class Pre extends RenderFrameEvent {
    }

    public abstract static class Post extends RenderFrameEvent {
    }
}
