package pers.roinflam.kuvalich.mc112.command;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.rcon.RConConsoleSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.CommandBlockBaseLogic;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.SimpleCommandExceptionType;
import pers.roinflam.kuvalich.mc112.text.Component;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Supplier;

/**
 * 1.20.1 指令源的同名替身，包着 1.12.2 的 {@link ICommandSender}。
 * 回复、通知管理员的规则照 1.20.1：反馈受 sendCommandFeedback 管，通知管理员发给除自己以外的管理员、
 * 再按 logAdminCommands 记进服务端日志。
 */
public class CommandSourceStack implements SharedSuggestionProvider {

    // 1.12.2 没有「这里需要玩家」那句，用原版缺玩家时的那句
    private static final SimpleCommandExceptionType ERROR_NOT_PLAYER = new SimpleCommandExceptionType(
            new ComponentMessage(new TextComponentTranslation("commands.generic.player.unspecified")));
    private static final SimpleCommandExceptionType ERROR_NOT_ENTITY = ERROR_NOT_PLAYER;

    private final ICommandSender sender;
    @Nullable
    private final MinecraftServer server;
    private final String commandName;

    public CommandSourceStack(ICommandSender sender, @Nullable MinecraftServer server, String commandName) {
        this.sender = sender;
        this.server = server;
        this.commandName = commandName;
    }

    public ICommandSender getSender() {
        return sender;
    }

    @Nullable
    public MinecraftServer getServer() {
        return server;
    }

    public String getTextName() {
        return sender.getName();
    }

    public ITextComponent getDisplayName() {
        return sender.getDisplayName();
    }

    @Nullable
    public Entity getEntity() {
        return sender.getCommandSenderEntity();
    }

    public Entity getEntityOrException() throws CommandSyntaxException {
        Entity entity = getEntity();
        if (entity == null) {
            throw ERROR_NOT_ENTITY.create();
        }
        return entity;
    }

    @Nullable
    public EntityPlayerMP getPlayer() {
        return getEntity() instanceof EntityPlayerMP player ? player : null;
    }

    public boolean isPlayer() {
        return getPlayer() != null;
    }

    public EntityPlayerMP getPlayerOrException() throws CommandSyntaxException {
        EntityPlayerMP player = getPlayer();
        if (player == null) {
            throw ERROR_NOT_PLAYER.create();
        }
        return player;
    }

    @Nullable
    public WorldServer getLevel() {
        World world = sender.getEntityWorld();
        if (world instanceof WorldServer ws) {
            return ws;
        }
        if (server == null) {
            return null;
        }
        return server.getWorld(world == null ? 0 : world.provider.getDimension());
    }

    public Vec3d getPosition() {
        return sender.getPositionVector();
    }

    /** 0 级谁都能用；1.12.2 的 canUseCommand 对没有管理员身份的玩家连 0 级也返回 false。 */
    public boolean hasPermission(int level) {
        return level <= 0 || sender.canUseCommand(level, commandName);
    }

    @Override
    public Collection<String> getOnlinePlayerNames() {
        return server == null ? Collections.emptyList() : Arrays.asList(server.getOnlinePlayerNames());
    }

    public void sendSuccess(Supplier<Component> message, boolean broadcastToOps) {
        boolean toSelf = acceptsSuccess();
        boolean toAdmins = broadcastToOps && shouldInformAdmins();
        if (toSelf || toAdmins) {
            ITextComponent text = toChat(message.get());
            if (toSelf) {
                sender.sendMessage(text);
            }
            if (toAdmins) {
                broadcastToAdmins(text);
            }
        }
    }

    public void sendFailure(Component message) {
        if (acceptsFailure()) {
            ITextComponent text = new TextComponentString("").appendSibling(toChat(message));
            text.getStyle().setColor(TextFormatting.RED);
            sender.sendMessage(text);
        }
    }

    public void sendSystemMessage(Component message) {
        sender.sendMessage(toChat(message));
    }

    protected boolean acceptsSuccess() {
        if (sender instanceof MinecraftServer || sender instanceof RConConsoleSource) {
            return true;
        }
        if (sender instanceof CommandBlockBaseLogic logic) {
            return gameRule("sendCommandFeedback") && logic.shouldTrackOutput();
        }
        return gameRule("sendCommandFeedback");
    }

    protected boolean acceptsFailure() {
        if (sender instanceof CommandBlockBaseLogic logic) {
            return logic.shouldTrackOutput();
        }
        return true;
    }

    protected boolean shouldInformAdmins() {
        if (sender instanceof MinecraftServer s) {
            return s.shouldBroadcastConsoleToOps();
        }
        if (sender instanceof RConConsoleSource) {
            return server != null && server.shouldBroadcastRconToOps();
        }
        if (sender instanceof CommandBlockBaseLogic) {
            return gameRule("commandBlockOutput");
        }
        return true;
    }

    private void broadcastToAdmins(ITextComponent message) {
        if (server == null) {
            return;
        }
        ITextComponent text = new TextComponentTranslation("chat.type.admin", sender.getDisplayName(), message);
        text.getStyle().setColor(TextFormatting.GRAY).setItalic(true);
        WorldServer overworld = server.getWorld(0);
        if (overworld.getGameRules().getBoolean("sendCommandFeedback")) {
            for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
                if (player != sender && server.getPlayerList().canSendCommands(player.getGameProfile())) {
                    player.sendMessage(text);
                }
            }
        }
        if (sender != server && overworld.getGameRules().getBoolean("logAdminCommands")) {
            server.sendMessage(text);
        }
    }

    private boolean gameRule(String name) {
        World world = sender.getEntityWorld();
        return world == null || world.getGameRules().getBoolean(name);
    }

    static ITextComponent toChat(Component message) {
        return message.toVanilla();
    }
}
