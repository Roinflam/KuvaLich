package pers.roinflam.kuvalich.gametest;

import io.netty.buffer.Unpooled;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.comm.CommSpeaker;
import pers.roinflam.kuvalich.comm.LichLook;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraLook;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.WaitReason;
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
import pers.roinflam.kuvalich.network.packet.LichStatePacket;
import pers.roinflam.kuvalich.network.packet.MercyChoiceOpenPacket;
import pers.roinflam.kuvalich.network.packet.MercyChoicePacket;
import pers.roinflam.kuvalich.network.packet.MeleeSlamPacket;
import pers.roinflam.kuvalich.network.packet.MercyRequestPacket;
import pers.roinflam.kuvalich.network.packet.ModuleDiscoveryPacket;
import pers.roinflam.kuvalich.network.packet.NoticePacket;
import pers.roinflam.kuvalich.network.packet.RequiemGateFillPacket;
import pers.roinflam.kuvalich.network.packet.RivenCyclePacket;
import pers.roinflam.kuvalich.network.packet.RivenCycleStatePacket;
import pers.roinflam.kuvalich.network.packet.WarframeModuleSyncPacket;
import pers.roinflam.kuvalich.platform.KuvaPayload;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * 每个包造几份固定样本，经原版自定义负载包的编解码器编成整包字节（负载 id + 负载），写进基准文本
 * {@code PacketGolden}，再从这份字节解回来、重编一遍比字节。换网络层实现以后重跑，文本要逐字节相同。
 *
 * <p>只比包类自己 encode 出来的字节的话，包表里两项对调、方向写错都比不出来，所以一定要走原版包的编解码器：
 * 它按负载 id 去 NeoForge 的登记表里找编解码，方向登记反了就找不到。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PacketGoldenTests {

    private static final ResourceLocation MAIN = KuvaIds.of(Reference.MOD_ID, "main");
    private static final ResourceLocation ELEMENT = KuvaIds.of(Reference.MOD_ID, "element_effect");
    private static final PacketTable.Direction C = PacketTable.Direction.TO_CLIENT;
    private static final PacketTable.Direction S = PacketTable.Direction.TO_SERVER;
    private static final int BYTES_PER_LINE = 32;

    /** 照 KuvaPackets 的登记顺序和方向抄的，开测时再和包表、NeoForge 里实际登记的对一遍 */
    private static final List<Entry> TABLE = List.of(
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

    private record Entry(ResourceLocation channel, int index, Class<?> type, PacketTable.Direction dir) {
        // 包表那一段的文本沿用 1.20.1 的方向名，两版的基准文本这一段能直接比
        String dirName() {
            return dir == C ? "PLAY_TO_CLIENT" : "PLAY_TO_SERVER";
        }
    }

    private static final class Run {
        final GoldenText out = new GoldenText("PacketGolden");
        final List<String> failures = new ArrayList<>();
        final Map<ResourceLocation, PacketTable> tables = new HashMap<>();
        /** 包表里实际登记的（序号 → 登记项） */
        final Map<ResourceLocation, Map<Integer, PacketTable.Entry<?>>> regs = new HashMap<>();

        void fail(String why) {
            failures.add(why);
        }
    }

    private PacketGoldenTests() {
    }

    @GameTest(template = "empty")
    public static void packetGolden(GameTestHelper h) {
        Run r = new Run();
        r.tables.put(MAIN, KuvaPackets.MAIN);
        r.tables.put(ELEMENT, KuvaPackets.ELEMENT);
        for (Map.Entry<ResourceLocation, PacketTable> e : r.tables.entrySet()) {
            Map<Integer, PacketTable.Entry<?>> regs = new TreeMap<>();
            for (PacketTable.Entry<?> entry : e.getValue().entries()) {
                regs.put(entry.index(), entry);
            }
            r.regs.put(e.getKey(), regs);
        }

        table(r);
        samples(r);

        r.out.write(h.getLevel().getServer());
        if (!r.failures.isEmpty()) {
            h.fail(r.failures.size() + " 处不对，第一处：" + r.failures.get(0));
        }
        h.succeed();
    }

    // 文本只照 TABLE 写，包表和 NeoForge 登记表里读到的只拿来核对
    private static void table(Run r) {
        r.out.line("包表");
        for (ResourceLocation ch : List.of(MAIN, ELEMENT)) {
            Map<Integer, PacketTable.Entry<?>> regs = r.regs.get(ch);
            PacketTable table = r.tables.get(ch);
            int n = 0;
            for (Entry e : TABLE) {
                if (!e.channel().equals(ch)) {
                    continue;
                }
                n++;
                r.out.line(ch + " " + e.index() + " " + e.type().getSimpleName() + " " + e.dirName());
                PacketTable.Entry<?> g = regs.get(e.index());
                if (g == null || g.type() != e.type() || g.direction() != e.dir()) {
                    r.fail(ch + " 序号 " + e.index() + " 应为 " + e.type().getSimpleName() + " " + e.dir() + "，包表里是 "
                            + (g == null ? "空" : g.type().getSimpleName() + " " + g.direction()));
                    continue;
                }
                ResourceLocation id = KuvaIds.of(Reference.MOD_ID, table.shortName() + e.index());
                if (!g.id().equals(id)) {
                    r.fail(ch + " 序号 " + e.index() + " 的负载 id 应为 " + id + "，包表里是 " + g.id());
                }
                PacketFlow flow = e.dir() == C ? PacketFlow.CLIENTBOUND : PacketFlow.SERVERBOUND;
                PacketFlow other = e.dir() == C ? PacketFlow.SERVERBOUND : PacketFlow.CLIENTBOUND;
                if (NetworkRegistry.getCodec(g.id(), ConnectionProtocol.PLAY, flow) == null) {
                    r.fail(g.id() + " 没有按 " + flow + " 登记进 NeoForge");
                } else if (NetworkRegistry.getCodec(g.id(), ConnectionProtocol.PLAY, other) != null) {
                    r.fail(g.id() + " 反方向 " + other + " 也收得下");
                }
            }
            if (regs.size() != n) {
                r.fail(ch + " 包表里登记了 " + regs.size() + " 个包，表里是 " + n + " 个");
            }
        }
        r.out.line("");
    }

    private static void samples(Run r) {
        LichStatePacket lich = new LichStatePacket(LichState.PRESENT, WaitReason.NONE, "Vesk Arru", 0x12345678, 3, 5,
                750, 2, 1, 0, 4, false, EphemeraType.SURGE.id());

        sample(r, DamagePacket.class, DamagePacket::decode, List.of(
                new DamagePacket(42, 123.5F, "§c", "", "", false, DamagePacket.MERGE_GROUP_GENERAL,
                        new Vec3(1.5D, 64.0D, -3.25D)),
                new DamagePacket(DamagePacket.NO_ENTITY, 0.004F, "§b", "🎀", "§9❄", true, "cold",
                        new Vec3(-100.125D, 70.5D, 2000.75D), 3500L)));

        // 解码时用的是 new HashSet<>(16)，样本也要是容量 16 的 HashSet，重编出来的顺序才和原来一样
        sample(r, ModuleDiscoveryPacket.class, ModuleDiscoveryPacket::decode, List.of(
                new ModuleDiscoveryPacket(new HashSet<>(List.of("serration:3", "vitality:0", "point_strike")), true),
                new ModuleDiscoveryPacket(new HashSet<>(List.of("streamline:1")), false),
                new ModuleDiscoveryPacket(new HashSet<>(), true)));

        sample(r, CodexGiveItemPacket.class, CodexGiveItemPacket::decode, List.of(
                new CodexGiveItemPacket("serration", true, 0),
                new CodexGiveItemPacket("vitality", false, 3)));

        ItemStack[] noMods = new ItemStack[8];
        Arrays.fill(noMods, ItemStack.EMPTY);
        ItemStack[] mods = noMods.clone();
        mods[0] = paper();
        mods[3] = sword();
        mods[7] = new ItemStack(Items.DIRT, 64);
        sample(r, WarframeModuleSyncPacket.class, WarframeModuleSyncPacket::decode, List.of(
                new WarframeModuleSyncPacket(noMods, new int[0], new int[0], ItemStack.EMPTY),
                new WarframeModuleSyncPacket(mods, new int[]{3, 0, 7}, new int[]{1, 2}, sword())));

        sample(r, DecryptionHudPacket.class, DecryptionHudPacket::decode, List.of(
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_PROGRESS, 1, 37, 100, 5),
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_REVEAL, 2, 0, 150, 12, 4, new int[]{3, 7, -1}, "", null),
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_COMPLETE, 0, 0, 100, 0, -1, new int[]{3, 7, 11},
                        "Vesk Arru", new int[]{2, 0, -1})));

        sample(r, RequiemGateFillPacket.class, RequiemGateFillPacket::decode, List.of(new RequiemGateFillPacket()));

        sample(r, CodexInstallModulePacket.class, CodexInstallModulePacket::decode, List.of(
                new CodexInstallModulePacket("serration", true, 2),
                new CodexInstallModulePacket("streamline", false, 1)));

        sample(r, CodexActionResultPacket.class, CodexActionResultPacket::decode, List.of(
                new CodexActionResultPacket("serration:2", CodexActionResultPacket.INSTALLED),
                new CodexActionResultPacket("vitality:0", CodexActionResultPacket.REJECTED),
                new CodexActionResultPacket("point_strike:3", CodexActionResultPacket.TAKEN)));

        Map<String, String> guide = new LinkedHashMap<>();
        guide.put("kuva_lich.first_stage", "100");
        guide.put("damage.crit_cap", "3.0");
        guide.put("指南.键", "数值");
        sample(r, GuideConfigSyncPacket.class, GuideConfigSyncPacket::decode, List.of(
                new GuideConfigSyncPacket(guide),
                new GuideConfigSyncPacket(new LinkedHashMap<>())));

        sample(r, KuvaFxPacket.class, KuvaFxPacket::decode, List.of(
                new KuvaFxPacket(3, 0, 1.5F, 64.0F, -2.25F, 0, 0),
                new KuvaFxPacket(17, 1235, -0.5F, 80.125F, 3.0F, 7, 255)));

        sample(r, LichStatePacket.class, LichStatePacket::decode, List.of(
                LichStatePacket.EMPTY,
                lich,
                new LichStatePacket(LichState.COOLDOWN, WaitReason.GRACE, "Tyrr Vok", -559038737, -1, 0, 0, 0, 0,
                        120, 1, true)));

        sample(r, LichArchiveRequestPacket.class, LichArchiveRequestPacket::decode,
                List.of(new LichArchiveRequestPacket()));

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
                5, List.of(paper(), sword(), bulky(), new ItemStack(Items.DIRT, 64)), slim,
                "Old Kral", 3,
                List.of(new LichArchivePacket.Ally("Vesk Arru", 2, 4, 0x0BADF00D, 1, "heat", EphemeraType.SURGE.id(),
                                true, false),
                        new LichArchivePacket.Ally("Tyrr Vok", 3, 1, -42, -1, "", "", false, true)),
                3, 1);
        LichArchivePacket.Data bare = new LichArchivePacket.Data(LichStatePacket.EMPTY, "", "", ItemStack.EMPTY, 0, 0,
                LichArchivePacket.Stats.NONE, 100, 100, 0, 0, 0, 0, 100,
                new int[]{-1, -1, -1},
                new LichArchivePacket.Card[]{LichArchivePacket.Card.EMPTY, LichArchivePacket.Card.EMPTY,
                        LichArchivePacket.Card.EMPTY},
                new int[0], 0, List.of(), "", 0);
        sample(r, LichArchivePacket.class, LichArchivePacket::decode, List.of(
                new LichArchivePacket(full),
                new LichArchivePacket(bare)));

        sample(r, KuvaCommPacket.class, KuvaCommPacket::decode, List.of(
                new KuvaCommPacket(CommSpeaker.LOTUS, 0, null,
                        Component.translatable("kuvalich.comm.lotus.golden", "Tenno"), null, 3000),
                new KuvaCommPacket(CommSpeaker.LICH, 3, Component.literal("Vesk Arru"),
                        Component.literal("你逃不掉的。").withStyle(ChatFormatting.RED),
                        new LichLook(0x12345678, 2, (byte) 4, 1234), 4000),
                new KuvaCommPacket(CommSpeaker.ORDIS, 1, Component.literal("Ordis"),
                        Component.translatable("item.minecraft.diamond_sword"), null, 0)));

        sample(r, MercyRequestPacket.class, MercyRequestPacket::decode, List.of(
                new MercyRequestPacket(1234),
                new MercyRequestPacket(0)));

        sample(r, NoticePacket.class, NoticePacket::decode, List.of(
                new NoticePacket(0, 0xFF5555, "message.kuvalich.golden", new Component[0]),
                new NoticePacket(NoticePacket.CHAT, 0x55FFFF, "message.kuvalich.ally.active", new Component[]{
                        Component.literal("Vesk Arru").withStyle(ChatFormatting.RED),
                        Component.translatable("item.minecraft.diamond_sword")})));

        sample(r, RivenCyclePacket.class, RivenCyclePacket::decode, List.of(
                new RivenCyclePacket(5, RivenCyclePacket.ROLL, 1, 0),
                new RivenCyclePacket(5, RivenCyclePacket.PICK, 2, 1),
                new RivenCyclePacket(12, RivenCyclePacket.SWAP, 300, 2)));

        sample(r, RivenCycleStatePacket.class, RivenCycleStatePacket::decode, List.of(
                new RivenCycleStatePacket(5, 3, List.of(paper(), sword()), 2, 3, (byte) 0),
                new RivenCycleStatePacket(12, 300, List.of(), 0, 0, (byte) 2)));

        sample(r, MercyChoicePacket.class, MercyChoicePacket::decode, List.of(
                new MercyChoicePacket(MercyChoicePacket.VANQUISH),
                new MercyChoicePacket(MercyChoicePacket.CONVERT)));

        sample(r, MercyChoiceOpenPacket.class, MercyChoiceOpenPacket::decode, List.of(
                new MercyChoiceOpenPacket(1234, true, 200, "Tyrr Vok"),
                new MercyChoiceOpenPacket(77, false, 0, "")));

        sample(r, AllyCommandPacket.class, AllyCommandPacket::decode, List.of(
                new AllyCommandPacket(AllyCommandPacket.SET_ACTIVE, 2),
                new AllyCommandPacket(AllyCommandPacket.RELEASE, 7)));

        sample(r, EphemeraStatePacket.class, EphemeraStatePacket::decode, List.of(
                new EphemeraStatePacket(42, EphemeraLook.NONE),
                new EphemeraStatePacket(42, new EphemeraLook(EphemeraType.SURGE.id(), "ice", 0xFF4400, 0x112233,
                        EphemeraItem.GRADIENT_RADIAL, 1.5F, -0.25F))));

        sample(r, EphemeraTunePacket.class, EphemeraTunePacket::decode, List.of(
                new EphemeraTunePacket(3, EphemeraTunePacket.SET, 0xFF4400, 0x00AAFF, EphemeraItem.GRADIENT_RADIAL,
                        1.25F, 0.5F),
                EphemeraTunePacket.reset(3)));

        sample(r, MeleeSlamPacket.class, MeleeSlamPacket::decode, List.of(
                new MeleeSlamPacket(1), new MeleeSlamPacket(13), new MeleeSlamPacket(255)));

        sample(r, ElementDebuffPacket.class, ElementDebuffPacket::decode, List.of(
                new ElementDebuffPacket(1234, "heat", 100, 1),
                new ElementDebuffPacket(7, "toxin", 40, 0)));
    }

    // 物品一律用原版的：模组物品的数字 id 看登记顺序，换加载器就变，原版的不变
    private static ItemStack sword() {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.setDamageValue(25);
        KuvaTestKit.enchant(s, Enchantments.SHARPNESS, 3);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Kuva Bramma"));
        return s;
    }

    private static ItemStack paper() {
        ItemStack s = new ItemStack(Items.PAPER, 7);
        KuvaItemData.update(s, tag -> {
            tag.putString("kl_note", "golden");
            tag.putInt("kl_n", 12345);
        });
        return s;
    }

    /** NBT 超过 LichArchivePacket.MAX_STACK_NBT，档案包里会被剥成光物品 */
    private static ItemStack bulky() {
        ItemStack s = new ItemStack(Items.WRITABLE_BOOK);
        KuvaItemData.update(s, t -> t.putString("blob", "k".repeat(3000)));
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

    private static <M> void sample(Run r, Class<M> type, Function<RegistryFriendlyByteBuf, M> decode, List<M> samples) {
        Entry e = entry(type);
        PacketTable.Entry<?> reg = r.regs.get(e.channel()).get(e.index());
        for (int i = 0; i < samples.size(); i++) {
            String head = e.channel() + " " + e.index() + " " + type.getSimpleName() + " 样本" + (i + 1);
            r.out.line(head);
            String bad;
            if (reg == null || reg.type() != type) {
                bad = "包表里序号 " + e.index() + " 不是这个包";
            } else {
                try {
                    byte[] bytes = wire(reg, samples.get(i), e.dir());
                    hex(r.out, bytes);
                    bad = roundTrip(e, reg, bytes, decode);
                } catch (RuntimeException ex) {
                    bad = ex.toString();
                }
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

    private static byte[] wire(PacketTable.Entry<?> reg, Object msg, PacketTable.Direction dir) {
        CustomPacketPayload payload = reg.wrap(msg);
        RegistryFriendlyByteBuf buf = KuvaTestKit.buf(Unpooled.buffer());
        try {
            if (dir == C) {
                ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.encode(buf, new ClientboundCustomPayloadPacket(payload));
            } else {
                ServerboundCustomPayloadPacket.STREAM_CODEC.encode(buf, new ServerboundCustomPayloadPacket(payload));
            }
            byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } finally {
            buf.release();
        }
    }

    /**
     * 照收包那一端的做法解：原版包的编解码器读负载 id、按 id 找 NeoForge 登记的编解码。解出来的必须是本模组的负载、
     * 包类对、字节读完；再用包类自己的 decode 单独解一遍负载、对一下类。字段比对一律靠重编一遍比字节，大多数包没有 equals。
     */
    @Nullable
    private static String roundTrip(Entry e, PacketTable.Entry<?> reg, byte[] bytes,
                                    Function<RegistryFriendlyByteBuf, ?> decode) {
        RegistryFriendlyByteBuf in = KuvaTestKit.buf(Unpooled.wrappedBuffer(bytes));
        CustomPacketPayload back;
        try {
            back = e.dir() == C
                    ? ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.decode(in).payload()
                    : ServerboundCustomPayloadPacket.STREAM_CODEC.decode(in).payload();
            if (in.readableBytes() != 0) {
                return "解完还剩 " + in.readableBytes() + " 字节没读";
            }
        } finally {
            in.release();
        }
        if (!(back instanceof KuvaPayload<?> payload)) {
            return "解出来的负载是 " + back.getClass().getSimpleName() + "（" + back.type().id() + "）";
        }
        if (!payload.type().id().equals(reg.id())) {
            return "负载 id 读回来是 " + payload.type().id();
        }
        Object msg = payload.body();
        if (msg == null || msg.getClass() != e.type()) {
            return "解出来的是 " + (msg == null ? "null" : msg.getClass().getSimpleName());
        }
        String direct = decodeBody(bytes, decode, e.type());
        if (direct != null) {
            return direct;
        }
        byte[] again = wire(reg, msg, e.dir());
        if (!Arrays.equals(bytes, again)) {
            GoldenText diff = new GoldenText("");
            hex(diff, again);
            return "重编出来的字节不同：" + diff.text().replace('\n', ' ').trim();
        }
        return null;
    }

    // 负载前面是 id：一个 VarInt 长度加字符串
    @Nullable
    private static String decodeBody(byte[] bytes, Function<RegistryFriendlyByteBuf, ?> decode, Class<?> type) {
        RegistryFriendlyByteBuf in = KuvaTestKit.buf(Unpooled.wrappedBuffer(bytes));
        try {
            in.readResourceLocation();
            Object msg = decode.apply(in);
            if (msg == null || msg.getClass() != type) {
                return "包类自己的 decode 解出来的是 " + (msg == null ? "null" : msg.getClass().getSimpleName());
            }
            if (in.readableBytes() != 0) {
                return "包类自己的 decode 解完还剩 " + in.readableBytes() + " 字节";
            }
            return null;
        } finally {
            in.release();
        }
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
