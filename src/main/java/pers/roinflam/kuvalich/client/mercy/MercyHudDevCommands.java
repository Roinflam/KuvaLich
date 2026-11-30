package pers.roinflam.kuvalich.client.mercy;

import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientPlayerNetworkEvent;
import pers.roinflam.kuvalich.mc112.command.client.ClientCommands;

/** 客户端命令事件是 Forge 的，这里只把 {@link MercyHudDevTools} 的命令树挂上去。 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class MercyHudDevCommands {

    private MercyHudDevCommands() {
    }

    private static boolean registered;

    // 1.12.2：客户端指令树全局只有一棵、不随进世界重建，第一次进世界时挂一次。
    @SubscribeEvent
    public static void onRegisterClientCommands(ClientPlayerNetworkEvent.LoggingIn event) {
        if (!registered) {
            registered = true;
            ClientCommands.register(MercyHudDevTools::register);
        }
    }
}
