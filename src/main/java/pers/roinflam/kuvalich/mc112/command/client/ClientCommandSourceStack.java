package pers.roinflam.kuvalich.mc112.command.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.command.ICommandSender;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** 客户端指令的源：照 Forge 1.20.1 的 ClientCommandSourceStack，回复总是显示，不通知管理员。 */
public class ClientCommandSourceStack extends CommandSourceStack {

    public ClientCommandSourceStack(ICommandSender sender, String commandName) {
        super(sender, null, commandName);
    }

    @Override
    protected boolean acceptsSuccess() {
        return true;
    }

    @Override
    protected boolean acceptsFailure() {
        return true;
    }

    @Override
    protected boolean shouldInformAdmins() {
        return false;
    }

    @Override
    public Collection<String> getOnlinePlayerNames() {
        NetHandlerPlayClient connection = Minecraft.getMinecraft().getConnection();
        List<String> names = new ArrayList<>();
        if (connection != null) {
            for (NetworkPlayerInfo info : connection.getPlayerInfoMap()) {
                names.add(info.getGameProfile().getName());
            }
        }
        return names;
    }
}
