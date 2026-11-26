package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.bus.Event;

// Forge: ClientPlayerNetworkEvent；NeoForge 1.21.1: ClientPlayerNetworkEvent
public abstract class ClientPlayerNetworkEvent extends Event {

    public abstract static class LoggingIn extends ClientPlayerNetworkEvent {
    }

    public abstract static class LoggingOut extends ClientPlayerNetworkEvent {
    }

    /** 重生、换维度后本地玩家对象换了一个。 */
    public abstract static class Clone extends ClientPlayerNetworkEvent {
    }
}
