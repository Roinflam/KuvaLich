package pers.roinflam.kuvalich.mc112.command;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.EntitySelector;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentTranslation;
import pers.roinflam.kuvalich.mc112.command.brigadier.LiteralMessage;
import pers.roinflam.kuvalich.mc112.command.brigadier.StringReader;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.ArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.context.CommandContext;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.SimpleCommandExceptionType;
import pers.roinflam.kuvalich.mc112.command.brigadier.suggestion.Suggestions;
import pers.roinflam.kuvalich.mc112.command.brigadier.suggestion.SuggestionsBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 1.20.1 实体参数的同名替身。读一个词：玩家名、UUID，或 1.12.2 写法的选择器（{@code @e[type=Zombie,r=5]}），
 * 到取值时才交给 1.12.2 的 {@link EntitySelector} / {@link CommandBase} 去找实体。
 */
public class EntityArgument implements ArgumentType<EntityArgument.Selector> {

    private static final Collection<String> EXAMPLES = Arrays.asList("Player", "0123", "@e", "@e[type=Zombie]",
            "dd12be42-52a9-4a91-a8a1-11c01849e498");
    private static final String[] SELECTORS = {"@p", "@a", "@r", "@s", "@e"};

    // 1.12.2 语言文件里没有这几句，沿用 1.20.1 的英文原文
    public static final SimpleCommandExceptionType ERROR_NOT_SINGLE_ENTITY = new SimpleCommandExceptionType(
            new LiteralMessage("Only one entity is allowed, but the provided selector allows more than one"));
    public static final SimpleCommandExceptionType ERROR_NOT_SINGLE_PLAYER = new SimpleCommandExceptionType(
            new LiteralMessage("Only one player is allowed, but the provided selector allows more than one"));
    private static final SimpleCommandExceptionType ERROR_UNCLOSED = new SimpleCommandExceptionType(
            new LiteralMessage("Expected end of options"));
    private static final SimpleCommandExceptionType ERROR_EXPECTED = new SimpleCommandExceptionType(
            new LiteralMessage("Invalid name or UUID"));

    static Resolver resolver = new VanillaResolver();

    final boolean single;
    final boolean playersOnly;

    protected EntityArgument(boolean single, boolean playersOnly) {
        this.single = single;
        this.playersOnly = playersOnly;
    }

    public static EntityArgument entity() {
        return new EntityArgument(true, false);
    }

    public static EntityArgument entities() {
        return new EntityArgument(false, false);
    }

    public static EntityArgument player() {
        return new EntityArgument(true, true);
    }

    public static EntityArgument players() {
        return new EntityArgument(false, true);
    }

    public static Entity getEntity(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
        return selector(ctx, name).findSingleEntity(ctx.getSource());
    }

    public static Collection<? extends Entity> getEntities(CommandContext<CommandSourceStack> ctx, String name)
            throws CommandSyntaxException {
        Collection<? extends Entity> found = getOptionalEntities(ctx, name);
        if (found.isEmpty()) {
            throw notFound(selector(ctx, name).token);
        }
        return found;
    }

    public static Collection<? extends Entity> getOptionalEntities(CommandContext<CommandSourceStack> ctx, String name)
            throws CommandSyntaxException {
        return selector(ctx, name).findEntities(ctx.getSource());
    }

    public static Collection<EntityPlayerMP> getOptionalPlayers(CommandContext<CommandSourceStack> ctx, String name)
            throws CommandSyntaxException {
        return selector(ctx, name).findPlayers(ctx.getSource());
    }

    public static EntityPlayerMP getPlayer(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
        return selector(ctx, name).findSinglePlayer(ctx.getSource());
    }

    public static Collection<EntityPlayerMP> getPlayers(CommandContext<CommandSourceStack> ctx, String name)
            throws CommandSyntaxException {
        Collection<EntityPlayerMP> found = getOptionalPlayers(ctx, name);
        if (found.isEmpty()) {
            throw notFound(selector(ctx, name).token);
        }
        return found;
    }

    private static Selector selector(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getArgument(name, Selector.class);
    }

    @Override
    public Selector parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        if (reader.canRead() && reader.peek() == '@') {
            reader.skip();
            if (reader.canRead() && reader.peek() != ' ') {
                reader.skip();
            }
            if (reader.canRead() && reader.peek() == '[') {
                // 1.12.2 的选择器参数里没有引号和嵌套，读到第一个 ] 为止
                while (reader.canRead() && reader.peek() != ']') {
                    reader.skip();
                }
                if (!reader.canRead()) {
                    throw ERROR_UNCLOSED.createWithContext(reader);
                }
                reader.skip();
            }
        } else {
            while (reader.canRead() && reader.peek() != ' ') {
                reader.skip();
            }
        }
        String token = reader.getString().substring(start, reader.getCursor());
        if (token.isEmpty()) {
            throw ERROR_EXPECTED.createWithContext(reader);
        }
        if (single && EntitySelector.isSelector(token)) {
            boolean multiple;
            try {
                multiple = EntitySelector.matchesMultiplePlayers(token);
            } catch (CommandException e) {
                reader.setCursor(start);
                throw wrap(e, reader);
            }
            if (multiple) {
                reader.setCursor(start);
                throw (playersOnly ? ERROR_NOT_SINGLE_PLAYER : ERROR_NOT_SINGLE_ENTITY).createWithContext(reader);
            }
        }
        return new Selector(token, single, playersOnly);
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining();
        if (remaining.indexOf('[') >= 0) {
            return builder.buildFuture();
        }
        List<String> candidates = new ArrayList<>(Arrays.asList(SELECTORS));
        if (context.getSource() instanceof SharedSuggestionProvider provider) {
            candidates.addAll(provider.getOnlinePlayerNames());
        }
        return SharedSuggestionProvider.suggest(candidates, builder);
    }

    @Override
    public Collection<String> getExamples() {
        return EXAMPLES;
    }

    static CommandSyntaxException wrap(CommandException e, StringReader reader) {
        ComponentMessage message = new ComponentMessage(new TextComponentTranslation(e.getMessage(), e.getErrorObjects()));
        SimpleCommandExceptionType type = new SimpleCommandExceptionType(message);
        return reader == null ? type.create() : type.createWithContext(reader);
    }

    private static CommandSyntaxException notFound(String token) {
        return wrap(new CommandException("commands.generic.selector.notFound", token), null);
    }

    /** 解析出来的参数：留着原文，取值时按当时的指令源去找，和 1.20.1 的选择器一样每次执行都重新找。 */
    public static final class Selector {

        public final String token;
        public final boolean single;
        public final boolean playersOnly;

        Selector(String token, boolean single, boolean playersOnly) {
            this.token = token;
            this.single = single;
            this.playersOnly = playersOnly;
        }

        public Entity findSingleEntity(CommandSourceStack source) throws CommandSyntaxException {
            try {
                return playersOnly ? resolver.player(source, token) : resolver.entity(source, token);
            } catch (CommandException e) {
                throw wrap(e, null);
            }
        }

        public EntityPlayerMP findSinglePlayer(CommandSourceStack source) throws CommandSyntaxException {
            try {
                return resolver.player(source, token);
            } catch (CommandException e) {
                throw wrap(e, null);
            }
        }

        public List<? extends Entity> findEntities(CommandSourceStack source) throws CommandSyntaxException {
            if (single) {
                List<Entity> one = new ArrayList<>(1);
                one.add(findSingleEntity(source));
                return one;
            }
            if (playersOnly) {
                return findPlayers(source);
            }
            try {
                return resolver.entities(source, token);
            } catch (CommandException e) {
                throw wrap(e, null);
            }
        }

        public List<EntityPlayerMP> findPlayers(CommandSourceStack source) throws CommandSyntaxException {
            if (single) {
                List<EntityPlayerMP> one = new ArrayList<>(1);
                one.add(findSinglePlayer(source));
                return one;
            }
            try {
                return resolver.players(source, token);
            } catch (CommandException e) {
                throw wrap(e, null);
            }
        }

        @Override
        public String toString() {
            return token;
        }
    }

    interface Resolver {

        EntityPlayerMP player(CommandSourceStack source, String token) throws CommandException;

        List<EntityPlayerMP> players(CommandSourceStack source, String token) throws CommandException;

        Entity entity(CommandSourceStack source, String token) throws CommandException;

        List<Entity> entities(CommandSourceStack source, String token) throws CommandException;
    }

    private static final class VanillaResolver implements Resolver {

        @Override
        public EntityPlayerMP player(CommandSourceStack source, String token) throws CommandException {
            return CommandBase.getPlayer(server(source), source.getSender(), token);
        }

        @Override
        public List<EntityPlayerMP> players(CommandSourceStack source, String token) throws CommandException {
            return CommandBase.getPlayers(server(source), source.getSender(), token);
        }

        @Override
        public Entity entity(CommandSourceStack source, String token) throws CommandException {
            return CommandBase.getEntity(server(source), source.getSender(), token);
        }

        @Override
        public List<Entity> entities(CommandSourceStack source, String token) throws CommandException {
            return CommandBase.getEntityList(server(source), source.getSender(), token);
        }

        private static MinecraftServer server(CommandSourceStack source) throws CommandException {
            MinecraftServer server = source.getServer();
            if (server == null) {
                ICommandSender sender = source.getSender();
                server = sender.getServer();
            }
            if (server == null) {
                throw new CommandException("commands.generic.exception");
            }
            return server;
        }
    }
}
