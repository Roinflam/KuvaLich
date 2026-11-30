package pers.roinflam.kuvalich.client.mercy;

import net.minecraftforge.fml.relauncher.Side;
import pers.roinflam.kuvalich.mc112.command.client.RegisterClientCommandsEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import pers.roinflam.kuvalich.utils.Reference;

/** 客户端命令事件是 Forge 的，这里只把 {@link MercyHudDevTools} 的命令树挂上去。 */
@Mod.EventBusSubscriber(modid = Reference.MOD_ID, value = Side.CLIENT)
public final class MercyHudDevCommands {

    private MercyHudDevCommands() {
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        MercyHudDevTools.register(event.getDispatcher());
    }
}
