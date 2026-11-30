package pers.roinflam.kuvalich.mc112.command;

/** 1.12.2 的参数类型不查注册表，这里只是占位，让注册指令的事件签名和 1.20.1 一样。 */
public final class CommandBuildContext {

    public static final CommandBuildContext INSTANCE = new CommandBuildContext();

    private CommandBuildContext() {
    }
}
