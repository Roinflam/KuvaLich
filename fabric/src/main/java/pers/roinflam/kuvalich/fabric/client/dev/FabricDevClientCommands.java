package pers.roinflam.kuvalich.fabric.client.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import pers.roinflam.kuvalich.client.comm.CommDevClientTools;
import pers.roinflam.kuvalich.client.ephemera.EphemeraDevCommands;
import pers.roinflam.kuvalich.client.fx.GlowDevCommands;
import pers.roinflam.kuvalich.client.fx.LichFxDevCommands;
import pers.roinflam.kuvalich.client.gui.hud.DecryptionDevCommands;
import pers.roinflam.kuvalich.client.gui.hud.NoticeDevCommands;
import pers.roinflam.kuvalich.client.lich.TalkDevCommand;
import pers.roinflam.kuvalich.client.mercy.MercyDevClientCommands;
import pers.roinflam.kuvalich.client.mercy.StateDevCommands;
import pers.roinflam.kuvalich.client.fx.CombatDevTools;
import pers.roinflam.kuvalich.client.fx.SigilDevTools;
import pers.roinflam.kuvalich.client.lich.ArchiveDevTools;
import pers.roinflam.kuvalich.client.mercy.MercyAnimDevTools;
import pers.roinflam.kuvalich.client.mercy.MercyHudDevTools;

/**
 * 开发环境的 /kuvafxc。命令树全是按原版 CommandSourceStack 写的（只在 forge 壳里的那几个照原样搬到 fabric 下同名包里，要用包内可见的方法），
 * Fabric 的客户端命令源是另一个类型，所以树挂在自己的分发器上，Fabric 这边只登记一个吃整行参数的入口转进去。
 */
public final class FabricDevClientCommands {

    private static final CommandDispatcher<CommandSourceStack> TREE = new CommandDispatcher<>();

    private FabricDevClientCommands() {
    }

    public static void register() {
        if (!FabricLoader.getInstance().isDevelopmentEnvironment()) {
            return;
        }
        CommDevClientTools.register(TREE);
        CombatDevTools.register(TREE);
        SigilDevTools.register(TREE);
        ArchiveDevTools.register(TREE);
        MercyAnimDevTools.register(TREE);
        MercyHudDevTools.register(TREE);
        EphemeraDevCommands.register(TREE);
        GlowDevCommands.register(TREE);
        LichFxDevCommands.register(TREE);
        DecryptionDevCommands.register(TREE);
        NoticeDevCommands.register(TREE);
        TalkDevCommand.register(TREE);
        MercyDevClientCommands.register(TREE);
        StateDevCommands.register(TREE);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
                dispatcher.register(ClientCommandManager.literal("kuvafxc")
                        .executes(ctx -> run(""))
                        .then(ClientCommandManager.argument("args", StringArgumentType.greedyString())
                                .executes(ctx -> run(StringArgumentType.getString(ctx, "args"))))));
    }

    private static int run(String args) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return 0;
        }
        CommandSourceStack source = new CommandSourceStack(new ChatSink(mc), mc.player.position(),
                new Vec2(mc.player.getXRot(), mc.player.getYRot()), null, 4,
                mc.player.getName().getString(), mc.player.getDisplayName(), null, mc.player);
        try {
            return TREE.execute(args.isEmpty() ? "kuvafxc" : "kuvafxc " + args, source);
        } catch (CommandSyntaxException e) {
            mc.player.displayClientMessage(Component.literal(e.getMessage()), false);
            return 0;
        }
    }

    private record ChatSink(Minecraft mc) implements CommandSource {
        @Override
        public void sendSystemMessage(Component component) {
            if (mc.player != null) {
                mc.player.displayClientMessage(component, false);
            }
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }
}
