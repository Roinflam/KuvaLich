package pers.roinflam.kuvalich.bus.event;

import net.minecraft.server.MinecraftServer;

/** Forge：ServerStoppingEvent；NeoForge 1.21.1：ServerStoppingEvent。 */
public class ServerStoppingEvent extends ServerLifecycleEvent {

    public ServerStoppingEvent(MinecraftServer server) {
        super(server);
    }
}
