package pers.roinflam.kuvalich.client.mercy;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import pers.roinflam.kuvalich.utils.Reference;

/** 客户端命令事件是 NeoForge 的，这里只把 {@link MercyAnimDevTools} 的命令树挂上去。 */
@EventBusSubscriber(modid = Reference.MOD_ID, value = Dist.CLIENT)
public final class MercyAnimDevCommands {

    private MercyAnimDevCommands() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterClientCommandsEvent event) {
        MercyAnimDevTools.register(event.getDispatcher());
    }
}
