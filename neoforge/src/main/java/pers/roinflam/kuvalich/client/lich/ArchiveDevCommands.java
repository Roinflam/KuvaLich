package pers.roinflam.kuvalich.client.lich;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import pers.roinflam.kuvalich.utils.Reference;

/** 客户端命令事件是 NeoForge 的，这里只把 {@link ArchiveDevTools} 的命令树挂上去。 */
@EventBusSubscriber(modid = Reference.MOD_ID, value = Dist.CLIENT)
public final class ArchiveDevCommands {

    private ArchiveDevCommands() {
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        ArchiveDevTools.register(event.getDispatcher());
    }
}
