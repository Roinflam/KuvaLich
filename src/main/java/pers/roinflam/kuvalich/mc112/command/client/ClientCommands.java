package pers.roinflam.kuvalich.mc112.command.client;

import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.brigadier.tree.CommandNode;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 客户端指令的登记口。1.20.1 每次进世界重建一遍客户端指令树；1.12.2 的 ClientCommandHandler 是全局的，
 * 这里只在客户端初始化时建一次。只从客户端入口调用。
 */
public final class ClientCommands {

    private static final CommandDispatcher<CommandSourceStack> DISPATCHER = new CommandDispatcher<>();
    private static final Set<String> BRIDGED = new HashSet<>();
    private static boolean initialized;

    private ClientCommands() {
    }

    public static CommandDispatcher<CommandSourceStack> getDispatcher() {
        return DISPATCHER;
    }

    /** 发 {@link RegisterClientCommandsEvent}，再把新出现的根节点登记进 ClientCommandHandler。 */
    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        MinecraftForge.EVENT_BUS.post(new RegisterClientCommandsEvent(DISPATCHER));
        bridgeNewRoots();
    }

    /** 不走事件、直接往客户端指令树里注册。 */
    public static synchronized void register(Consumer<CommandDispatcher<CommandSourceStack>> registrar) {
        registrar.accept(DISPATCHER);
        bridgeNewRoots();
    }

    private static void bridgeNewRoots() {
        for (CommandNode<CommandSourceStack> node : DISPATCHER.getRoot().getChildren()) {
            if (BRIDGED.add(node.getName())) {
                ClientCommandHandler.instance.registerCommand(new ClientBrigadierCommand(DISPATCHER, node.getName()));
            }
        }
    }
}
