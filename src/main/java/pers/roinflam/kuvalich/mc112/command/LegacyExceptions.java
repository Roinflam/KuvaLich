package pers.roinflam.kuvalich.mc112.command;

import net.minecraft.util.text.TextComponentTranslation;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.BuiltInExceptions;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.Dynamic2CommandExceptionType;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.DynamicCommandExceptionType;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.SimpleCommandExceptionType;

/**
 * 1.20.1 的 Brigadier 报错走原版语言文件；1.12.2 的语言文件里没有那些键，能对上 1.12.2 原有键的
 * （数字越界、数字和布尔值格式不对、指令语法不对）换成 1.12.2 的键，其余保留 Brigadier 自带的英文。
 */
final class LegacyExceptions extends BuiltInExceptions {

    private static final Dynamic2CommandExceptionType TOO_SMALL = new Dynamic2CommandExceptionType(
            (found, min) -> message("commands.generic.num.tooSmall", found, min));
    private static final Dynamic2CommandExceptionType TOO_BIG = new Dynamic2CommandExceptionType(
            (found, max) -> message("commands.generic.num.tooBig", found, max));
    private static final DynamicCommandExceptionType INVALID_NUMBER = new DynamicCommandExceptionType(
            value -> message("commands.generic.num.invalid", value));
    private static final DynamicCommandExceptionType INVALID_BOOL = new DynamicCommandExceptionType(
            value -> message("commands.generic.boolean.invalid", value));
    private static final SimpleCommandExceptionType SYNTAX = new SimpleCommandExceptionType(
            message("commands.generic.syntax"));

    private static boolean installed;

    private LegacyExceptions() {
    }

    static synchronized void install() {
        if (!installed) {
            CommandSyntaxException.BUILT_IN_EXCEPTIONS = new LegacyExceptions();
            installed = true;
        }
    }

    private static ComponentMessage message(String key, Object... args) {
        return new ComponentMessage(new TextComponentTranslation(key, args));
    }

    @Override
    public Dynamic2CommandExceptionType doubleTooLow() {
        return TOO_SMALL;
    }

    @Override
    public Dynamic2CommandExceptionType doubleTooHigh() {
        return TOO_BIG;
    }

    @Override
    public Dynamic2CommandExceptionType floatTooLow() {
        return TOO_SMALL;
    }

    @Override
    public Dynamic2CommandExceptionType floatTooHigh() {
        return TOO_BIG;
    }

    @Override
    public Dynamic2CommandExceptionType integerTooLow() {
        return TOO_SMALL;
    }

    @Override
    public Dynamic2CommandExceptionType integerTooHigh() {
        return TOO_BIG;
    }

    @Override
    public Dynamic2CommandExceptionType longTooLow() {
        return TOO_SMALL;
    }

    @Override
    public Dynamic2CommandExceptionType longTooHigh() {
        return TOO_BIG;
    }

    @Override
    public DynamicCommandExceptionType readerInvalidBool() {
        return INVALID_BOOL;
    }

    @Override
    public DynamicCommandExceptionType readerInvalidInt() {
        return INVALID_NUMBER;
    }

    @Override
    public DynamicCommandExceptionType readerInvalidLong() {
        return INVALID_NUMBER;
    }

    @Override
    public DynamicCommandExceptionType readerInvalidDouble() {
        return INVALID_NUMBER;
    }

    @Override
    public DynamicCommandExceptionType readerInvalidFloat() {
        return INVALID_NUMBER;
    }

    @Override
    public SimpleCommandExceptionType dispatcherUnknownCommand() {
        return SYNTAX;
    }

    @Override
    public SimpleCommandExceptionType dispatcherUnknownArgument() {
        return SYNTAX;
    }
}
