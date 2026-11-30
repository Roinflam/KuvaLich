package pers.roinflam.kuvalich.client.ephemera;

import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.IntegerArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.StringArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.context.CommandContext;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.Display;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.ephemera.EphemeraLook;
import pers.roinflam.kuvalich.ephemera.EphemeraStateTable;
import pers.roinflam.kuvalich.ephemera.EphemeraType;

import java.util.Comparator;
import java.util.List;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientPlayerNetworkEvent;
import pers.roinflam.kuvalich.mc112.command.client.ClientCommands;
import pers.roinflam.kuvalich.platform.Services;

/**
 * 开发环境里的客户端调试命令（正式版不注册），只改本地的状态表，不经服务端：
 *
 * <ul>
 *   <li>{@code /kuvafxc ephemera demo <个数> [款式] [元素]}：离自己最近的这么多只活物（不含自己）都挂上幻纹，量同屏耗时用；</li>
 *   <li>{@code /kuvafxc ephemera self [款式] [元素]}：自己挂上（服务端下一次同步会盖掉）；</li>
 *   <li>{@code /kuvafxc ephemera clear}：清空整张表；</li>
 *   <li>{@code /kuvafxc ephemera stats [reset]}：最近 120 帧的渲染耗时、画了几个、几个四边形；</li>
 *   <li>{@code /kuvafxc ephemera view first|back|front}：切视角（截图用）；</li>
 *   <li>{@code /kuvafxc ephemera tier calm|full}：临时切到全开档对比，calm 回默认。</li>
 * </ul>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class EphemeraDevCommands {

    private EphemeraDevCommands() {
    }

    private static boolean registered;

    // 1.12.2：客户端指令树全局只有一棵、不随进世界重建，第一次进世界时挂一次。
    @SubscribeEvent
    public static void onRegisterClientCommands(ClientPlayerNetworkEvent.LoggingIn event) {
        if (registered || !Services.platform().isDevEnv()) {
            return;
        }
        registered = true;
        ClientCommands.register(EphemeraDevCommands::register);
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("kuvafxc").then(Commands.literal("ephemera")
                .then(Commands.literal("demo")
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                .executes(ctx -> demo(ctx, null, null))
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .executes(ctx -> demo(ctx, StringArgumentType.getString(ctx, "type"), null))
                                        .then(Commands.argument("element", StringArgumentType.word())
                                                .executes(ctx -> demo(ctx, StringArgumentType.getString(ctx, "type"),
                                                        StringArgumentType.getString(ctx, "element")))))))
                .then(Commands.literal("self")
                        .executes(ctx -> self(ctx, null, null))
                        .then(Commands.argument("type", StringArgumentType.word())
                                .executes(ctx -> self(ctx, StringArgumentType.getString(ctx, "type"), null))
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .executes(ctx -> self(ctx, StringArgumentType.getString(ctx, "type"),
                                                StringArgumentType.getString(ctx, "element"))))))
                .then(Commands.literal("clear").executes(ctx -> {
                    EphemeraRenderer.clearAll();
                    ctx.getSource().sendSuccess(() -> Component.literal("ephemera table cleared"), false);
                    return 1;
                }))
                .then(Commands.literal("tier")
                        .then(Commands.literal("calm").executes(ctx -> tier(ctx, null)))
                        .then(Commands.literal("full").executes(ctx -> tier(ctx, EphemeraTier.FULL_OPEN))))
                .then(Commands.literal("view")
                        .then(Commands.literal("first").executes(ctx -> view(ctx, 0, "FIRST_PERSON")))
                        .then(Commands.literal("back").executes(ctx -> view(ctx, 1, "THIRD_PERSON_BACK")))
                        .then(Commands.literal("front").executes(ctx -> view(ctx, 2, "THIRD_PERSON_FRONT"))))
                .then(Commands.literal("trace")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("frames", IntegerArgumentType.integer(1, 100000))
                                        .executes(ctx -> {
                                            String p = EphemeraTrace.start(StringArgumentType.getString(ctx, "name"),
                                                    IntegerArgumentType.getInteger(ctx, "frames"));
                                            ctx.getSource().sendSuccess(() -> Component.literal("trace " + p), false);
                                            return 1;
                                        }))))
                .then(Commands.literal("fps")
                        .then(Commands.argument("limit", IntegerArgumentType.integer(10, 260))
                                .executes(ctx -> {
                                    int lim = IntegerArgumentType.getInteger(ctx, "limit");
                                    Minecraft mc = Minecraft.getMinecraft();
                                    mc.gameSettings.enableVsync = false;
                                    Display.setVSyncEnabled(false);
                                    mc.gameSettings.limitFramerate = lim;
                                    ctx.getSource().sendSuccess(() -> Component.literal("fps limit " + lim), false);
                                    return 1;
                                })))
                .then(Commands.literal("stats")
                        .executes(ctx -> {
                            String s = EphemeraRenderer.stats();
                            ctx.getSource().sendSuccess(() -> Component.literal(s), false);
                            return 1;
                        })
                        .then(Commands.literal("reset").executes(ctx -> {
                            EphemeraRenderer.resetStats();
                            ctx.getSource().sendSuccess(() -> Component.literal("ephemera stats reset"), false);
                            return 1;
                        })))));
    }

    private static int tier(CommandContext<CommandSourceStack> ctx, EphemeraTier tier) {
        EphemeraRenderer.tierOverride = tier;
        ctx.getSource().sendSuccess(() -> Component.literal("ephemera tier " + (tier == null ? "calm" : "full")), false);
        return 1;
    }

    // 1.12.2 没有 CameraType，thirdPersonView 0 / 1 / 2 对应第一人称、背后、正面；回复照旧写枚举名
    private static int view(CommandContext<CommandSourceStack> ctx, int thirdPersonView, String type) {
        Minecraft.getMinecraft().gameSettings.thirdPersonView = thirdPersonView;
        ctx.getSource().sendSuccess(() -> Component.literal("view " + type), false);
        return 1;
    }

    private static EphemeraLook look(int i, String type, String element) {
        List<EphemeraType> all = EphemeraType.all();
        String t = type != null ? type : all.get(i % all.size()).id();
        String el = element != null ? element : EphemeraType.DEFAULT_ELEMENT;
        return EphemeraLook.ofDefault(t, el);
    }

    private static int demo(CommandContext<CommandSourceStack> ctx, String type, String element) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null) {
            return 0;
        }
        if (type != null && EphemeraType.byId(type) == null) {
            ctx.getSource().sendFailure(Component.literal("unknown ephemera " + type));
            return 0;
        }
        int count = IntegerArgumentType.getInteger(ctx, "count");
        List<EntityLivingBase> near = mc.world.getEntitiesWithinAABB(EntityLivingBase.class, mc.player.getEntityBoundingBox().grow(48.0D),
                e -> e != mc.player);
        near.sort(Comparator.comparingDouble(e -> e.getDistanceSq(mc.player)));
        int n = Math.min(count, near.size());
        for (int i = 0; i < n; i++) {
            EphemeraStateTable.CLIENT.put(near.get(i).getEntityId(), look(i, type, element));
        }
        ctx.getSource().sendSuccess(() -> Component.literal("ephemera on " + n + " entities"), false);
        return n;
    }

    private static int self(CommandContext<CommandSourceStack> ctx, String type, String element) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) {
            return 0;
        }
        if (type != null && EphemeraType.byId(type) == null) {
            ctx.getSource().sendFailure(Component.literal("unknown ephemera " + type));
            return 0;
        }
        EphemeraStateTable.CLIENT.put(mc.player.getEntityId(), look(0, type, element));
        ctx.getSource().sendSuccess(() -> Component.literal("ephemera on self"), false);
        return 1;
    }
}
