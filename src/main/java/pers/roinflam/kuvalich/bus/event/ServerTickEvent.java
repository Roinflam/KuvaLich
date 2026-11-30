package pers.roinflam.kuvalich.bus.event;

import net.minecraft.server.MinecraftServer;
import pers.roinflam.kuvalich.bus.Event;

import java.util.function.BooleanSupplier;

/** Forge：TickEvent.ServerTickEvent；NeoForge 1.21.1：ServerTickEvent。 */
public abstract class ServerTickEvent extends Event {

    private final BooleanSupplier hasTime;
    private final MinecraftServer server;

    protected ServerTickEvent(BooleanSupplier hasTime, MinecraftServer server) {
        this.hasTime = hasTime;
        this.server = server;
    }

    public MinecraftServer getServer() {
        return server;
    }

    /** Forge 叫 {@code haveTime()}。 */
    public boolean hasTime() {
        return hasTime.getAsBoolean();
    }

    /** Forge：TickEvent.ServerTickEvent（START）；NeoForge 1.21.1：ServerTickEvent.Pre。 */
    public static class Pre extends ServerTickEvent {

        public Pre(BooleanSupplier hasTime, MinecraftServer server) {
            super(hasTime, server);
        }
    }

    /** Forge：TickEvent.ServerTickEvent（END）；NeoForge 1.21.1：ServerTickEvent.Post。 */
    public static class Post extends ServerTickEvent {

        public Post(BooleanSupplier hasTime, MinecraftServer server) {
            super(hasTime, server);
        }
    }
}
