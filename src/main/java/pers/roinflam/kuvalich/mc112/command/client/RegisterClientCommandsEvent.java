package pers.roinflam.kuvalich.mc112.command.client;

import net.minecraftforge.fml.common.eventhandler.Event;
import pers.roinflam.kuvalich.mc112.command.CommandBuildContext;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;

/**
 * 1.12.2 的 Forge 没有这个事件，由 {@link ClientCommands#init()} 在 Forge 总线上发一次，
 * 订阅写法和 1.20.1 的 RegisterClientCommandsEvent 一样。
 */
public class RegisterClientCommandsEvent extends Event {

    private final CommandDispatcher<CommandSourceStack> dispatcher;

    // Forge 1.12.2 登记订阅时要用无参构造建一个实例
    public RegisterClientCommandsEvent() {
        this(new CommandDispatcher<>());
    }

    public RegisterClientCommandsEvent(CommandDispatcher<CommandSourceStack> dispatcher) {
        this.dispatcher = dispatcher;
    }

    public CommandDispatcher<CommandSourceStack> getDispatcher() {
        return dispatcher;
    }

    public CommandBuildContext getBuildContext() {
        return CommandBuildContext.INSTANCE;
    }
}
