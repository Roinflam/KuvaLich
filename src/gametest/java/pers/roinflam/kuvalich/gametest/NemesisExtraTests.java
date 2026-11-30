package pers.roinflam.kuvalich.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import io.netty.buffer.Unpooled;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.BeforeBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.TranslatableContents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.util.EnumHand;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.AxisAlignedBB;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformNetwork;
import pers.roinflam.kuvalich.mc112.command.BrigadierCommand;
import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.platform.PlatformNetwork;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.network.KuvaPackets;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.comm.CommSpeaker;
import pers.roinflam.kuvalich.comm.KuvaComm;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.nemesis.EncounterEnd;
import pers.roinflam.kuvalich.nemesis.LichArchiveService;
import pers.roinflam.kuvalich.nemesis.LichComms;
import pers.roinflam.kuvalich.nemesis.LichDirector;
import pers.roinflam.kuvalich.nemesis.LichLine;
import pers.roinflam.kuvalich.nemesis.LichNames;
import pers.roinflam.kuvalich.nemesis.LichPersona;
import pers.roinflam.kuvalich.nemesis.LichProfile;
import pers.roinflam.kuvalich.nemesis.LichTraits;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.network.packet.KuvaCommPacket;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;
import pers.roinflam.kuvalich.network.packet.LichArchivePacket;
import pers.roinflam.kuvalich.network.packet.LichArchiveRequestPacket;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * 专属玄骸服务端外围：名字、弱点抗性、通讯限流与聊天回显、安魂通牒、没收、谜语解全、档案请求限流、管理命令
 *
 * <p>要看「真的发出去了什么」的测试直接读测试玩家连接上积下的出站包：测试玩家的连接挂在一个
 * {@link EmbeddedChannel} 上，服务端发给他的包都留在通道的出站队列里，按模组通道的包序号认出是哪种包再解码。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NemesisExtraTests {

    private static final String CORE = "kl_nemesis_extra";
    private static final String ISO_ULTIMATUM = "kl_nemesis_iso_ultimatumOwn";
    private static final String ISO_COMMANDS = "kl_nemesis_iso_commandsSmoke";
    private static final String CFG_CONFISCATE = "kl_cfg_confiscateOnlyWithLich";
    private static final String CFG_ECHO = "kl_cfg_chatEchoModes";

    private static final ResourceLocation CHANNEL = KuvaIds.of(Reference.MOD_ID, "main");

    private static EnumDifficulty savedDifficulty;

    private NemesisExtraTests() {
    }

    // ==================== #12 名字：确定、合规、够多 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void nameDeterminism(GameTestHelper h) {
        Set<String> distinct = new HashSet<>();
        int originalHits = 0;
        for (long seed = 0; seed < 100000; seed++) {
            String a = LichNames.generate(seed);
            String b = LichNames.generate(seed);
            if (!a.equals(b)) {
                h.fail("同一个种子应当拼出同一个名字：种子 " + seed + " 得到 " + a + " / " + b);
                return;
            }
            if (!LichNames.passesRules(a) || !LichNames.isAllowed(a)) {
                h.fail("拼出来的名字应当合规：种子 " + seed + " 得到 " + a);
                return;
            }
            String lower = a.toLowerCase(Locale.ROOT);
            for (char ch : new char[]{'q', 'w', 'y', 'c', 'j'}) {
                if (lower.indexOf(ch) >= 0) {
                    h.fail("名字里不该有 " + ch + "：" + a);
                    return;
                }
            }
            int space = lower.indexOf(' ');
            if (LichNames.ORIGINAL.contains(lower.substring(0, space))
                    || LichNames.ORIGINAL.contains(lower.substring(space + 1))) {
                originalHits++;
            }
            distinct.add(a);
        }
        h.assertTrue(originalHits == 0, "名或姓不应当撞上原作玄骸的名字，命中 " + originalHits + " 次");
        h.assertTrue(distinct.size() >= 20000, "十万个种子应当拼出至少两万个不同的名字，实际 " + distinct.size());
        // 几条拒收规则本身
        h.assertTrue(!LichNames.passesRules("Fabb Kogg") && !LichNames.passesRules("Grul Fett"), "原作名应当被拒");
        h.assertTrue(!LichNames.passesRules("Kraaag Tuzz"), "三连字母应当被拒");
        h.assertTrue(!LichNames.passesRules("Gaau Tuzz"), "名里三个元音连写应当被拒");
        h.assertTrue(!LichNames.passesRules("Drokagzsh Tuzz"), "名超过 8 个字母应当被拒");
        h.assertTrue(!LichNames.isAllowed("Bigshit Mo") && !LichNames.isAllowed("Ab§c"), "不雅词、格式代码应当被拒");
        h.assertTrue(LichNames.isAllowed("Vrok Tazz") && !LichNames.isAllowed(" Vrok"), "首尾空白应当被拒");
        h.assertTrue(LichNames.upper("Drokag Tuzz").equals("DROKAG TUZZ"), "全大写写法");
        h.succeed();
    }

    // ==================== 专属面板（按种子、等级、性格） ====================

    @GameTest(template = "empty", batch = CORE)
    public static void traitsBySeed(GameTestHelper h) {
        int[] personas = new int[2];
        int[] weakCount = new int[4];
        // 各性格各项技能的档位合计（专长按 3 算），比两种性格的偏向
        int[][] tierSum = new int[2][LichTraits.SKILLS];
        for (long seed = 0; seed < 4000; seed++) {
            LichTraits t = LichTraits.seeded(seed, 2, 0.15D);
            LichTraits again = LichTraits.seeded(seed, 2, 0.15D);
            h.assertTrue(t.packedTiers() == again.packedTiers() && t.maxHealth == again.maxHealth
                    && java.util.Arrays.equals(t.affinityPercents(), again.affinityPercents()), "同一个种子应当同一个结果");
            boolean jovial = t.persona == LichPersona.JOVIAL;
            h.assertTrue(t.persona == LichPersona.of((int) seed), "性格和台词那边同一个算法");
            personas[jovial ? 0 : 1]++;
            int weak = 0;
            int resist = 0;
            for (int c = 0; c < LichTraits.CATEGORIES; c++) {
                double m = t.affinity(c);
                if (m > 1.0D) {
                    weak++;
                    weakCount[c]++;
                    h.assertTrue(m >= 1.25D - 1.0E-9D && m <= 1.40D + 1.0E-9D, "弱点倍率应当在 1.25~1.40：" + m);
                } else if (m < 1.0D) {
                    resist++;
                    double low = c == LichTraits.CAT_MELEE ? LichTraits.MELEE_RESIST_FLOOR : jovial ? 0.75D : 0.60D;
                    h.assertTrue(m >= low - 1.0E-9D && m <= (jovial ? 0.85D : 0.75D) + 1.0E-9D
                            || c == LichTraits.CAT_MELEE && Math.abs(m - LichTraits.MELEE_RESIST_FLOOR) < 1.0E-9D,
                            "抗性倍率越界：种子 " + seed + " 第 " + c + " 类 " + m);
                }
            }
            h.assertTrue(jovial ? weak == 2 && resist == 1 : weak == 1 && resist == 2,
                    "活泼 2 弱 1 抗、理性 1 弱 2 抗：种子 " + seed + " 得到 " + weak + " 弱 " + resist + " 抗");
            int sig = t.signature();
            h.assertTrue(sig >= 0 && (jovial ? sig == LichTraits.FURY || sig == LichTraits.QUAKE || sig == LichTraits.LIFESTEAL
                    : sig == LichTraits.ADAPT || sig == LichTraits.REGEN || sig == LichTraits.QUAKE),
                    "专长应当在性格的池子里：种子 " + seed + " 得到 " + sig);
            int sigs = 0;
            for (int i = 0; i < LichTraits.SKILLS; i++) {
                sigs += t.isSignature(i) ? 1 : 0;
                tierSum[jovial ? 0 : 1][i] += t.tier(i);
            }
            h.assertTrue(sigs == 1, "专长恰好一项");
            double hpBase = LichTraits.BASE_HEALTH * (jovial ? 0.85D : 1.20D);
            h.assertTrue(t.maxHealth >= hpBase * 0.92D - 1.0E-6D && t.maxHealth <= hpBase * 1.08D + 1.0E-6D,
                    "2 级生命应当在性格底子 ±8% 内：" + t.maxHealth);
        }
        h.assertTrue(personas[0] > 1600 && personas[1] > 1600, "两种性格应当差不多一半一半：" + personas[0] + " / " + personas[1]);
        for (int i = 0; i < 4; i++) {
            h.assertTrue(weakCount[i] > 700, "四类都应当有机会当弱点：第 " + i + " 类只有 " + weakCount[i] + " 次");
        }
        h.assertTrue(tierSum[0][LichTraits.FURY] > tierSum[1][LichTraits.FURY]
                && tierSum[0][LichTraits.LIFESTEAL] > tierSum[1][LichTraits.LIFESTEAL]
                && tierSum[1][LichTraits.ADAPT] > tierSum[0][LichTraits.ADAPT]
                && tierSum[1][LichTraits.REGEN] > tierSum[0][LichTraits.REGEN], "活泼偏增幅、吸血，理性偏适应、自愈");
        h.succeed();
    }

    @GameTest(template = "empty", batch = CORE)
    public static void traitsRankCurve(GameTestHelper h) {
        double[] expect = {0.85D, 1.0D, 1.15D, 1.30D, 1.45D, 1.60D, 1.60D, 1.60D};
        for (int rank = 1; rank <= expect.length; rank++) {
            h.assertTrue(Math.abs(LichTraits.rankScale(rank, 0.15D) - expect[rank - 1]) < 1.0E-9D,
                    rank + " 级的倍率应当是 " + expect[rank - 1]);
        }
        h.assertTrue(LichTraits.rankScale(5, 0.0D) == 1.0D, "步长 0 时不随等级变");
        // 关掉每只不同：2 级就是改版前所有玄骸那套
        LichTraits plain = LichTraits.uniform(12345L, 2, 0.15D);
        h.assertTrue(!plain.varied && plain.maxHealth == LichTraits.BASE_HEALTH && plain.attack == LichTraits.BASE_ATTACK
                && plain.armor == LichTraits.BASE_ARMOR && plain.signature() == -1
                && plain.adaptPercent() == 5 && plain.adaptStacks() == 6 && plain.furyScale() == 1.0D
                && plain.lifesteal() == 0.2D && plain.quakeRadius() == 3.0D && plain.regenScale() == 1.0D,
                "固定面板 2 级应当和改版前一样");
        h.assertTrue(plain.affinityMask() == 0xC2, "固定面板的弱点抗性应当是弱弓箭、抗其他弹射物和魔法（0xC2）");
        h.assertTrue(Math.abs(LichTraits.uniform(12345L, 1, 0.15D).maxHealth - 170.0D) < 1.0E-9D, "1 级是 85%");
        LichTraits r2 = LichTraits.seeded(777L, 2, 0.15D);
        LichTraits r4 = LichTraits.seeded(777L, 4, 0.15D);
        h.assertTrue(Math.abs(r4.maxHealth - r2.maxHealth * 1.30D) < 1.0E-6D && Math.abs(r4.armor - r2.armor * 1.30D) < 1.0E-9D
                && r4.attack == r2.attack && r4.packedTiers() == r2.packedTiers(), "等级只改生命和护甲");
        h.succeed();
    }

    // ==================== 通讯限流 ====================

    @GameTest(template = "empty", batch = CORE, timeoutTicks = 500)
    public static void commCooldown(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        giveLich(p);
        drain(p);
        h.assertTrue(LichComms.say(p, LichLine.ARRIVE), "第一句应当发出去");
        List<KuvaCommPacket> sent = comms(p);
        h.assertTrue(sent.size() == 1 && sent.get(0).speaker == CommSpeaker.LICH
                        && keyOf(sent.get(0).line).startsWith(lichKeyPrefix(p, "arrive")),
                "应当正好发了一个玄骸的到场通讯包，实际 " + sent.size());
        h.assertTrue((sent.get(0).flags & KuvaComm.ARRIVAL) != 0, "到场那句应当带青色故障显形");
        h.assertTrue(sent.get(0).look != null && sent.get(0).look.seed() == (int) card(p).getLichSeed(),
                "外观应当是他那只的种子");
        h.assertTrue(!LichComms.say(p, LichLine.DEPART), "400 ms 内同一个发言人的第二句应当被丢");
        h.assertTrue(LichComms.say(p, LichLine.LOTUS_LICH_BORN), "Lotus 和玄骸分开算，同一刻应当能发");
        List<KuvaCommPacket> lotus = comms(p);
        h.assertTrue(lotus.size() == 1 && lotus.get(0).speaker == CommSpeaker.LOTUS, "应当发了 Lotus 那句");

        // 不重复：不受限流地连发 30 句随机嘲讽，相邻两句不应当相同
        int last = -1;
        for (int i = 0; i < 30; i++) {
            h.assertTrue(LichComms.sayExact(p, LichLine.IDLE, -1, null), "管理用的发送不受限流");
            int now = LichComms.lastIndex(p, LichLine.IDLE);
            h.assertTrue(now != last, "同一类连着两次不应当抽到同一条（第 " + i + " 次）");
            last = now;
        }
        drain(p);

        h.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertTrue(!LichComms.say(p, LichLine.IDLE), "低优先级的在 8 秒内有过通讯时应当被丢");
                    h.assertTrue(LichComms.say(p, LichLine.DEPART), "过了 400 ms，中优先级的应当能发");
                })
                .thenIdle(165)
                .thenExecute(() -> h.assertTrue(LichComms.say(p, LichLine.CONFISCATE),
                        "8 秒没说话，没收那句应当能发"))
                .thenIdle(165)
                .thenExecute(() -> {
                    h.assertTrue(!LichComms.say(p, LichLine.CONFISCATE), "没收类 30 秒内只说一句");
                    h.assertTrue(LichComms.say(p, LichLine.IDLE), "8 秒没说话，随机嘲讽应当能发");
                })
                .thenSucceed();
    }

    // ==================== 聊天回显三档 ====================

    @GameTest(template = "empty", batch = CFG_ECHO)
    public static void chatEchoModes(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        giveLich(p);
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichCommChatEcho, ModConfig.KuvaLichConfig.LichCommEcho.NONE);
        for (LichLine line : LichLine.values()) {
            h.assertTrue((LichComms.flagsFor(line) & KuvaComm.CHAT_COPY) == 0, "「不回显」时 " + line + " 不应当进聊天栏");
        }
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichCommChatEcho, ModConfig.KuvaLichConfig.LichCommEcho.IMPORTANT);
        LichLine[] important = {LichLine.BIRTH, LichLine.FAIL, LichLine.VANQUISHED, LichLine.KILLED_YOU, LichLine.YOU_DIED,
                LichLine.CONVERTED};
        for (LichLine line : LichLine.values()) {
            boolean expect = false;
            for (LichLine i : important) {
                expect |= i == line;
            }
            h.assertTrue(((LichComms.flagsFor(line) & KuvaComm.CHAT_COPY) != 0) == expect,
                    "「重要」时 " + line + (expect ? " 应当" : " 不应当") + "进聊天栏");
        }
        drain(p);
        h.assertTrue(LichComms.sayExact(p, LichLine.FAIL, 0, null), "应当发出去");
        List<KuvaCommPacket> fail = comms(p);
        h.assertTrue(fail.size() == 1 && (fail.get(0).flags & KuvaComm.CHAT_COPY) != 0, "判错那句的包里应当带「进聊天栏」");
        KuvaTestKit.override(ModConfig.KUVA_LICH.lichCommChatEcho, ModConfig.KuvaLichConfig.LichCommEcho.ALL);
        for (LichLine line : LichLine.values()) {
            h.assertTrue((LichComms.flagsFor(line) & KuvaComm.CHAT_COPY) != 0, "「全部」时 " + line + " 应当进聊天栏");
        }
        h.assertTrue(LichComms.sayExact(p, LichLine.IDLE, 0, null), "应当发出去");
        List<KuvaCommPacket> idle = comms(p);
        h.assertTrue(idle.size() == 1 && (idle.get(0).flags & KuvaComm.CHAT_COPY) != 0
                && (idle.get(0).flags & KuvaComm.AMBIENT) != 0, "「全部」时随机嘲讽也进聊天栏，并且标成随口一句");
        h.succeed();
    }

    @AfterBatch(batch = CFG_ECHO)
    public static void afterEcho(WorldServer level) {
        Wire.uninstall();
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 没收只在有玄骸时 ====================

    @GameTest(template = "empty", batch = CFG_CONFISCATE, timeoutTicks = 100)
    public static void confiscateOnlyWithLich(GameTestHelper h) {
        KuvaTestKit.override(ModConfig.KUVA_LICH.confiscationChance, 100.0D);
        WorldServer level = h.getLevel();

        // 揭开过密语、但这一只已经没了：不没收
        EntityPlayerMP without = KuvaTestKit.player(h);
        RequiemCard c0 = card(without);
        c0.setUnlockedCardStatus(1);
        c0.setOneRiddle(0);
        h.assertTrue(!c0.hasLich() && c0.hasAnyRiddleUnlocked(), "前提：揭开过密语、没有玄骸");
        EntityItem apple = drop(level, without, new ItemStack(Items.APPLE, 3));
        apple.onCollideWithPlayer(without);
        h.assertTrue(c0.getConfiscatedItemCount() == 0, "没有玄骸时不应当没收");
        h.assertTrue(countItem(without.inventory, Items.APPLE) == 3, "没有玄骸时应当照常捡起");

        // 有玄骸：概率 100% 一定没收
        EntityPlayerMP with = KuvaTestKit.player(h);
        giveLich(with);
        RequiemCard c1 = card(with);
        drain(with);
        EntityItem bread = drop(level, with, new ItemStack(Items.BREAD, 2));
        bread.onCollideWithPlayer(with);
        h.assertTrue(c1.getConfiscatedItemCount() == 1, "有玄骸时应当没收，实际 " + c1.getConfiscatedItemCount());
        h.assertTrue(bread.isDead && countItem(with.inventory, Items.BREAD) == 0, "被没收的东西不应当进背包");
        List<KuvaFxPacket> fx = fx(with);
        h.assertTrue(fx.stream().anyMatch(f -> f.fx == FxId.CONFISCATE.id && f.a == with.getEntityId() + 1),
                "应当给附近的人发没收演出（a = 被没收的人）");
        h.startSequence()
                .thenIdle(8)
                .thenExecute(() -> {
                    List<KuvaCommPacket> sent = comms(with);
                    h.assertTrue(sent.size() == 1 && keyOf(sent.get(0).line).startsWith(lichKeyPrefix(with, "confiscate")),
                            "没收后应当嘲讽一句（通讯），实际 " + sent.size());
                })
                .thenSucceed();
    }

    @AfterBatch(batch = CFG_CONFISCATE)
    public static void afterConfiscate(WorldServer level) {
        Wire.uninstall();
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 档案请求限流 ====================

    @GameTest(template = "empty", batch = CORE, timeoutTicks = 2000)
    public static void archiveRequestThrottle(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        giveLich(p);
        drain(p);
        request(p);
        request(p);
        List<LichArchivePacket> first = archives(p);
        h.assertTrue(first.size() == 1, "500 ms 内连要两次只回一次，实际 " + first.size());
        LichArchivePacket.Data d = first.get(0).data();
        RequiemCard card = card(p);
        h.assertTrue(d.state().name.equals(card.getLichName()), "回的是他自己那只");
        LichTraits traits = LichTraits.current(card.getLichSeed(), card.getLichRank());
        h.assertTrue(java.util.Arrays.equals(d.stats().affinityPct(), traits.affinityPercents())
                && d.stats().skills() == traits.packedTiers() && d.stats().health() == (int) Math.round(traits.maxHealth),
                "档案面板照同一个函数");
        // 测试服的 tick 跑得比真实时间快，限流按真实时间算，所以按真实时间等
        long sentAt = millis();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(millis() - sentAt > 600L, "等过 500 ms"))
                .thenExecute(() -> {
                    request(p);
                    h.assertTrue(archives(p).size() == 1, "过了 500 ms 应当再回一次");
                })
                .thenSucceed();
    }

    // ==================== 谜语解全发演出 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void riddleSolvedSendsFx(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        Item riddle = KuvaLichItems.REQUIEM_RIDDLE.get();
        p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(riddle, 2));
        drain(p);
        riddle.onItemRightClick(h.getLevel(), p, EnumHand.MAIN_HAND);
        h.assertTrue(p.getHeldItemMainhand().getCount() == 2, "答案没齐时不应当用掉");
        h.assertTrue(fx(p).stream().noneMatch(f -> f.fx == FxId.RIDDLE_SOLVED.id), "答案没齐时不应当发解全演出");

        card.setOneAnswer(0);
        card.setTwoAnswer(3);
        card.setThreeAnswer(5);
        riddle.onItemRightClick(h.getLevel(), p, EnumHand.MAIN_HAND);
        h.assertTrue(p.getHeldItemMainhand().getCount() == 1, "答案齐了应当用掉一个");
        h.assertTrue(fx(p).stream().filter(f -> f.fx == FxId.RIDDLE_SOLVED.id).count() == 1,
                "应当只给本人发一个解全演出");
        h.succeed();
    }

    // ==================== 台词键和说话动画都在 ====================

    @GameTest(template = "empty", batch = CORE)
    public static void commKeysAndTalkAnimation(GameTestHelper h) {
        for (String lang : new String[]{"zh_cn", "en_us"}) {
            Set<String> json = readLangKeys(lang);
            h.assertTrue(json != null, "读不到语言文件 " + lang);
            for (LichLine line : LichLine.values()) {
                for (LichPersona persona : LichPersona.values()) {
                    for (int i = 0; i < line.count(); i++) {
                        String key = line.key(persona, i);
                        h.assertTrue(json.contains(key), lang + " 缺台词键 " + key);
                    }
                }
            }
            for (EphemeraType type : EphemeraType.all()) {
                h.assertTrue(json.contains(type.nameKey()) && json.contains(type.descKey()), lang + " 缺幻纹 " + type.id() + " 的名字或描述");
            }
        }
        // 两种性格大致各占一半
        int jovial = 0;
        for (int seed = 0; seed < 2000; seed++) {
            jovial += LichPersona.of(seed * 7919 + 13) == LichPersona.JOVIAL ? 1 : 0;
        }
        h.assertTrue(jovial > 800 && jovial < 1200, "两种性格应当差不多一样多，实际活泼 " + jovial + " / 2000");
        JsonObject anim = readJson("/assets/kuvalich/animations/kuva.animation.json");
        h.assertTrue(anim != null, "读不到动画文件");
        JsonObject all = anim.getAsJsonObject("animations");
        h.assertTrue(all.has("talk") && all.getAsJsonObject("talk").get("loop").getAsBoolean(), "应当有循环的 talk");
        h.assertTrue(all.has("talk_shout") && !all.getAsJsonObject("talk_shout").has("loop"), "应当有只播一遍的 talk_shout");
        h.succeed();
    }

    @AfterBatch(batch = CORE)
    public static void afterCore(WorldServer level) {
        Wire.uninstall();
        KuvaTestKit.afterBatch(level);
    }

    // ==================== #10 安魂通牒只召自己那只 ====================

    @BeforeBatch(batch = ISO_ULTIMATUM)
    public static void beforeUltimatum(WorldServer level) {
        rememberDifficulty(level.getMinecraftServer());
    }

    @GameTest(template = "empty", batch = ISO_ULTIMATUM, timeoutTicks = 200)
    public static void ultimatumOwn(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        prepareFront(h);
        Item ultimatum = KuvaLichItems.REQUIEM_ULTIMATUM.get();
        p.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(ultimatum, 3));

        // ① 还没有玄骸：不消耗、什么都不来
        ultimatum.onItemRightClick(h.getLevel(), p, EnumHand.MAIN_HAND);
        h.assertTrue(p.getHeldItemMainhand().getCount() == 3, "没有玄骸时不应当消耗");
        h.assertTrue(LichDirector.stateOf(p) == LichState.UNBORN && !LichDirector.getLich(p).isPresent(), "没有玄骸时什么都不来");

        // ② 有玄骸：消耗一个、怒气填满、先通讯后现身
        bornByProgress(p, card);
        card.setLichRage(0.2F);
        drain(p);
        ultimatum.onItemRightClick(h.getLevel(), p, EnumHand.MAIN_HAND);
        h.assertTrue(p.getHeldItemMainhand().getCount() == 2, "应当消耗一个，实际剩 " + p.getHeldItemMainhand().getCount());
        h.assertTrue(card.getLichRage() >= 1.0F, "怒气应当填满");
        h.assertTrue(LichDirector.stateOf(p) == LichState.ARRIVING, "应当在来的路上：" + LichDirector.stateOf(p));
        h.assertTrue(p.getCooldownTracker().hasCooldown(ultimatum), "用完应当有冷却");
        List<KuvaCommPacket> said = comms(p);
        h.assertTrue(said.stream().anyMatch(c -> keyOf(c.line).startsWith(lichKeyPrefix(p, "ultimatum"))
                && (c.flags & KuvaComm.ARRIVAL) != 0), "应当先发通牒那句（带青色故障显形）");

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(LichDirector.getLich(p).isPresent(), "玄骸还没到"))
                .thenExecute(() -> {
                    KuvaMasterEntity lich = LichDirector.getLich(p).get();
                    h.assertTrue(lich.isOwner(p) && lich.getLichName().equals(card.getLichName()), "来的应当是他自己那只");
                    h.assertTrue(lich.isAppearing(), "刚现身应当在显形期");
                    h.assertTrue(fx(p).stream().anyMatch(f -> f.fx == FxId.LICH_SUMMON.id && f.a == p.getEntityId() + 1
                            && f.entityId() == lich.getEntityId()), "现身时应当发召唤演出（a = 召唤者）");
                    // ③ 已经在场：不消耗
                    ultimatum.onItemRightClick(h.getLevel(), p, EnumHand.MAIN_HAND);
                    h.assertTrue(p.getHeldItemMainhand().getCount() == 2, "在场时再用不应当消耗");
                    LichDirector.endEncounter(p, lich, EncounterEnd.ADMIN, false);
                })
                .thenSucceed();
    }

    @AfterBatch(batch = ISO_ULTIMATUM)
    public static void afterUltimatum(WorldServer level) {
        Wire.uninstall();
        restoreDifficulty(level.getMinecraftServer());
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 管理命令每个子命令跑一遍 ====================

    @GameTest(template = "empty", batch = ISO_COMMANDS, timeoutTicks = 200)
    public static void commandsSmoke(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        RequiemCard card = card(p);
        prepareFront(h);
        MinecraftServer server = h.getLevel().getMinecraftServer();
        CommandSourceStack src = new CommandSourceStack(server, server, "Server");
        CommandDispatcher<CommandSourceStack> dispatcher = dispatcherOf(server);
        String n = p.getGameProfile().getName();
        Function<String, Integer> run = cmd -> {
            try {
                return dispatcher.execute("kuvalich lich " + cmd, src);
            } catch (CommandSyntaxException e) {
                throw new IllegalStateException("命令解析失败：" + cmd + "：" + e.getMessage(), e);
            }
        };

        h.assertTrue(run.apply("pause " + n + " on") == 1 && card.isLichPaused(), "pause on");
        h.assertTrue(run.apply("info " + n) == 1, "info（没有玄骸）");
        h.assertTrue(run.apply("summon " + n) == 0, "没有玄骸时 summon 应当失败");
        h.assertTrue(run.apply("birth " + n) == 1 && card.hasLich(), "birth");
        h.assertTrue(run.apply("birth " + n) == 0, "已有玄骸时 birth 应当失败");
        h.assertTrue(run.apply("info " + n) == 1, "info");
        h.assertTrue(run.apply("attempt " + n + " correct wrong none") == 1 && card.getAttempts().length == 1, "attempt");
        int packed = card.getAttempts()[0];
        h.assertTrue(RequiemCard.attemptResult(packed, 0) == RequiemCard.ATTEMPT_RIGHT
                && RequiemCard.attemptResult(packed, 1) == RequiemCard.ATTEMPT_WRONG
                && RequiemCard.attemptCardId(packed, 2) == RequiemCard.ATTEMPT_NO_CARD, "attempt 的编码");
        h.assertTrue(run.apply("attempt " + n + " right wrong none") == 0, "结果写错应当失败");
        h.assertTrue(run.apply("rage " + n + " 0.5") == 1 && Math.abs(card.getLichRage() - 0.5F) < 1.0E-4F, "rage");
        h.assertTrue(run.apply("cooldown " + n + " clear") == 1 && card.getLichCooldownUntil() == 0L, "cooldown clear");
        h.assertTrue(run.apply("taunt " + n + " arrive 2") == 1 && LichComms.lastIndex(p, LichLine.ARRIVE) == 1, "taunt 指定序号");
        h.assertTrue(run.apply("taunt " + n + " idle") == 1, "taunt 随机");
        h.assertTrue(run.apply("taunt " + n + " random") == 1, "taunt 随便一类");
        h.assertTrue(run.apply("taunt " + n + " archive") == 0, "archive 不支持");
        h.assertTrue(run.apply("taunt " + n + " nonsense") == 0, "不认识的类应当失败");
        h.assertTrue(run.apply("taunt " + n + " birth 9") == 0, "序号越界应当失败");
        h.assertTrue(run.apply("rename " + n + " Vrok Tazz") == 1 && card.getLichName().equals("Vrok Tazz"), "rename");
        h.assertTrue(run.apply("rename " + n + " Big Shit") == 0 && card.getLichName().equals("Vrok Tazz"), "不雅名应当被拒");
        h.assertTrue(run.apply("depart " + n) == 0, "不在场时 depart 应当失败");
        h.assertTrue(run.apply("summon " + n + " front") == 1, "summon front");
        KuvaMasterEntity lich = LichDirector.getLich(p).get();
        h.assertTrue(lich.getLichName().equals("Vrok Tazz"), "在场那只用改过的名字");
        h.assertTrue(run.apply("rename " + n + " Grul Morr") == 1 && lich.getLichName().equals("Grul Morr"), "改名在场那只跟着改");
        h.assertTrue(run.apply("summon " + n + " hunt") == 0, "在场时再召应当失败");
        h.assertTrue(run.apply("info " + n) == 1, "info（在场）");
        run.apply("down " + n);
        h.assertTrue(run.apply("depart " + n) == 1, "depart");
        // birth 不碰密语，这里先揭开一条，看 reset 动不动它
        card.setUnlockedCardStatus(1);
        h.assertTrue(run.apply("reset " + n) == 1 && !card.hasLich(), "reset");
        h.assertTrue(card.getUnlockedCardStatus() >= 1, "reset 不动谜语阶段");
        h.assertTrue(run.apply("summon " + n + " ultimatum") == 0, "没有玄骸时 summon ultimatum 应当失败");

        // 离场演出放完（8 tick）之后再召下一只：离场中的那只还算「在场」
        h.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertTrue(!LichDirector.getLich(p).isPresent(), "离场演出放完应当没有在场的了");
                    h.assertTrue(run.apply("birth " + n + " Zhaux Bekk") == 1 && card.hasLich()
                            && card.getLichName().equals("Zhaux Bekk"), "揭开过密语后作废的，birth 带名字应当能再生一只");
                    h.assertTrue(card.getLichGeneration() == 2, "第二只");
                    h.assertTrue(run.apply("down " + n) >= 0, "down（不在场时先召到面前）");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    run.apply("depart " + n);
                    h.assertTrue(run.apply("reset " + n) == 1 && !card.hasLich(), "第二只 reset");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertTrue(run.apply("birth " + n) == 1 && card.getLichGeneration() == 3, "第三只");
                    h.assertTrue(run.apply("summon " + n + " hunt") == 1, "summon hunt");
                    h.assertTrue(run.apply("reset " + n) == 1 && !card.hasLich(), "来的路上 reset");
                    h.assertTrue(run.apply("pause " + n + " off") == 1 && !card.isLichPaused(), "pause off");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    h.assertTrue(!LichDirector.getLich(p).isPresent(), "作废之后不应当再有在场的玄骸");
                    List<KuvaMasterEntity> left = h.getLevel().getEntitiesWithinAABB(KuvaMasterEntity.class,
                            new AxisAlignedBB(new BlockPos(p)).grow(64.0D), e -> e.isOwner(p) && !e.isDead);
                    h.assertTrue(left.isEmpty(), "世界里不应当留下他的玄骸：" + left.size());
                })
                .thenSucceed();
    }

    @BeforeBatch(batch = ISO_COMMANDS)
    public static void beforeCommands(WorldServer level) {
        rememberDifficulty(level.getMinecraftServer());
    }

    @AfterBatch(batch = ISO_COMMANDS)
    public static void afterCommands(WorldServer level) {
        restoreDifficulty(level.getMinecraftServer());
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 工具 ====================

    private static RequiemCard card(EntityPlayerMP p) {
        return KuvaTestKit.require(p.getCapability(CapabilityRegistryHandler.REQUIEM_CARD, null),
                () -> new IllegalStateException("测试玩家没有安魂卡能力"));
    }

    /** 直接给他写上一只玄骸（不走诞生流程，不排诞生通讯，免得搅了限流） */
    private static void giveLich(EntityPlayerMP p) {
        long seed = p.getUniqueID().getLeastSignificantBits();
        card(p).beginLich(LichNames.generate(seed), seed, LichProfile.weaponIndex(seed, KuvaLichItems.KUVA_WEAPONS.size()),
                "minecraft:plains", "minecraft:overworld");
    }

    /** 走正常的进度流程揭开第一条密语，再让玄骸诞生（平常要处决一只幼体，这里直接生） */
    private static void bornByProgress(EntityPlayerMP p, RequiemCard card) {
        int threshold = ModConfig.KUVA_LICH.firstStage.get();
        card.setDecryptionProgress(Math.max(0, threshold - 1));
        int levelBefore = card.getUnlockedCardStatus();
        card.addPotion(1);
        LichDirector.onDecryptionProgress(p, card, 1, levelBefore);
        LichDirector.birthNow(p);
    }

    private static EntityItem drop(WorldServer level, EntityPlayerMP p, ItemStack stack) {
        EntityItem e = new EntityItem(level, p.posX + 1.5D, p.posY, p.posZ, stack);
        e.setNoPickupDelay();
        level.spawnEntity(e);
        return e;
    }

    /** 面前落点要用的空地：在结构中心往前（+z）挖一块封闭的场地，并把测试区块同步载入 */
    private static void prepareFront(GameTestHelper h) {
        BlockPos origin = h.absolutePos(BlockPos.ORIGIN);
        ChunkPos chunk = new ChunkPos(origin);
        for (int dx = -1; dx < 4; dx++) {
            for (int dz = -1; dz < 4; dz++) {
                h.getLevel().getChunkFromChunkCoords(chunk.x + dx, chunk.z + dz);
            }
        }
        BlockPos c = KuvaTestKit.center(h);
        KuvaTestKit.openArena(h, c.getX() - 6, c.getX() + 6, c.getZ() - 3, c.getZ() + 11);
    }

    // -------- 读测试玩家收到的包 --------

    /** 扔掉到目前为止积下的包 */
    private static void drain(EntityPlayerMP p) {
        Wire.install();
        Wire.take(p);
    }

    /** 读出积下的、属于本模组通道的某一种包（读完就从队列里拿掉，其余的包一并丢掉） */
    private static <T> List<T> take(EntityPlayerMP p, Object sample, Function<FriendlyByteBuf, T> decoder) {
        int wanted = indexOf(sample);
        List<T> out = new ArrayList<>();
        for (byte[] raw : Wire.take(p)) {
            FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.wrappedBuffer(raw));
            if (data.readUnsignedByte() == wanted) {
                out.add(decoder.apply(data));
            }
            data.release();
        }
        return out;
    }

    private static List<KuvaCommPacket> comms(EntityPlayerMP p) {
        return take(p, new KuvaCommPacket(CommSpeaker.LOTUS, 0, null, Component.empty(), null, 0), KuvaCommPacket::decode);
    }

    private static List<KuvaFxPacket> fx(EntityPlayerMP p) {
        return take(p, new KuvaFxPacket(0, 0, 0, 0, 0, 0, 0), KuvaFxPacket::decode);
    }

    private static List<LichArchivePacket> archives(EntityPlayerMP p) {
        return take(p, new LichArchivePacket(LichArchiveService.build(p)), LichArchivePacket::decode);
    }

    /** 这种包在模组通道里的序号 */
    private static int indexOf(Object sample) {
        return Wire.entryOf(sample).index();
    }

    /** 模拟客户端发来一个「要档案」的请求：编成线上的字节，按服务端收包的规则读序号、解码、交给处理函数 */
    private static void request(EntityPlayerMP p) {
        LichArchiveRequestPacket packet = new LichArchiveRequestPacket();
        FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
        Wire.encode(Wire.entryOf(packet), packet, out);
        PacketTable.Entry<?> entry = ForgePlatformNetwork.entryFor(KuvaPackets.MAIN, out, Side.SERVER);
        if (entry == null) {
            throw new IllegalStateException("服务端应当认得这个包");
        }
        handle(entry, entry.decoder().apply(out), p);
        out.release();
    }

    @SuppressWarnings("unchecked")
    private static <T> void handle(PacketTable.Entry<T> entry, Object packet, EntityPlayerMP p) {
        entry.handler().accept((T) packet, p);
    }

    private static String keyOf(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString();
    }

    /** 这个玩家那只玄骸在某个场合的台词键前缀（按它的性格） */
    private static String lichKeyPrefix(EntityPlayerMP p, String situation) {
        return "kuvalich.comm.lich." + LichPersona.of((int) card(p).getLichSeed()).id + "." + situation + ".";
    }

    private static JsonObject readJson(String path) {
        try (InputStream in = NemesisExtraTests.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            return new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }

    /** 语言文件在 1.12.2 是 key=value 的 .lang，读出全部键 */
    private static Set<String> readLangKeys(String lang) {
        try (InputStream in = NemesisExtraTests.class.getResourceAsStream("/assets/kuvalich/lang/" + lang + ".lang")) {
            if (in == null) {
                return null;
            }
            Set<String> keys = new HashSet<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    int eq = line.indexOf('=');
                    if (eq > 0 && !line.startsWith("#")) {
                        keys.add(line.substring(0, eq).trim());
                    }
                }
            }
            return keys;
        } catch (Exception e) {
            return null;
        }
    }

    private static long millis() {
        return System.nanoTime() / 1000000L;
    }

    private static int countItem(InventoryPlayer inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** /kuvalich 注册时挂的是一条桥接指令，分发器在它的 protected 字段里；直接用分发器才拿得到每条子命令的返回值 */
    @SuppressWarnings("unchecked")
    private static CommandDispatcher<CommandSourceStack> dispatcherOf(MinecraftServer server) {
        try {
            Object command = server.getCommandManager().getCommands().get("kuvalich");
            Field f = BrigadierCommand.class.getDeclaredField("dispatcher");
            f.setAccessible(true);
            return (CommandDispatcher<CommandSourceStack>) f.get(command);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("取不到 /kuvalich 的分发器", e);
        }
    }

    private static void rememberDifficulty(MinecraftServer server) {
        savedDifficulty = server.getDifficulty();
        if (savedDifficulty == EnumDifficulty.PEACEFUL) {
            server.setDifficultyForAllWorlds(EnumDifficulty.NORMAL);
        }
    }

    private static void restoreDifficulty(MinecraftServer server) {
        if (savedDifficulty != null) {
            server.setDifficultyForAllWorlds(savedDifficulty);
            savedDifficulty = null;
        }
    }

    /**
     * 1.12.2：测试玩家的连接上没有 FML 的分发器，模组的包到不了他的出站队列。这里套在平台的发包口外面，
     * 把要发的包照线上的格式（序号加包体）编一份，按真实的投递范围分给收件人，其余照旧转给原来的实现
     */
    private static final class Wire implements PlatformNetwork {
        private static final Map<UUID, List<byte[]>> BOXES = new HashMap<>();
        private final PlatformNetwork next;

        private Wire(PlatformNetwork next) {
            this.next = next;
        }

        static void install() {
            if (Services.network() instanceof Wire) {
                return;
            }
            set(new Wire(Services.network()));
        }

        static void uninstall() {
            if (Services.network() instanceof Wire) {
                set(((Wire) Services.network()).next);
            }
            BOXES.clear();
        }

        private static void set(PlatformNetwork value) {
            try {
                Field f = Services.class.getDeclaredField("NETWORK");
                f.setAccessible(true);
                Object lazy = f.get(null);
                Field v = lazy.getClass().getDeclaredField("value");
                v.setAccessible(true);
                v.set(lazy, value);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("换不了平台的发包口", e);
            }
        }

        static List<byte[]> take(EntityPlayerMP p) {
            List<byte[]> out = BOXES.remove(p.getUniqueID());
            return out == null ? new ArrayList<>() : out;
        }

        static PacketTable.Entry<?> entryOf(Object packet) {
            for (PacketTable.Entry<?> e : KuvaPackets.MAIN.entries()) {
                if (e.type() == packet.getClass()) {
                    return e;
                }
            }
            throw new IllegalArgumentException("主通道里没有这种包：" + packet.getClass().getName());
        }

        static <T> void encode(PacketTable.Entry<T> entry, Object packet, FriendlyByteBuf out) {
            ForgePlatformNetwork.encode(entry, packet, out);
        }

        private static void deliver(EntityPlayer to, Object packet) {
            if (!(to instanceof EntityPlayerMP)) {
                return;
            }
            PacketTable.Entry<?> entry = null;
            for (PacketTable.Entry<?> e : KuvaPackets.MAIN.entries()) {
                if (e.type() == packet.getClass()) {
                    entry = e;
                }
            }
            if (entry == null) {
                return;
            }
            FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer());
            encode(entry, packet, out);
            byte[] raw = new byte[out.readableBytes()];
            out.readBytes(raw);
            out.release();
            BOXES.computeIfAbsent(to.getUniqueID(), id -> new ArrayList<>()).add(raw);
        }

        @Override
        public void register(PacketTable table) {
            next.register(table);
        }

        @Override
        public boolean ready() {
            return next.ready();
        }

        @Override
        public void toPlayer(EntityPlayerMP player, Object packet) {
            deliver(player, packet);
            next.toPlayer(player, packet);
        }

        @Override
        public void toServer(Object packet) {
            next.toServer(packet);
        }

        @Override
        public void toTracking(Entity entity, Object packet) {
            if (entity.world instanceof WorldServer) {
                for (EntityPlayer viewer : ((WorldServer) entity.world).getEntityTracker().getTrackingPlayers(entity)) {
                    deliver(viewer, packet);
                }
            }
            next.toTracking(entity, packet);
        }

        @Override
        public void toTrackingAndSelf(Entity entity, Object packet) {
            if (entity.world instanceof WorldServer) {
                for (EntityPlayer viewer : ((WorldServer) entity.world).getEntityTracker().getTrackingPlayers(entity)) {
                    deliver(viewer, packet);
                }
            }
            deliver(entity instanceof EntityPlayer ? (EntityPlayer) entity : null, packet);
            next.toTrackingAndSelf(entity, packet);
        }

        @Override
        public void toNear(World level, Vec3d point, double radius, Object packet) {
            for (EntityPlayer viewer : level.playerEntities) {
                double dx = point.x - viewer.posX;
                double dy = point.y - viewer.posY;
                double dz = point.z - viewer.posZ;
                if (dx * dx + dy * dy + dz * dz < radius * radius) {
                    deliver(viewer, packet);
                }
            }
            next.toNear(level, point, radius, packet);
        }

        @Override
        public void toAll(MinecraftServer server, Object packet) {
            for (EntityPlayerMP viewer : server.getPlayerList().getPlayers()) {
                deliver(viewer, packet);
            }
            next.toAll(server, packet);
        }
    }
}
