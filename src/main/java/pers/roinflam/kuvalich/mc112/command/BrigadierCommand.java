package pers.roinflam.kuvalich.mc112.command;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.brigadier.ParseResults;
import pers.roinflam.kuvalich.mc112.command.brigadier.context.CommandContextBuilder;
import pers.roinflam.kuvalich.mc112.command.brigadier.context.SuggestionContext;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import pers.roinflam.kuvalich.mc112.command.brigadier.suggestion.Suggestion;
import pers.roinflam.kuvalich.mc112.command.brigadier.suggestion.Suggestions;
import pers.roinflam.kuvalich.mc112.command.brigadier.suggestion.SuggestionsBuilder;
import pers.roinflam.kuvalich.mc112.command.brigadier.tree.CommandNode;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 把分发器里的一个根节点登记成 1.12.2 的指令：输入拼回整句交给 Brigadier 执行，补全取 Brigadier 的建议。
 * 权限由根节点的 requires 判，1.12.2 的权限级别不另设。
 */
public class BrigadierCommand extends CommandBase {

    static {
        LegacyExceptions.install();
    }

    protected final CommandDispatcher<CommandSourceStack> dispatcher;
    private final String name;

    public BrigadierCommand(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        this.dispatcher = dispatcher;
        this.name = name;
    }

    protected CommandSourceStack createSource(@Nullable MinecraftServer server, ICommandSender sender) {
        return new CommandSourceStack(sender, server, name);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/" + name;
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        CommandNode<CommandSourceStack> node = dispatcher.getRoot().getChild(name);
        return node != null && node.canUse(createSource(server, sender));
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        String input = join(args);
        try {
            dispatcher.execute(dispatcher.parse(input, createSource(server, sender)));
        } catch (CommandSyntaxException e) {
            throw new SyntaxError(describe(e));
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
                                          @Nullable BlockPos targetPos) {
        String input = join(args);
        CommandSourceStack source = createSource(server, sender);
        Suggestions suggestions = suggest(dispatcher.parse(input, source), source);
        if (suggestions.isEmpty()) {
            return Collections.emptyList();
        }
        // 1.12.2 的聊天框补全只换掉光标前的最后一个词，所以把建议套到整句上再截出最后一个词起的部分
        int wordStart = input.lastIndexOf(' ') + 1;
        String head = input.substring(0, wordStart);
        List<String> out = new ArrayList<>();
        for (Suggestion s : suggestions.getList()) {
            String applied = s.apply(input);
            if (applied.length() > wordStart && applied.startsWith(head)) {
                String word = applied.substring(wordStart);
                if (!out.contains(word)) {
                    out.add(word);
                }
            }
        }
        return out;
    }

    /**
     * 同 CommandDispatcher.getCompletionSuggestions，多跳过没有权限的子节点：1.20.1 发给客户端的指令树里
     * 本来就没有这些节点，这里补全是服务端直接算的，不筛会把管理员子命令列给普通玩家。
     */
    private static Suggestions suggest(ParseResults<CommandSourceStack> parse, CommandSourceStack source) {
        CommandContextBuilder<CommandSourceStack> context = parse.getContext();
        String input = parse.getReader().getString();
        int cursor = input.length();
        SuggestionContext<CommandSourceStack> before = context.findSuggestionContext(cursor);
        int start = Math.min(before.startPos, cursor);
        String lower = input.toLowerCase(Locale.ROOT);
        List<Suggestions> all = new ArrayList<>();
        for (CommandNode<CommandSourceStack> node : before.parent.getChildren()) {
            if (!node.canUse(source)) {
                continue;
            }
            try {
                all.add(node.listSuggestions(context.build(input), new SuggestionsBuilder(input, lower, start)).join());
            } catch (CommandSyntaxException ignored) {
            }
        }
        return Suggestions.merge(input, all);
    }

    @Override
    public boolean isUsernameIndex(String[] args, int index) {
        // 选择器由 EntityArgument 自己解析；返回 true 的话 1.12.2 会按 @a 的人数把整条指令拆开重跑
        return false;
    }

    private String join(String[] args) {
        return args.length == 0 ? name : name + " " + String.join(" ", args);
    }

    /** 照 1.20.1：第一行报错原文，第二行是出错位置前后十个字符，点一下放回输入框。 */
    static ITextComponent describe(CommandSyntaxException e) {
        ITextComponent out = new TextComponentString("").appendSibling(ComponentMessage.toText(e.getRawMessage()));
        String input = e.getInput();
        if (input != null && e.getCursor() >= 0) {
            int cursor = Math.min(input.length(), e.getCursor());
            ITextComponent context = new TextComponentString("");
            context.getStyle().setColor(TextFormatting.GRAY)
                    .setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/" + input));
            if (cursor > CommandSyntaxException.CONTEXT_AMOUNT) {
                context.appendText("...");
            }
            context.appendText(input.substring(Math.max(0, cursor - CommandSyntaxException.CONTEXT_AMOUNT), cursor));
            if (cursor < input.length()) {
                ITextComponent rest = new TextComponentString(input.substring(cursor));
                rest.getStyle().setColor(TextFormatting.RED).setUnderlined(true);
                context.appendSibling(rest);
            }
            ITextComponent here = new TextComponentString("<--[HERE]");
            here.getStyle().setColor(TextFormatting.RED).setItalic(true);
            context.appendSibling(here);
            out.appendText("\n").appendSibling(context);
        }
        return out;
    }

    /** 交给 1.12.2 的指令处理器显示：它会把报错按翻译键排版成红字，这里的键 %s 原样套出组件。 */
    static final class SyntaxError extends CommandException {

        SyntaxError(ITextComponent message) {
            super("%s", message);
        }

        ITextComponent getComponent() {
            return (ITextComponent) getErrorObjects()[0];
        }
    }
}
