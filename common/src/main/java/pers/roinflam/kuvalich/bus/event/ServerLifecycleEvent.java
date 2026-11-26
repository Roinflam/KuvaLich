package pers.roinflam.kuvalich.bus.event;

import net.minecraft.server.MinecraftServer;
import pers.roinflam.kuvalich.bus.Event;

/** Forge：ServerLifecycleEvent；NeoForge 1.21.1：ServerLifecycleEvent。 */
public abstract class ServerLifecycleEvent extends Event {

    private final MinecraftServer server;

    protected ServerLifecycleEvent(MinecraftServer server) {
        this.server = server;
    }

    public MinecraftServer getServer() {
        return server;
    }
}
