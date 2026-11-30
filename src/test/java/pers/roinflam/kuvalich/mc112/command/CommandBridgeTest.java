package pers.roinflam.kuvalich.mc112.command;

import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.IntegerArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.StringArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.suggestion.SuggestionsBuilder;
import pers.roinflam.kuvalich.mc112.text.Component;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class CommandBridgeTest {

    private final List<String> resolved = new ArrayList<>();
    private List<Entity> entities = Arrays.asList(null, null);
    private EntityArgument.Resolver saved;
    private BrigadierCommand command;

    @Before
    public void setUp() {
        saved = EntityArgument.resolver;
        EntityArgument.resolver = new EntityArgument.Resolver() {
            @Override
            public EntityPlayerMP player(CommandSourceStack source, String token) {
                resolved.add("player " + token);
                return null;
            }

            @Override
            public List<EntityPlayerMP> players(CommandSourceStack source, String token) {
                resolved.add("players " + token);
                return Collections.emptyList();
            }

            @Override
            public Entity entity(CommandSourceStack source, String token) {
                resolved.add("entity " + token);
                return null;
            }

            @Override
            public List<Entity> entities(CommandSourceStack source, String token) {
                resolved.add("entities " + token);
                return entities;
            }
        };

        CommandDispatcher<CommandSourceStack> d = new CommandDispatcher<>();
        d.register(Commands.literal("kv").requires(s -> s.hasPermission(2))
                .then(Commands.literal("give")
                        .then(Commands.argument("n", IntegerArgumentType.integer(1, 64))
                                .executes(ctx -> {
                                    int n = IntegerArgumentType.getInteger(ctx, "n");
                                    ctx.getSource().sendSuccess(() -> Component.literal("n=" + n), false);
                                    return n;
                                })))
                .then(Commands.literal("mode")
                        .then(Commands.argument("m", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        new String[]{"fast_mode", "slow_mode"}, b))
                                .executes(ctx -> 1)))
                .then(Commands.literal("cards")
                        .then(Commands.argument("spec", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    int cut = b.getRemaining().lastIndexOf(',') + 1;
                                    SuggestionsBuilder sub = b.createOffset(b.getStart() + cut);
                                    return SharedSuggestionProvider.suggest(Arrays.asList("red", "blue"), sub);
                                })
                                .executes(ctx -> 1)))
                .then(Commands.literal("hit")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> {
                                    Collection<? extends Entity> found = EntityArgument.getEntities(ctx, "targets");
                                    ctx.getSource().sendSuccess(() -> Component.literal("hit " + found.size()), false);
                                    return found.size();
                                })))
                .then(Commands.literal("one")
                        .then(Commands.argument("p", EntityArgument.player())
                                .executes(ctx -> {
                                    EntityArgument.getPlayer(ctx, "p");
                                    return 1;
                                })))
                .then(Commands.literal("self").executes(ctx -> {
                    ctx.getSource().getPlayerOrException();
                    return 1;
                }))
                .then(Commands.literal("fail").executes(ctx -> {
                    ctx.getSource().sendFailure(Component.literal("bad"));
                    return 0;
                }))
                .then(Commands.literal("admin").requires(s -> s.hasPermission(3)).executes(ctx -> 1)));
        List<BrigadierCommand> bridges = Commands.bridges(d);
        assertEquals(1, bridges.size());
        CommandDispatcher<CommandSourceStack> dispatcher = d;
        command = new BrigadierCommand(dispatcher, "kv") {
            @Override
            protected CommandSourceStack createSource(@Nullable MinecraftServer server, ICommandSender sender) {
                return new CommandSourceStack(sender, server, "kv") {
                    @Override
                    public Collection<String> getOnlinePlayerNames() {
                        return Arrays.asList("Steve", "Alex");
                    }
                };
            }
        };
    }

    @After
    public void tearDown() {
        EntityArgument.resolver = saved;
    }

    @Test
    public void executesAndReplies() throws CommandException {
        FakeSender s = new FakeSender(2);
        assertEquals("kv", command.getName());
        command.execute(null, s, new String[]{"give", "5"});
        assertEquals(Collections.singletonList("n=5"), s.texts());
    }

    @Test
    public void failureIsRed() throws CommandException {
        FakeSender s = new FakeSender(2);
        command.execute(null, s, new String[]{"fail"});
        assertEquals("bad", s.messages.get(0).getUnformattedText());
        assertEquals(TextFormatting.RED, s.messages.get(0).getStyle().getColor());
    }

    @Test
    public void permissionLevels() {
        assertFalse(command.checkPermission(null, new FakeSender(0)));
        assertFalse(command.checkPermission(null, new FakeSender(1)));
        assertTrue(command.checkPermission(null, new FakeSender(2)));
        // 0 级不问 canUseCommand，1.12.2 对普通玩家连 0 级都返回 false
        assertTrue(new CommandSourceStack(new FakeSender(-1), null, "kv").hasPermission(0));
        assertFalse(new CommandSourceStack(new FakeSender(-1), null, "kv").hasPermission(1));
        // 没权限的子节点不进补全
        assertFalse(complete(2, "").contains("admin"));
        assertTrue(complete(3, "").contains("admin"));
        assertEquals(Collections.emptyList(), complete(0, ""));
    }

    @Test
    public void numberOutOfRange() {
        String text = error("give", "0");
        assertTrue(text, text.startsWith("The number you have entered (0) is too small, it must be at least 1"));
        assertTrue(text, text.contains("\n"));
        assertTrue(text, text.endsWith("kv give 0<--[HERE]"));
        text = error("give", "abc");
        assertTrue(text, text.startsWith("Expected integer"));
    }

    @Test
    public void unknownSubcommand() {
        String text = error("nope");
        assertTrue(text, text.startsWith("Invalid command syntax"));
        assertTrue(text, text.endsWith("kv nope<--[HERE]"));
        text = error("give");
        assertTrue(text, text.startsWith("Invalid command syntax"));
    }

    @Test
    public void notAPlayer() {
        String text = error("self");
        assertTrue(text, text.startsWith("You must specify which player you wish to perform this action on."));
    }

    @Test
    public void tabCompletion() {
        assertEquals(Collections.singletonList("give"), complete(2, "gi"));
        assertEquals(Arrays.asList("cards", "fail", "give", "hit", "mode", "one", "self"), complete(2, ""));
        assertEquals(Collections.singletonList("slow_mode"), complete(2, "mode", "s"));
        assertEquals(Arrays.asList("fast_mode", "slow_mode"), complete(2, "mode", "mo"));
        // 建议从词中间开始时，补全要带上前半截，1.12.2 换掉的是整个词
        assertEquals(Collections.singletonList("x,blue"), complete(2, "cards", "x,b"));
        assertEquals(Collections.emptyList(), complete(2, "give", ""));
    }

    @Test
    public void entitySelector() throws CommandException {
        FakeSender s = new FakeSender(2);
        command.execute(null, s, new String[]{"hit", "@e[type=Zombie,r=5]"});
        assertEquals(Collections.singletonList("entities @e[type=Zombie,r=5]"), resolved);
        assertEquals(Collections.singletonList("hit 2"), s.texts());

        resolved.clear();
        command.execute(null, s, new String[]{"one", "@p"});
        command.execute(null, s, new String[]{"one", "Steve"});
        command.execute(null, s, new String[]{"one", "@a[c=1]"});
        assertEquals(Arrays.asList("player @p", "player Steve", "player @a[c=1]"), resolved);

        resolved.clear();
        String text = error("one", "@a");
        assertTrue(text, text.startsWith("Only one player is allowed"));
        text = error("hit", "@e[type=Zombie");
        assertTrue(text, text.startsWith("Expected end of options"));
        assertEquals(Collections.emptyList(), resolved);

        entities = Collections.emptyList();
        text = error("hit", "@e");
        assertTrue(text, text.startsWith("Selector '@e' found nothing"));

        assertEquals(Arrays.asList("@a", "@e", "@p", "@r", "@s"), complete(2, "one", "@"));
        assertEquals(Collections.singletonList("Steve"), complete(2, "one", "St"));
        assertEquals(Collections.emptyList(), complete(2, "hit", "@e[t"));
    }

    private List<String> complete(int level, String... args) {
        return command.getTabCompletions(null, new FakeSender(level), args, null);
    }

    private String error(String... args) {
        try {
            command.execute(null, new FakeSender(2), args);
        } catch (BrigadierCommand.SyntaxError e) {
            assertEquals("%s", e.getMessage());
            return e.getComponent().getUnformattedText();
        } catch (CommandException e) {
            fail("unexpected " + e);
        }
        fail("no error for " + String.join(" ", args));
        return null;
    }

    private static final class FakeSender implements ICommandSender {

        private final int level;
        final List<ITextComponent> messages = new ArrayList<>();

        FakeSender(int level) {
            this.level = level;
        }

        List<String> texts() {
            List<String> out = new ArrayList<>();
            for (ITextComponent m : messages) {
                out.add(m.getUnformattedText());
            }
            return out;
        }

        @Override
        public String getName() {
            return "Tester";
        }

        @Override
        public void sendMessage(ITextComponent component) {
            messages.add(component);
        }

        @Override
        public boolean canUseCommand(int permLevel, String commandName) {
            assertEquals("kv", commandName);
            return level >= 0 && permLevel <= level;
        }

        @Override
        public World getEntityWorld() {
            return null;
        }

        @Override
        public MinecraftServer getServer() {
            return null;
        }
    }
}
