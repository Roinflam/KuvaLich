package pers.roinflam.kuvalich.bus.event;

import net.minecraft.server.MinecraftServer;

/** Forge：ServerStoppedEvent；NeoForge 1.21.1：ServerStoppedEvent。 */
public class ServerStoppedEvent extends ServerLifecycleEvent {

    public ServerStoppedEvent(MinecraftServer server) {
        super(server);
    }
}
