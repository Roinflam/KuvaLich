package pers.roinflam.kuvalich.client.lich;

import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.FloatArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.IntegerArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.StringArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.builder.ArgumentBuilder;
import pers.roinflam.kuvalich.mc112.command.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.Minecraft;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.client.gui.ScaledResolution;
import pers.roinflam.kuvalich.mc112.gui.Window;
import pers.roinflam.kuvalich.utils.InventoryUtil;
import net.minecraft.init.Enchantments;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.WaitReason;
import pers.roinflam.kuvalich.network.packet.CodexGiveItemPacket;
import pers.roinflam.kuvalich.network.packet.LichArchivePacket;
import pers.roinflam.kuvalich.network.packet.LichStatePacket;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.platform.Services;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 档案的客户端调试命令，只在开发环境注册（不是开发环境时不注册）
 *
 * <ul>
 *   <li>{@code /kuvafxc archive demo [full|empty|满|空] [状态]}：本地塞一份假档案打开界面（截图用，不碰服务端）。
 *       满的那份什么都有（两条已揭示的密语、三张卡、五条处决记录、二十多件被拿走的东西）；
 *       空的那份是还没有玄骸、上一只已被终结。状态写 {@code LichState} 的名字（如 {@code incoming}），只对满的那份有用。</li>
 *   <li>{@code /kuvafxc archive open}：照常打开（和从灭骸之扉进去一样，只是不用先开扉）。</li>
 *   <li>{@code /kuvafxc archive demoweapon <下标>}：满的那份假档案换成第几把赤毒武器（看不同武器拿在手里的样子）。</li>
 *   <li>{@code /kuvafxc archive demotaken <件数> [总数]}：满的那份假档案里被拿走的东西换成这么多件（轮流取一组常见物品，
 *       每隔几件带附魔），总数不写就和件数相同，写得比件数大就是「包里没写全」的样子；件数写 -1 还原默认的那份。</li>
 *   <li>{@code /kuvafxc archive weapon|weaponportrait|weaponbust [ox oy oz 手腕 前臂拧 绕刀柄 scale]}：现场改玄骸手里武器的
 *       拳心位置（三种摆法共用）和这一种摆法的握法（世界里、全身像、半身像），不带参数时打印当前值。</li>
 *   <li>{@code /kuvafxc archive weaponarm <上臂 x y z> <前臂 x y z>}：现场改立绘里拿武器那只胳膊叠的转角（动画文件的写法）。</li>
 *   <li>{@code /kuvafxc archive heldweapon <下标>}：世界里的玄骸、手里有武器的立绘（档案、通讯窗）一律画成第几把武器
 *       （-1 还原；挨把看握没握住刀柄）。</li>
 *   <li>{@code /kuvafxc archive other on|off}：名牌和 Boss 条一律按「别人的玄骸」画（只有一个客户端时看第二行用）。</li>
 *   <li>{@code /kuvafxc archive guiscale <0~8>}：现场改界面缩放（0 = 自动），截不同缩放下的档案不用重开客户端。</li>
 *   <li>{@code /kuvafxc archive bardemo on|off}：Boss 条的增幅、适应层数换成演示值；off 连下面几项一起清掉。
 *       {@code bardemo health|shield <0~100>}：生命、护盾按这个百分比画；
 *       {@code bardemo down <打空几段 0~2> <秒> [起点%]}：按倒地画，正在回满的那段从起点按「这么多秒回满一整段」涨，
 *       满了站起来，秒数写 0 就停在起点。都只换 Boss 条的画法，要场上有自己的玄骸（有 Boss 条）。</li>
 * </ul>
 *
 * <p>命令在聊天框里执行，执行完聊天框会关掉、顺手把刚开的界面也关了，所以界面挪到下一个客户端 tick 再开。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class ArchiveDevTools {

    /** 名牌、Boss 条按「别人在看」画 */
    static boolean forceOtherView;

    /** 满的那份假档案用第几把赤毒武器 */
    private static int demoWeapon;
    /** 满的那份假档案里被拿走的东西有几件、总数写几（件数 -1 = 默认那份） */
    private static int demoTaken = -1;
    private static int demoTakenTotal;
    /** 假档案的名册几只、上限、待领取件数、上一只的结局、当前玄骸的幻纹、名字用不用长的 */
    private static int demoAllies = 2;
    private static int demoRosterCap = 3;
    private static int demoInbox = 0;
    private static int demoFate = 1;
    private static String demoEphemera = "";
    private static boolean demoLong;

    private static LichArchivePacket.Data pending;
    private static boolean pendingOpen;

    private ArchiveDevTools() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        if (!Services.platform().isDevEnv()) {
            return;
        }
        LiteralArgumentBuilder<CommandSourceStack> demo = Commands.literal("demo")
                .executes(ctx -> demo(ctx.getSource(), true, null));
        for (String full : new String[]{"full", "满"}) {
            demo.then(Commands.literal(full)
                    .executes(ctx -> demo(ctx.getSource(), true, null))
                    .then(Commands.argument("state", StringArgumentType.word())
                            .executes(ctx -> demo(ctx.getSource(), true, StringArgumentType.getString(ctx, "state")))));
        }
        for (String empty : new String[]{"empty", "空"}) {
            demo.then(Commands.literal(empty).executes(ctx -> demo(ctx.getSource(), false, null)));
        }
        d.register(Commands.literal("kuvafxc")
                .then(Commands.literal("archive")
                        .then(demo)
                        .then(Commands.literal("open").executes(ctx -> {
                            pending = null;
                            pendingOpen = true;
                            return 1;
                        }))
                        .then(Commands.literal("demoweapon")
                                .then(Commands.argument("index", IntegerArgumentType.integer(0)).executes(ctx -> {
                                    demoWeapon = IntegerArgumentType.getInteger(ctx, "index");
                                    int n = KuvaLichItems.KUVA_WEAPONS.size();
                                    ctx.getSource().sendSuccess(() -> Component.literal("demo weapon "
                                            + (n == 0 ? "-" : Integer.toString(demoWeapon % n)) + " / " + n), false);
                                    return 1;
                                })))
                        .then(Commands.literal("demotaken")
                                .then(Commands.argument("count", IntegerArgumentType.integer(-1, LichArchivePacket.MAX_CONFISCATED))
                                        .executes(ctx -> demoTaken(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "count"), -1))
                                        .then(Commands.argument("total", IntegerArgumentType.integer(0))
                                                .executes(ctx -> demoTaken(ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "count"),
                                                        IntegerArgumentType.getInteger(ctx, "total"))))))
                        .then(Commands.literal("demoroster")
                                .then(Commands.argument("count", IntegerArgumentType.integer(0, LichArchivePacket.MAX_ALLIES))
                                        .executes(ctx -> demoRoster(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "count"), -1))
                                        .then(Commands.argument("cap", IntegerArgumentType.integer(1, LichArchivePacket.MAX_ALLIES))
                                                .executes(ctx -> demoRoster(ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "count"),
                                                        IntegerArgumentType.getInteger(ctx, "cap"))))))
                        .then(Commands.literal("demoinbox")
                                .then(Commands.argument("count", IntegerArgumentType.integer(0)).executes(ctx -> {
                                    demoInbox = IntegerArgumentType.getInteger(ctx, "count");
                                    ctx.getSource().sendSuccess(() -> Component.literal("demo inbox " + demoInbox), false);
                                    return 1;
                                })))
                        .then(Commands.literal("demofate")
                                .then(Commands.argument("fate", IntegerArgumentType.integer(0, 3)).executes(ctx -> {
                                    demoFate = IntegerArgumentType.getInteger(ctx, "fate");
                                    ctx.getSource().sendSuccess(() -> Component.literal("demo fate " + demoFate), false);
                                    return 1;
                                })))
                        .then(Commands.literal("demoephemera")
                                .then(Commands.argument("id", StringArgumentType.word()).executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    demoEphemera = "none".equals(id) ? "" : id;
                                    ctx.getSource().sendSuccess(() -> Component.literal("demo ephemera "
                                            + (demoEphemera.isEmpty() ? "none" : demoEphemera)), false);
                                    return 1;
                                })))
                        .then(Commands.literal("demolong")
                                .then(Commands.literal("on").executes(ctx -> demoLong(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> demoLong(ctx.getSource(), false))))
                        .then(Commands.literal("bardemo")
                                .then(Commands.literal("on").executes(ctx -> barDemo(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> barDemo(ctx.getSource(), false)))
                                .then(Commands.literal("health")
                                        .then(Commands.argument("percent", FloatArgumentType.floatArg(0.0F, 100.0F))
                                                .executes(ctx -> barHealth(ctx.getSource(),
                                                        FloatArgumentType.getFloat(ctx, "percent")))))
                                .then(Commands.literal("shield")
                                        .then(Commands.argument("percent", FloatArgumentType.floatArg(0.0F, 100.0F))
                                                .executes(ctx -> barShield(ctx.getSource(),
                                                        FloatArgumentType.getFloat(ctx, "percent")))))
                                .then(Commands.literal("down")
                                        .then(Commands.argument("phase", IntegerArgumentType.integer(0, 2))
                                                .then(Commands.argument("seconds", FloatArgumentType.floatArg(0.0F, 600.0F))
                                                        .executes(ctx -> barDown(ctx.getSource(),
                                                                IntegerArgumentType.getInteger(ctx, "phase"),
                                                                FloatArgumentType.getFloat(ctx, "seconds"), 0.0F))
                                                        .then(Commands.argument("from",
                                                                        FloatArgumentType.floatArg(0.0F, 100.0F))
                                                                .executes(ctx -> barDown(ctx.getSource(),
                                                                        IntegerArgumentType.getInteger(ctx, "phase"),
                                                                        FloatArgumentType.getFloat(ctx, "seconds"),
                                                                        FloatArgumentType.getFloat(ctx, "from"))))))))
                        .then(Commands.literal("givemod")
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .then(Commands.argument("rarity", IntegerArgumentType.integer(0, 3))
                                                .then(Commands.argument("level", IntegerArgumentType.integer(0, 100))
                                                        .executes(ctx -> giveModule(ctx.getSource(),
                                                                StringArgumentType.getString(ctx, "type"),
                                                                IntegerArgumentType.getInteger(ctx, "rarity"),
                                                                IntegerArgumentType.getInteger(ctx, "level")))))))
                        .then(Commands.literal("other")
                                .then(Commands.literal("on").executes(ctx -> other(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> other(ctx.getSource(), false))))
                        .then(Commands.literal("guiscale")
                                .then(Commands.argument("scale", IntegerArgumentType.integer(0, 8)).executes(ctx -> {
                                    Minecraft mc = Minecraft.getMinecraft();
                                    mc.gameSettings.guiScale = IntegerArgumentType.getInteger(ctx, "scale");
                                    // 1.12.2 的界面倍数每帧现算，开着的界面要自己按新倍数重排
                                    if (mc.currentScreen != null) {
                                        ScaledResolution sr = new ScaledResolution(mc);
                                        mc.currentScreen.onResize(mc, sr.getScaledWidth(), sr.getScaledHeight());
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal("gui scale "
                                            + Window.get().getGuiScale()), false);
                                    return 1;
                                })))
                        .then(weaponCommand("weapon", LichWeaponLayer.WORLD))
                        .then(weaponCommand("weaponportrait", LichWeaponLayer.PORTRAIT))
                        .then(weaponCommand("weaponbust", LichWeaponLayer.BUST))
                        .then(Commands.literal("weaponarm")
                                .then(Commands.argument("ax", FloatArgumentType.floatArg())
                                        .then(Commands.argument("ay", FloatArgumentType.floatArg())
                                                .then(Commands.argument("az", FloatArgumentType.floatArg())
                                                        .then(Commands.argument("fx", FloatArgumentType.floatArg())
                                                                .then(Commands.argument("fy", FloatArgumentType.floatArg())
                                                                        .then(Commands.argument("fz", FloatArgumentType.floatArg())
                                                                                .executes(ctx -> {
                                                                                    LichWeaponLayer.tuneArm(
                                                                                            FloatArgumentType.getFloat(ctx, "ax"),
                                                                                            FloatArgumentType.getFloat(ctx, "ay"),
                                                                                            FloatArgumentType.getFloat(ctx, "az"),
                                                                                            FloatArgumentType.getFloat(ctx, "fx"),
                                                                                            FloatArgumentType.getFloat(ctx, "fy"),
                                                                                            FloatArgumentType.getFloat(ctx, "fz"));
                                                                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                                                                            LichWeaponLayer.describe(LichWeaponLayer.PORTRAIT)), false);
                                                                                    return 1;
                                                                                }))))))))
                        .then(Commands.literal("heldweapon")
                                .then(Commands.argument("index", IntegerArgumentType.integer(-1, 63)).executes(ctx -> {
                                    LichWeaponLayer.forceWeapon = IntegerArgumentType.getInteger(ctx, "index");
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            LichWeaponLayer.describe(LichWeaponLayer.WORLD)), false);
                                    return 1;
                                })))));
    }

    /** Boss 条的增幅、适应层数换成演示值 */
    /**
     * 单人存档里直接往背包塞一张指定的武器模组并设等级（摆界面测试用）：走内置服务器的线程，取图鉴给物品用的同一份模组
     */
    private static int giveModule(CommandSourceStack src, String type, int rarity, int level) {
        Minecraft mc = Minecraft.getMinecraft();
        MinecraftServer server = mc.getIntegratedServer();
        if (server == null || mc.player == null) {
            src.sendFailure(Component.literal("singleplayer only"));
            return 0;
        }
        UUID id = mc.player.getUniqueID();
        server.addScheduledTask(() -> {
            EntityPlayerMP p = server.getPlayerList().getPlayerByUUID(id);
            ItemStack st = CodexGiveItemPacket.findModule(type, true, rarity).copy();
            if (p == null || st.isEmpty()) {
                return;
            }
            if (level > 0) {
                ModuleLevelHelper.setModuleLevel(st, level);
            }
            InventoryUtil.giveOrDrop(p, st);
        });
        src.sendSuccess(() -> Component.literal("give module " + type), false);
        return 1;
    }

    private static int barDemo(CommandSourceStack src, boolean on) {
        LichBossBar.demoReadout = on;
        if (!on) {
            LichBossBar.clearDemo();
        }
        src.sendSuccess(() -> Component.literal("boss bar demo " + (on ? "on" : "off")), false);
        return 1;
    }

    /** Boss 条的生命按这个百分比画 */
    private static int barHealth(CommandSourceStack src, float percent) {
        LichBossBar.demoHealth = percent / 100.0F;
        src.sendSuccess(() -> Component.literal("boss bar health " + percent + "%"), false);
        return 1;
    }

    /** Boss 条的护盾按上限的这个百分比画（往上调时照常从左往右长） */
    private static int barShield(CommandSourceStack src, float percent) {
        LichBossBar.demoShield = percent / 100.0F;
        src.sendSuccess(() -> Component.literal("boss bar shield " + percent + "%"), false);
        return 1;
    }

    /** Boss 条按倒地画：打空了 {@code phase} 段，那段从 {@code from}% 起按 {@code seconds} 秒回满一整段的速度涨 */
    private static int barDown(CommandSourceStack src, int phase, float seconds, float from) {
        LichBossBar.demoDown(phase, seconds, from / 100.0F);
        src.sendSuccess(() -> Component.literal("boss bar downed: phase " + phase + ", "
                + (seconds > 0.0F ? seconds + " s per segment" : "held") + " from " + from + "%"), false);
        return 1;
    }

    /** 调玄骸手里的刀：weapon 调世界里的，weaponportrait 调档案、指南的全身像，weaponbust 调通讯窗的半身像 */
    private static LiteralArgumentBuilder<CommandSourceStack> weaponCommand(String literal, int mode) {
        String[] names = {"ox", "oy", "oz", "wrist", "twist", "roll", "scale"};
        ArgumentBuilder<CommandSourceStack, ?> tail =
                Commands.argument(names[6], FloatArgumentType.floatArg(0.1F, 5.0F)).executes(ctx -> {
                    float[] v = new float[names.length];
                    for (int i = 0; i < names.length; i++) {
                        v[i] = FloatArgumentType.getFloat(ctx, names[i]);
                    }
                    LichWeaponLayer.tune(mode, v[0], v[1], v[2], v[3], v[4], v[5], v[6]);
                    ctx.getSource().sendSuccess(() -> Component.literal(LichWeaponLayer.describe(mode)), false);
                    return 1;
                });
        for (int i = names.length - 2; i >= 0; i--) {
            tail = Commands.argument(names[i], FloatArgumentType.floatArg()).then(tail);
        }
        return Commands.literal(literal)
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(LichWeaponLayer.describe(mode)), false);
                    return 1;
                })
                .then(tail);
    }

    private static int other(CommandSourceStack src, boolean on) {
        forceOtherView = on;
        src.sendSuccess(() -> Component.literal("archive other view " + (on ? "on" : "off")), false);
        return 1;
    }

    private static int demo(CommandSourceStack src, boolean full, String stateName) {
        LichState state = LichState.STALKING;
        if (stateName != null) {
            try {
                state = LichState.valueOf(stateName.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                src.sendFailure(Component.literal("unknown state " + stateName));
                return 0;
            }
        }
        pending = full ? fullDemo(state) : emptyDemo();
        pendingOpen = true;
        return 1;
    }

    private static int demoTaken(CommandSourceStack src, int count, int total) {
        demoTaken = count;
        demoTakenTotal = Math.max(count, total);
        src.sendSuccess(() -> Component.literal(count < 0 ? "demo taken: default"
                : "demo taken " + count + " / " + demoTakenTotal), false);
        return 1;
    }

    private static int demoRoster(CommandSourceStack src, int count, int cap) {
        demoAllies = count;
        if (cap > 0) {
            demoRosterCap = cap;
        }
        src.sendSuccess(() -> Component.literal("demo roster " + demoAllies + " / " + demoRosterCap), false);
        return 1;
    }

    private static int demoLong(CommandSourceStack src, boolean on) {
        demoLong = on;
        src.sendSuccess(() -> Component.literal("demo long names " + (on ? "on" : "off")), false);
        return 1;
    }

    private static final String[] ALLY_NAMES = {"Varokk Ruhl", "Teshu Mak", "Ozzen Varn", "Kril Dathe", "Juun Oskar",
            "Mavek Thol", "Ryzz Okan", "Dagu Brek"};
    private static final String[] ALLY_LONG_NAMES = {"Vorrakthuun Ekmarravoss", "Ozzumbrathe Kelvaruun",
            "Thrakkalvoss Mordegrun", "Ekzarruthe Vonnamalk", "Gruvennakht Ossomarr", "Melkorrath Druuvenak",
            "Krovathuun Zellamorr", "Duurmekzar Vothallen"};

    /** 名册假数据：第一只（最早感化）是出战的那只、正在场上，第二只带幻纹 */
    private static List<LichArchivePacket.Ally> demoRoster() {
        List<LichArchivePacket.Ally> out = new ArrayList<>();
        String[] names = demoLong ? ALLY_LONG_NAMES : ALLY_NAMES;
        List<String> elements = KuvaWeaponUtil.LICH_ELEMENTS;
        int weapons = KuvaLichItems.KUVA_WEAPONS.size();
        for (int i = 0; i < demoAllies; i++) {
            String element = elements.isEmpty() ? "" : elements.get(i % elements.size());
            out.add(new LichArchivePacket.Ally(names[i % names.length], 2 + i * 3, 3 + (i * 2) % 6, 0x5EED0000 + i * 977,
                    weapons == 0 ? -1 : (i * 5) % weapons, element, i == 1 ? element : "", i == 0, i == 0));
        }
        return out;
    }

    @SubscribeEvent(order = 9)
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!pendingOpen) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.player == null) {
            return;
        }
        pendingOpen = false;
        mc.displayGuiScreen(new LichArchiveScreen(pending));
        pending = null;
    }

    // ==================== 假数据 ====================

    private static LichArchivePacket.Data fullDemo(LichState state) {
        int weapon = KuvaLichItems.KUVA_WEAPONS.isEmpty() ? -1 : demoWeapon % KuvaLichItems.KUVA_WEAPONS.size();
        int cooldown = state == LichState.COOLDOWN ? 7 * 60 + 20 : 0;
        WaitReason wait = WaitReason.NONE;
        LichStatePacket st = new LichStatePacket(state, wait, "Drokag Tuzz", 0x5EED1234, weapon, 7, 620, 2, 2,
                cooldown, 3, false, demoEphemera);
        ItemStack weaponStack = weapon >= 0 ? new ItemStack(KuvaLichItems.KUVA_WEAPONS.get(weapon)) : ItemStack.EMPTY;
        int[] attempts = {
                RequiemCard.packAttempt(new int[]{3, 6, 1}, new byte[]{1, 2, 0}, true),
                RequiemCard.packAttempt(new int[]{3, 0, 5}, new byte[]{1, 1, 2}, true),
                RequiemCard.packAttempt(new int[]{2, 6, 1}, new byte[]{2, 0, 0}, false),
                RequiemCard.packAttempt(new int[]{7, 4, 1}, new byte[]{2, 0, 0}, true),
                RequiemCard.packAttempt(new int[]{-1, 4, 0}, new byte[]{2, 0, 0}, false),
        };
        List<ItemStack> taken = new ArrayList<>();
        ItemStack[] pool = {
                new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.GOLDEN_APPLE, 2),
                new ItemStack(Items.BREAD, 12), new ItemStack(Items.EMERALD, 7), new ItemStack(Items.BOW),
                new ItemStack(Items.ENDER_PEARL, 4), new ItemStack(Items.IRON_INGOT, 16), new ItemStack(Items.SHIELD),
                new ItemStack(Blocks.TORCH, 32), new ItemStack(Items.COOKED_BEEF, 9), new ItemStack(Items.REDSTONE, 20),
                new ItemStack(Items.ARROW, 48), new ItemStack(Items.DYE, 11, EnumDyeColor.BLUE.getDyeDamage()), new ItemStack(Items.GOLD_INGOT, 5),
                new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Blocks.LOG, 30), new ItemStack(Items.COAL, 25),
                new ItemStack(Items.EXPERIENCE_BOTTLE, 6), new ItemStack(Items.NAME_TAG), new ItemStack(Items.SADDLE),
                new ItemStack(Items.TOTEM_OF_UNDYING), new ItemStack(Items.ELYTRA)
        };
        int takenTotal;
        if (demoTaken < 0) {
            for (ItemStack s : pool) {
                taken.add(s);
            }
            takenTotal = taken.size() + 9;
        } else {
            for (int i = 0; i < demoTaken; i++) {
                ItemStack s = pool[i % pool.length].copy();
                if (i % 5 == 1 && s.isItemEnchantable()) {
                    s.addEnchantment(Enchantments.UNBREAKING, 3);
                }
                taken.add(s);
            }
            takenTotal = demoTakenTotal;
        }
        return new LichArchivePacket.Data(st, "minecraft:dark_forest", "minecraft:overworld", weaponStack, 3, 7,
                // 档位：适应强、增幅中、自愈专长、震荡中、吸血弱，按种子抽的
                new LichArchivePacket.Stats(new int[]{100, 130, 75, 70}, 6, 6, 50, 276, 127, 352, 0x476, 15, 25),
                21, 35, 15, 4,
                2, 7, 11, new int[]{3, -1, 6},
                new LichArchivePacket.Card[]{
                        new LichArchivePacket.Card(3, 1, 3), new LichArchivePacket.Card(6, 0, 3),
                        new LichArchivePacket.Card(1, 2, 3)},
                attempts, takenTotal, taken, "", 0).withRoster(demoRoster(), demoRosterCap, demoInbox);
    }

    private static LichArchivePacket.Data emptyDemo() {
        LichStatePacket st = new LichStatePacket(LichState.UNBORN, WaitReason.NONE, "", 0, -1, 0, 0, 0, 0, 0, 2, false);
        return new LichArchivePacket.Data(st, "", "", ItemStack.EMPTY, 0, 0,
                LichArchivePacket.Stats.NONE, 0, 0, 0, 0,
                0, 2, 6, new int[]{-1, -1, -1},
                new LichArchivePacket.Card[]{new LichArchivePacket.Card(5, 0, 3), LichArchivePacket.Card.EMPTY,
                        LichArchivePacket.Card.EMPTY},
                new int[0], 0, Compat.listOf(), demoFate == 0 ? "" : demoLong ? ALLY_LONG_NAMES[0] : "Varokk Ruhl", demoFate)
                .withRoster(demoRoster(), demoRosterCap, demoInbox);
    }
}
