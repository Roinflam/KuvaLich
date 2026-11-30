package pers.roinflam.kuvalich.bus.event;

import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.CommandBuildContext;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.bus.Event;

/** Forge：RegisterCommandsEvent；NeoForge 1.21.1：RegisterCommandsEvent。 */
public class RegisterCommandsEvent extends Event {

    private final CommandDispatcher<CommandSourceStack> dispatcher;
    private final Commands.CommandSelection selection;
    private final CommandBuildContext context;

    public RegisterCommandsEvent(CommandDispatcher<CommandSourceStack> dispatcher, Commands.CommandSelection selection,
                                 CommandBuildContext context) {
        this.dispatcher = dispatcher;
        this.selection = selection;
        this.context = context;
    }

    public CommandDispatcher<CommandSourceStack> getDispatcher() {
        return dispatcher;
    }

    public Commands.CommandSelection getCommandSelection() {
        return selection;
    }

    public CommandBuildContext getBuildContext() {
        return context;
    }
}
