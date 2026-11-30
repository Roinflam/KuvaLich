package pers.roinflam.kuvalich.mc112.command;

import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.ArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.builder.LiteralArgumentBuilder;
import pers.roinflam.kuvalich.mc112.command.brigadier.builder.RequiredArgumentBuilder;
import pers.roinflam.kuvalich.mc112.command.brigadier.tree.CommandNode;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务端指令树：开服时建一个分发器，各处往里注册，再给每个根节点登记一条 {@link BrigadierCommand}。
 */
public class Commands {

    static {
        LegacyExceptions.install();
    }

    private final CommandSelection selection;
    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();

    public Commands(CommandSelection selection) {
        this.selection = selection;
    }

    public CommandDispatcher<CommandSourceStack> getDispatcher() {
        return dispatcher;
    }

    public CommandSelection getSelection() {
        return selection;
    }

    /** 分发器里有几个根就登记几条；同名的根在 Brigadier 里已经合并，三处往 /kuvalich 下挂只登记一次。 */
    public void registerTo(FMLServerStartingEvent event) {
        for (BrigadierCommand command : bridges(dispatcher)) {
            event.registerServerCommand(command);
        }
    }

    public static List<BrigadierCommand> bridges(CommandDispatcher<CommandSourceStack> dispatcher) {
        List<BrigadierCommand> out = new ArrayList<>();
        for (CommandNode<CommandSourceStack> node : dispatcher.getRoot().getChildren()) {
            out.add(new BrigadierCommand(dispatcher, node.getName()));
        }
        return out;
    }

    public static LiteralArgumentBuilder<CommandSourceStack> literal(String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    public static <T> RequiredArgumentBuilder<CommandSourceStack, T> argument(String name, ArgumentType<T> type) {
        return RequiredArgumentBuilder.argument(name, type);
    }

    public enum CommandSelection {
        ALL(true, true),
        DEDICATED(false, true),
        INTEGRATED(true, false);

        public final boolean includeIntegrated;
        public final boolean includeDedicated;

        CommandSelection(boolean includeIntegrated, boolean includeDedicated) {
            this.includeIntegrated = includeIntegrated;
            this.includeDedicated = includeDedicated;
        }

        public static CommandSelection of(boolean dedicated) {
            return dedicated ? DEDICATED : INTEGRATED;
        }
    }
}
