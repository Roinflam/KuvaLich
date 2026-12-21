package pers.roinflam.kuvalich.gametest;

import io.netty.buffer.Unpooled;
import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.mc112test.ServerSafe;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import pers.roinflam.kuvalich.mc112.net.KuvaMessage;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.network.play.server.SPacketCustomPayload;
import net.minecraft.network.Packet;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.init.Enchantments;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import net.minecraftforge.fml.common.network.FMLEmbeddedChannel;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.comm.CommSpeaker;
import pers.roinflam.kuvalich.comm.LichLook;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraLook;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.WaitReason;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformNetwork;
import pers.roinflam.kuvalich.network.KuvaPackets;
import pers.roinflam.kuvalich.network.packet.AllyCommandPacket;
import pers.roinflam.kuvalich.network.packet.CodexActionResultPacket;
import pers.roinflam.kuvalich.network.packet.CodexGiveItemPacket;
import pers.roinflam.kuvalich.network.packet.CodexInstallModulePacket;
import pers.roinflam.kuvalich.network.packet.DamagePacket;
import pers.roinflam.kuvalich.network.packet.DecryptionHudPacket;
import pers.roinflam.kuvalich.network.packet.ElementDebuffPacket;
import pers.roinflam.kuvalich.network.packet.EphemeraStatePacket;
import pers.roinflam.kuvalich.network.packet.EphemeraTunePacket;
import pers.roinflam.kuvalich.network.packet.GuideConfigSyncPacket;
import pers.roinflam.kuvalich.network.packet.KuvaCommPacket;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;
import pers.roinflam.kuvalich.network.packet.LichArchivePacket;
import pers.roinflam.kuvalich.network.packet.LichArchiveRequestPacket;
import pers.roinflam.kuvalich.network.packet.MeleeSlamPacket;
import pers.roinflam.kuvalich.network.packet.LichStatePacket;
import pers.roinflam.kuvalich.network.packet.MercyChoiceOpenPacket;
import pers.roinflam.kuvalich.network.packet.MercyChoicePacket;
import pers.roinflam.kuvalich.network.packet.MercyRequestPacket;
import pers.roinflam.kuvalich.network.packet.ModuleDiscoveryPacket;
import pers.roinflam.kuvalich.network.packet.NoticePacket;
import pers.roinflam.kuvalich.network.packet.RequiemGateFillPacket;
import pers.roinflam.kuvalich.network.packet.RivenCyclePacket;
import pers.roinflam.kuvalich.network.packet.RivenCycleStatePacket;
import pers.roinflam.kuvalich.network.packet.WarframeModuleSyncPacket;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 每个包造几份固定样本，经真实通道编成原版的自定义负载包，整包字节（通道名 + 序号字节 + 负载）写进基准文本
 * {@code PacketGolden}，再从这份字节解回来、重编一遍比字节。换网络层实现以后重跑，文本要逐字节相同。
 *
 * <p>只比 encode 出来的负载的话，包表里两项对调、方向写错都比不出来，所以一定要走 {@code toVanillaPacket}。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PacketGoldenTests {

    private static final ResourceLocation MAIN = KuvaIds.of(Reference.MOD_ID, "main");
    // 1.12.2：元素通道叫 kuvalich:element（通道名最长 20 个字符）
    private static final ResourceLocation ELEMENT = KuvaIds.of(Reference.MOD_ID, "element");
    private static final Dir C = Dir.PLAY_TO_CLIENT;
    private static final Dir S = Dir.PLAY_TO_SERVER;
    private static final int BYTES_PER_LINE = 32;

    /** 照 NetworkRegistryHandler / ElementEffectNetwork 的登记顺序和方向抄的，开测时再和通道里实际登记的对一遍 */
    private static final List<Entry> TABLE = Compat.listOf(
            new Entry(MAIN, 0, DamagePacket.class, C),
            new Entry(MAIN, 1, ModuleDiscoveryPacket.class, C),
            new Entry(MAIN, 2, CodexGiveItemPacket.class, S),
            new Entry(MAIN, 3, WarframeModuleSyncPacket.class, C),
            new Entry(MAIN, 4, DecryptionHudPacket.class, C),
            new Entry(MAIN, 5, RequiemGateFillPacket.class, S),
            new Entry(MAIN, 6, CodexInstallModulePacket.class, S),
            new Entry(MAIN, 7, CodexActionResultPacket.class, C),
            new Entry(MAIN, 8, GuideConfigSyncPacket.class, C),
            new Entry(MAIN, 9, KuvaFxPacket.class, C),
            new Entry(MAIN, 10, LichStatePacket.class, C),
            new Entry(MAIN, 11, LichArchiveRequestPacket.class, S),
            new Entry(MAIN, 12, LichArchivePacket.class, C),
            new Entry(MAIN, 13, KuvaCommPacket.class, C),
            new Entry(MAIN, 14, MercyRequestPacket.class, S),
            new Entry(MAIN, 15, NoticePacket.class, C),
            new Entry(MAIN, 16, RivenCyclePacket.class, S),
            new Entry(MAIN, 17, RivenCycleStatePacket.class, C),
            new Entry(MAIN, 18, MercyChoicePacket.class, S),
            new Entry(MAIN, 19, MercyChoiceOpenPacket.class, C),
            new Entry(MAIN, 20, AllyCommandPacket.class, S),
            new Entry(MAIN, 21, EphemeraStatePacket.class, C),
            new Entry(MAIN, 22, EphemeraTunePacket.class, S),
            new Entry(MAIN, 23, MeleeSlamPacket.class, S),
            new Entry(ELEMENT, 0, ElementDebuffPacket.class, C)
    );

    // 文本里写的方向名沿用 1.20.1 的 NetworkDirection 枚举名，两边的基准才能逐行比
    private enum Dir {
        PLAY_TO_CLIENT, PLAY_TO_SERVER
    }

    private @Desugar record Entry(ResourceLocation channel, int index, Class<?> type, Dir dir) {
    }

    private @Desugar record Reg(int index, Class<?> type, Optional<Dir> dir,
                       Optional<Function<FriendlyByteBuf, ?>> decoder) {
    }

    private static final class Run {
        final GoldenText out = new GoldenText("PacketGolden");
        final List<String> failures = new ArrayList<>();
        final Map<ResourceLocation, SimpleNetworkWrapper> channels = new HashMap<>();
        final Map<ResourceLocation, PacketTable> tables = new HashMap<>();
        /** 通道里实际登记的（序号 → 登记项）；反射读不到时没有这一项 */
        final Map<ResourceLocation, Map<Integer, Reg>> regs = new HashMap<>();

        void fail(String why) {
            failures.add(why);
        }
    }

    private PacketGoldenTests() {
    }

    @GameTest(template = "empty")
    public static void packetGolden(GameTestHelper h) {
        Run r = new Run();
        r.channels.put(MAIN, ForgePlatformNetwork.channel(KuvaPackets.MAIN.channel()));
        r.channels.put(ELEMENT, ForgePlatformNetwork.channel(KuvaPackets.ELEMENT.channel()));
        r.tables.put(MAIN, KuvaPackets.MAIN);
        r.tables.put(ELEMENT, KuvaPackets.ELEMENT);
        for (Map.Entry<ResourceLocation, SimpleNetworkWrapper> e : r.channels.entrySet()) {
            if (e.getValue() == null) {
                r.fail("通道 " + e.getKey() + " 没有登记");
                continue;
            }
            r.regs.put(e.getKey(), registered(r.tables.get(e.getKey())));
        }

        table(r);
        samples(r);

        r.out.write(h.getLevel().getMinecraftServer());
        if (!r.failures.isEmpty()) {
            h.fail(r.failures.size() + " 处不对，第一处：" + r.failures.get(0));
        }
        h.succeed();
    }

    // 文本只照 TABLE 写，通道里读到的只拿来核对：这样换了网络层、反射读不到了，这一段文本也不会跟着变
    private static void table(Run r) {
        r.out.line("包表");
        for (ResourceLocation ch : Compat.listOf(MAIN, ELEMENT)) {
            Map<Integer, Reg> regs = r.regs.get(ch);
            int n = 0;
            for (Entry e : TABLE) {
                if (!e.channel().equals(ch)) {
                    continue;
                }
                n++;
                r.out.line(ch + " " + e.index() + " " + e.type().getSimpleName() + " " + e.dir().name());
                if (regs == null) {
                    continue;
                }
                Reg g = regs.get(e.index());
                if (g == null || g.type() != e.type() || !g.dir().equals(Optional.of(e.dir()))) {
                    r.fail(ch + " 序号 " + e.index() + " 应为 " + e.type().getSimpleName() + " " + e.dir() + "，通道里是 "
                            + (g == null ? "空" : g.type().getSimpleName() + " " + g.dir().map(Enum::name).orElse("双向")));
                }
            }
            if (regs != null && regs.size() != n) {
                r.fail(ch + " 通道里登记了 " + regs.size() + " 个包，表里是 " + n + " 个");
            }
        }
        r.out.line("");
    }

    // 1.12.2 的通道里只登记一种消息，包序号和解码都在包表里：这里取包表实际的登记
    private static Map<Integer, Reg> registered(PacketTable table) {
        Map<Integer, Reg> out = new TreeMap<>();
        for (PacketTable.Entry<?> e : table.entries()) {
            out.put(e.index() & 0xff, new Reg(e.index(), e.type(),
                    Optional.of(e.direction() == PacketTable.Direction.TO_CLIENT ? C : S),
                    Optional.of(e.decoder())));
        }
        return out;
    }

    private static void samples(Run r) {
        LichStatePacket lich = new LichStatePacket(LichState.PRESENT, WaitReason.NONE, "Vesk Arru", 0x12345678, 3, 5,
                750, 2, 1, 0, 4, false, EphemeraType.SURGE.id());

        sample(r, DamagePacket.class, DamagePacket::decode, Compat.listOf(
                new DamagePacket(42, 123.5F, "§c", "", "", false, DamagePacket.MERGE_GROUP_GENERAL,
                        new Vec3d(1.5D, 64.0D, -3.25D)),
                new DamagePacket(DamagePacket.NO_ENTITY, 0.004F, "§b", "🎀", "§9❄", true, "cold",
                        new Vec3d(-100.125D, 70.5D, 2000.75D), 3500L)));

        // 解码时用的是 new HashSet<>(16)，样本也要是容量 16 的 HashSet，重编出来的顺序才和原来一样
        sample(r, ModuleDiscoveryPacket.class, ModuleDiscoveryPacket::decode, Compat.listOf(
                new ModuleDiscoveryPacket(new HashSet<>(Compat.listOf("serration:3", "vitality:0", "point_strike")), true),
                new ModuleDiscoveryPacket(new HashSet<>(Compat.listOf("streamline:1")), false),
                new ModuleDiscoveryPacket(new HashSet<>(), true)));

        sample(r, CodexGiveItemPacket.class, CodexGiveItemPacket::decode, Compat.listOf(
                new CodexGiveItemPacket("serration", true, 0),
                new CodexGiveItemPacket("vitality", false, 3)));

        ItemStack[] noMods = new ItemStack[8];
        Arrays.fill(noMods, ItemStack.EMPTY);
        ItemStack[] mods = noMods.clone();
        mods[0] = paper();
        mods[3] = sword();
        mods[7] = new ItemStack(Item.getItemFromBlock(Blocks.DIRT), 64);
        sample(r, WarframeModuleSyncPacket.class, WarframeModuleSyncPacket::decode, Compat.listOf(
                new WarframeModuleSyncPacket(noMods, new int[0], new int[0], ItemStack.EMPTY),
                new WarframeModuleSyncPacket(mods, new int[]{3, 0, 7}, new int[]{1, 2}, sword())));

        sample(r, DecryptionHudPacket.class, DecryptionHudPacket::decode, Compat.listOf(
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_PROGRESS, 1, 37, 100, 5),
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_REVEAL, 2, 0, 150, 12, 4, new int[]{3, 7, -1}, "", null),
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_COMPLETE, 0, 0, 100, 0, -1, new int[]{3, 7, 11},
                        "Vesk Arru", new int[]{2, 0, -1})));

        sample(r, RequiemGateFillPacket.class, RequiemGateFillPacket::decode, Compat.listOf(new RequiemGateFillPacket()));

        sample(r, CodexInstallModulePacket.class, CodexInstallModulePacket::decode, Compat.listOf(
                new CodexInstallModulePacket("serration", true, 2),
                new CodexInstallModulePacket("streamline", false, 1)));

        sample(r, CodexActionResultPacket.class, CodexActionResultPacket::decode, Compat.listOf(
                new CodexActionResultPacket("serration:2", CodexActionResultPacket.INSTALLED),
                new CodexActionResultPacket("vitality:0", CodexActionResultPacket.REJECTED),
                new CodexActionResultPacket("point_strike:3", CodexActionResultPacket.TAKEN)));

        Map<String, String> guide = new LinkedHashMap<>();
        guide.put("kuva_lich.first_stage", "100");
        guide.put("damage.crit_cap", "3.0");
        guide.put("指南.键", "数值");
        sample(r, GuideConfigSyncPacket.class, GuideConfigSyncPacket::decode, Compat.listOf(
                new GuideConfigSyncPacket(guide),
                new GuideConfigSyncPacket(new LinkedHashMap<>())));

        sample(r, KuvaFxPacket.class, KuvaFxPacket::decode, Compat.listOf(
                new KuvaFxPacket(3, 0, 1.5F, 64.0F, -2.25F, 0, 0),
                new KuvaFxPacket(17, 1235, -0.5F, 80.125F, 3.0F, 7, 255)));

        sample(r, LichStatePacket.class, LichStatePacket::decode, Compat.listOf(
                LichStatePacket.EMPTY,
                lich,
                new LichStatePacket(LichState.COOLDOWN, WaitReason.GRACE, "Tyrr Vok", -559038737, -1, 0, 0, 0, 0,
                        120, 1, true)));

        sample(r, LichArchiveRequestPacket.class, LichArchiveRequestPacket::decode,
                Compat.listOf(new LichArchiveRequestPacket()));

        // 第 2 件标过精简、第 3 件 NBT 超过上限会被剥掉，两条精简路径都拍进去
        BitSet slim = new BitSet();
        slim.set(1);
        LichArchivePacket.Data full = new LichArchivePacket.Data(lich, "minecraft:plains", "minecraft:overworld",
                sword(), 30, 40,
                new LichArchivePacket.Stats(new int[]{120, 80, 100, 150}, 25, 3, 400, 2500, 125, 35, 0b1011, 10, 5),
                115, 85, 0b101, 6, 2, 37, 150,
                new int[]{3, 7, -1},
                new LichArchivePacket.Card[]{new LichArchivePacket.Card(3, 1, 3), LichArchivePacket.Card.EMPTY,
                        new LichArchivePacket.Card(7, 0, 3)},
                new int[]{0x01020304, -1, 7},
                5, Compat.listOf(paper(), sword(), bulky(), new ItemStack(Item.getItemFromBlock(Blocks.DIRT), 64)), slim,
                "Old Kral", 3,
                Compat.listOf(new LichArchivePacket.Ally("Vesk Arru", 2, 4, 0x0BADF00D, 1, "heat", EphemeraType.SURGE.id(),
                                true, false),
                        new LichArchivePacket.Ally("Tyrr Vok", 3, 1, -42, -1, "", "", false, true)),
                3, 1);
        LichArchivePacket.Data bare = new LichArchivePacket.Data(LichStatePacket.EMPTY, "", "", ItemStack.EMPTY, 0, 0,
                LichArchivePacket.Stats.NONE, 100, 100, 0, 0, 0, 0, 100,
                new int[]{-1, -1, -1},
                new LichArchivePacket.Card[]{LichArchivePacket.Card.EMPTY, LichArchivePacket.Card.EMPTY,
                        LichArchivePacket.Card.EMPTY},
                new int[0], 0, Compat.listOf(), "", 0);
        sample(r, LichArchivePacket.class, LichArchivePacket::decode, Compat.listOf(
                new LichArchivePacket(full),
                new LichArchivePacket(bare)));

        sample(r, KuvaCommPacket.class, KuvaCommPacket::decode, Compat.listOf(
                new KuvaCommPacket(CommSpeaker.LOTUS, 0, null,
                        Component.translatable("kuvalich.comm.lotus.golden", "Tenno"), null, 3000),
                new KuvaCommPacket(CommSpeaker.LICH, 3, Component.literal("Vesk Arru"),
                        Component.literal("你逃不掉的。").withStyle(TextFormatting.RED),
                        new LichLook(0x12345678, 2, (byte) 4, 1234), 4000),
                new KuvaCommPacket(CommSpeaker.ORDIS, 1, Component.literal("Ordis"),
                        Component.translatable("item.minecraft.diamond_sword"), null, 0)));

        sample(r, MercyRequestPacket.class, MercyRequestPacket::decode, Compat.listOf(
                new MercyRequestPacket(1234),
                new MercyRequestPacket(0)));

        sample(r, NoticePacket.class, NoticePacket::decode, Compat.listOf(
                new NoticePacket(0, 0xFF5555, "message.kuvalich.golden", new Component[0]),
                new NoticePacket(NoticePacket.CHAT, 0x55FFFF, "message.kuvalich.ally.active", new Component[]{
                        Component.literal("Vesk Arru").withStyle(TextFormatting.RED),
                        Component.translatable("item.minecraft.diamond_sword")})));

        sample(r, RivenCyclePacket.class, RivenCyclePacket::decode, Compat.listOf(
                new RivenCyclePacket(5, RivenCyclePacket.ROLL, 1, 0),
                new RivenCyclePacket(5, RivenCyclePacket.PICK, 2, 1),
                new RivenCyclePacket(12, RivenCyclePacket.SWAP, 300, 2)));

        sample(r, RivenCycleStatePacket.class, RivenCycleStatePacket::decode, Compat.listOf(
                new RivenCycleStatePacket(5, 3, Compat.listOf(paper(), sword()), 2, 3, (byte) 0),
                new RivenCycleStatePacket(12, 300, Compat.listOf(), 0, 0, (byte) 2)));

        sample(r, MercyChoicePacket.class, MercyChoicePacket::decode, Compat.listOf(
                new MercyChoicePacket(MercyChoicePacket.VANQUISH),
                new MercyChoicePacket(MercyChoicePacket.CONVERT)));

        sample(r, MercyChoiceOpenPacket.class, MercyChoiceOpenPacket::decode, Compat.listOf(
                new MercyChoiceOpenPacket(1234, true, 200, "Tyrr Vok"),
                new MercyChoiceOpenPacket(77, false, 0, "")));

        sample(r, AllyCommandPacket.class, AllyCommandPacket::decode, Compat.listOf(
                new AllyCommandPacket(AllyCommandPacket.SET_ACTIVE, 2),
                new AllyCommandPacket(AllyCommandPacket.RELEASE, 7)));

        sample(r, EphemeraStatePacket.class, EphemeraStatePacket::decode, Compat.listOf(
                new EphemeraStatePacket(42, EphemeraLook.NONE),
                new EphemeraStatePacket(42, new EphemeraLook(EphemeraType.SURGE.id(), "ice", 0xFF4400, 0x112233,
                        EphemeraItem.GRADIENT_RADIAL, 1.5F, -0.25F))));

        sample(r, EphemeraTunePacket.class, EphemeraTunePacket::decode, Compat.listOf(
                new EphemeraTunePacket(3, EphemeraTunePacket.SET, 0xFF4400, 0x00AAFF, EphemeraItem.GRADIENT_RADIAL,
                        1.25F, 0.5F),
                EphemeraTunePacket.reset(3)));

        sample(r, MeleeSlamPacket.class, MeleeSlamPacket::decode, Compat.listOf(
                new MeleeSlamPacket(1), new MeleeSlamPacket(13), new MeleeSlamPacket(255)));

        sample(r, ElementDebuffPacket.class, ElementDebuffPacket::decode, Compat.listOf(
                new ElementDebuffPacket(1234, "heat", 100, 1),
                new ElementDebuffPacket(7, "toxin", 40, 0)));
    }

    // 物品一律用原版的：模组物品的数字 id 看登记顺序，换加载器就变，原版的不变
    private static ItemStack sword() {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.setItemDamage(25);
        s.addEnchantment(Enchantments.SHARPNESS, 3);
        KuvaItemData.setName(s, Component.literal("Kuva Bramma"));
        return s;
    }

    private static ItemStack paper() {
        ItemStack s = new ItemStack(Items.PAPER, 7);
        KuvaItemData.update(s, tag -> {
            tag.setString("kl_note", "golden");
            tag.setInteger("kl_n", 12345);
        });
        return s;
    }

    private static String repeat(char c, int n) {
        char[] chars = new char[n];
        Arrays.fill(chars, c);
        return new String(chars);
    }

    /** NBT 超过 LichArchivePacket.MAX_STACK_NBT，档案包里会被剥成光物品 */
    private static ItemStack bulky() {
        ItemStack s = new ItemStack(Items.WRITABLE_BOOK);
        KuvaItemData.update(s, t -> t.setString("blob", repeat('k', 3000)));
        return s;
    }

    private static Entry entry(Class<?> type) {
        for (Entry e : TABLE) {
            if (e.type() == type) {
                return e;
            }
        }
        throw new IllegalArgumentException("包表里没有 " + type.getName());
    }

    private static <M> void sample(Run r, Class<M> type, Function<FriendlyByteBuf, M> decode, List<M> samples) {
        Entry e = entry(type);
        for (int i = 0; i < samples.size(); i++) {
            String head = e.channel() + " " + e.index() + " " + type.getSimpleName() + " 样本" + (i + 1);
            r.out.line(head);
            String bad;
            try {
                byte[] bytes = wire(r, e, samples.get(i));
                hex(r.out, bytes);
                bad = roundTrip(r, e, bytes, decode);
            } catch (RuntimeException ex) {
                bad = ex.toString();
            }
            if (bad == null) {
                r.out.line("往返 ok");
            } else {
                r.out.line("往返 失败：" + bad);
                r.fail(head + "：" + bad);
            }
            r.out.line("");
        }
    }

    // 1.12.2：整包 = 通道名 + FML 的消息号（0）+ 包序号 + 包体；和 1.20.1 比，多一个消息号字节
    private static byte[] wire(Run r, Entry e, Object msg) {
        PacketTable.Entry<?> entry = r.tables.get(e.channel()).entries().get(e.index());
        FriendlyByteBuf body = new FriendlyByteBuf(Unpooled.buffer());
        encode(entry, msg, body);
        Side from = e.dir() == C ? Side.SERVER : Side.CLIENT;
        FMLEmbeddedChannel fml = NetworkRegistry.INSTANCE.getChannel(e.channel().toString(), from);
        FMLProxyPacket proxy = (FMLProxyPacket) fml.generatePacketFrom(new KuvaMessage(body));
        Packet<?> p;
        try {
            p = e.dir() == C ? proxy.toS3FPackets().get(0) : ServerSafe.toServerPacket(proxy);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
        boolean right = e.dir() == C ? p instanceof SPacketCustomPayload : p instanceof CPacketCustomPayload;
        if (!right) {
            throw new IllegalStateException(e.dir() + " 编出来的是 " + p.getClass().getSimpleName());
        }
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        try {
            p.writePacketData(buf);
            byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        } finally {
            buf.release();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void encode(PacketTable.Entry<?> entry, Object msg, FriendlyByteBuf out) {
        ForgePlatformNetwork.encode((PacketTable.Entry) entry, msg, out);
    }

    /**
     * 不走通道自己的收包：处理器解完当场就调 handle，拿不到解出来的对象，发往服务端的包还会真去执行。
     * 这里手动来：读通道名和消息号，再读一个无符号字节当包序号，按序号找包表里登记的解码器；
     * 字段比对一律靠重编一遍比字节，大多数包没有 equals。
     */
    @Nullable
    private static String roundTrip(Run r, Entry e, byte[] bytes, Function<FriendlyByteBuf, ?> decode) {
        PacketBuffer in = new PacketBuffer(Unpooled.wrappedBuffer(bytes));
        String name;
        PacketBuffer data;
        try {
            if (e.dir() == C) {
                SPacketCustomPayload back = new SPacketCustomPayload();
                back.readPacketData(in);
                name = ServerSafe.channel(back);
                data = ServerSafe.data(back);
            } else {
                CPacketCustomPayload back = new CPacketCustomPayload();
                back.readPacketData(in);
                name = back.getChannelName();
                data = back.getBufferData();
            }
        } catch (IOException ex) {
            return "整包读不回来：" + ex;
        }
        if (!e.channel().toString().equals(name)) {
            return "通道名读回来是 " + name;
        }
        int discriminator = data.readUnsignedByte();
        if (discriminator != 0) {
            return "消息号字节是 " + discriminator;
        }
        FriendlyByteBuf payload = new FriendlyByteBuf(data);
        int index = payload.readUnsignedByte();
        if (index != e.index()) {
            return "序号字节是 " + index;
        }
        Function<FriendlyByteBuf, ?> decoder = decode;
        Map<Integer, Reg> regs = r.regs.get(e.channel());
        if (regs != null) {
            Reg g = regs.get(index);
            if (g == null || !g.decoder().isPresent()) {
                return "通道里序号 " + index + " 没有解码器";
            }
            decoder = g.decoder().get();
        }
        Object msg = decoder.apply(payload);
        if (msg == null || msg.getClass() != e.type()) {
            return "解出来的是 " + (msg == null ? "null" : msg.getClass().getSimpleName());
        }
        if (payload.readableBytes() != 0) {
            return "解完还剩 " + payload.readableBytes() + " 字节没读";
        }
        byte[] again = wire(r, e, msg);
        if (!Arrays.equals(bytes, again)) {
            GoldenText diff = new GoldenText("");
            hex(diff, again);
            return "重编出来的字节不同：" + diff.text().replace('\n', ' ').trim();
        }
        return null;
    }

    private static void hex(GoldenText out, byte[] b) {
        StringBuilder sb = new StringBuilder(BYTES_PER_LINE * 2);
        for (int i = 0; i < b.length; i++) {
            if (i > 0 && i % BYTES_PER_LINE == 0) {
                out.line(sb.toString());
                sb.setLength(0);
            }
            sb.append(Character.forDigit((b[i] >> 4) & 0xF, 16)).append(Character.forDigit(b[i] & 0xF, 16));
        }
        out.line(sb.toString());
    }
}
