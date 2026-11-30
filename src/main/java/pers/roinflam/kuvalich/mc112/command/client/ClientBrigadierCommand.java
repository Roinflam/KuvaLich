package pers.roinflam.kuvalich.mc112.command.client;

import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.client.IClientCommand;
import pers.roinflam.kuvalich.mc112.command.BrigadierCommand;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;

import javax.annotation.Nullable;

/** 登记进 ClientCommandHandler 的那一条：在本地执行，不发给服务端。 */
public class ClientBrigadierCommand extends BrigadierCommand implements IClientCommand {

    public ClientBrigadierCommand(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        super(dispatcher, name);
    }

    @Override
    protected CommandSourceStack createSource(@Nullable MinecraftServer server, ICommandSender sender) {
        return new ClientCommandSourceStack(sender, getName());
    }

    @Override
    public boolean allowUsageWithoutPrefix(ICommandSender sender, String message) {
        return false;
    }
}
