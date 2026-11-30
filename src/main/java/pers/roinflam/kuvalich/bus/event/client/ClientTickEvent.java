package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.bus.Event;

// Forge: TickEvent.ClientTickEvent（phase START / END）；NeoForge 1.21.1: ClientTickEvent.Pre / Post
public abstract class ClientTickEvent extends Event {

    public abstract static class Pre extends ClientTickEvent {
    }

    public abstract static class Post extends ClientTickEvent {
    }
}
