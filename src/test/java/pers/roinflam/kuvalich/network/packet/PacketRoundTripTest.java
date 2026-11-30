package pers.roinflam.kuvalich.network.packet;

import io.netty.buffer.Unpooled;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.comm.CommSpeaker;
import pers.roinflam.kuvalich.comm.LichLook;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraLook;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.WaitReason;
import pers.roinflam.kuvalich.utils.KuvaItemData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 每个包写出去再读回来：读完不剩字节、读回的再写一遍字节完全相同，另外逐个核几样关键字段。
 * 样本照 1.20.1 包格式对拍用的那一套，物品换成 1.12.2 的写法。
 */
class PacketRoundTripTest {

    // 1.12.2 客户端发服务端的自定义负载最多 32767 字节，FML 的判别号和包序号各占 1 个
    static final int SERVERBOUND_BODY_LIMIT = 32767 - 2;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static FriendlyByteBuf buf() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    private static byte[] bytes(FriendlyByteBuf b) {
        byte[] out = new byte[b.readableBytes()];
        b.getBytes(b.readerIndex(), out);
        return out;
    }

    private static <T> byte[] encode(T msg, BiConsumer<T, FriendlyByteBuf> enc) {
        FriendlyByteBuf b = buf();
        enc.accept(msg, b);
        return bytes(b);
    }

    private static <T> T roundTrip(T msg, BiConsumer<T, FriendlyByteBuf> enc, Function<FriendlyByteBuf, T> dec) {
        FriendlyByteBuf b = buf();
        enc.accept(msg, b);
        byte[] first = bytes(b);
        T back = dec.apply(b);
        assertEquals(0, b.readableBytes(), msg.getClass().getSimpleName() + " 读完还剩字节");
        assertArrayEquals(first, encode(back, enc), msg.getClass().getSimpleName() + " 读回后再写字节不同");
        return back;
    }

    private static ItemStack sword() {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.setItemDamage(25);
        s.addEnchantment(Enchantments.SHARPNESS, 3);
        s.setStackDisplayName("Kuva Bramma");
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

    private static ItemStack bulky() {
        ItemStack s = new ItemStack(Items.WRITABLE_BOOK);
        char[] k = new char[3000];
        Arrays.fill(k, 'k');
        KuvaItemData.update(s, t -> t.setString("blob", new String(k)));
        return s;
    }

    private static String repeat(String s, int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) {
            b.append(s);
        }
        return b.toString();
    }

    // ---------------- 服务端 → 客户端 ----------------

    @Test
    void damage() {
        DamagePacket a = roundTrip(new DamagePacket(42, 123.5F, "§c", "", "", false, DamagePacket.MERGE_GROUP_GENERAL,
                new Vec3d(1.5D, 64.0D, -3.25D)), DamagePacket::encode, DamagePacket::decode);
        assertEquals(42, a.entityId());
        assertEquals(123.5F, a.amount());
        assertEquals("§c", a.colorCode());
        assertEquals(DamagePacket.DEFAULT_DISPLAY_DURATION, a.displayDuration());
        DamagePacket b = roundTrip(new DamagePacket(DamagePacket.NO_ENTITY, 0.004F, "§b", "🎀", "§9❄", true, "cold",
                new Vec3d(-100.125D, 70.5D, 2000.75D), 3500L), DamagePacket::encode, DamagePacket::decode);
        assertEquals(DamagePacket.NO_ENTITY, b.entityId());
        assertEquals("🎀", b.prefix());
        assertEquals("§9❄", b.suffix());
        assertTrue(b.hitShield());
        assertEquals("cold", b.mergeGroup());
        assertEquals(3500L, b.displayDuration());
    }

    @Test
    void moduleDiscovery() {
        roundTrip(new ModuleDiscoveryPacket(new HashSet<>(Arrays.asList("serration:3", "vitality:0", "point_strike")), true),
                ModuleDiscoveryPacket::encode, ModuleDiscoveryPacket::decode);
        roundTrip(new ModuleDiscoveryPacket(new HashSet<>(Collections.singletonList("streamline:1")), false),
                ModuleDiscoveryPacket::encode, ModuleDiscoveryPacket::decode);
        roundTrip(new ModuleDiscoveryPacket(new HashSet<>(), true), ModuleDiscoveryPacket::encode, ModuleDiscoveryPacket::decode);
    }

    @Test
    void warframeModuleSync() {
        ItemStack[] none = new ItemStack[8];
        Arrays.fill(none, ItemStack.EMPTY);
        roundTrip(new WarframeModuleSyncPacket(none, new int[0], new int[0], ItemStack.EMPTY),
                WarframeModuleSyncPacket::encode, WarframeModuleSyncPacket::decode);
        ItemStack[] mods = none.clone();
        mods[0] = paper();
        mods[3] = sword();
        mods[7] = new ItemStack(Items.DIAMOND, 64);
        WarframeModuleSyncPacket back = roundTrip(new WarframeModuleSyncPacket(mods, new int[]{3, 0, 7}, new int[]{1, 2}, sword()),
                WarframeModuleSyncPacket::encode, WarframeModuleSyncPacket::decode);
        assertTrue(ItemStack.areItemStacksEqual(sword(), back.modules()[3]));
        assertTrue(ItemStack.areItemStacksEqual(paper(), back.modules()[0]));
        assertEquals(64, back.modules()[7].getCount());
        assertTrue(back.modules()[1].isEmpty());
        assertTrue(ItemStack.areItemStacksEqual(sword(), back.ephemera()));
    }

    @Test
    void decryptionHud() {
        roundTrip(new DecryptionHudPacket(DecryptionHudPacket.EVENT_PROGRESS, 1, 37, 100, 5),
                DecryptionHudPacket::encode, DecryptionHudPacket::decode);
        roundTrip(new DecryptionHudPacket(DecryptionHudPacket.EVENT_REVEAL, 2, 0, 150, 12, 4, new int[]{3, 7, -1}, "", null),
                DecryptionHudPacket::encode, DecryptionHudPacket::decode);
        DecryptionHudPacket c = roundTrip(new DecryptionHudPacket(DecryptionHudPacket.EVENT_COMPLETE, 0, 0, 100, 0, -1,
                new int[]{3, 7, 11}, "Vesk Arru", new int[]{2, 0, -1}), DecryptionHudPacket::encode, DecryptionHudPacket::decode);
        assertEquals(DecryptionHudPacket.EVENT_COMPLETE, c.eventType());
        assertArrayEquals(new int[]{3, 7, 11}, c.riddles());
        assertEquals("Vesk Arru", c.lichName());
        assertArrayEquals(new int[]{2, 0, -1}, c.usesAfter());
    }

    @Test
    void codexActionResult() {
        CodexActionResultPacket a = roundTrip(new CodexActionResultPacket("serration:2", CodexActionResultPacket.INSTALLED),
                CodexActionResultPacket::encode, CodexActionResultPacket::decode);
        assertEquals("serration:2", a.discoveryKey());
        assertEquals(CodexActionResultPacket.INSTALLED, a.result());
        roundTrip(new CodexActionResultPacket("vitality:0", CodexActionResultPacket.REJECTED),
                CodexActionResultPacket::encode, CodexActionResultPacket::decode);
        roundTrip(new CodexActionResultPacket("point_strike:3", CodexActionResultPacket.TAKEN),
                CodexActionResultPacket::encode, CodexActionResultPacket::decode);
    }

    @Test
    void guideConfigSync() {
        Map<String, String> guide = new LinkedHashMap<>();
        guide.put("kuva_lich.first_stage", "100");
        guide.put("damage.crit_cap", "3.0");
        guide.put("指南.键", "数值");
        GuideConfigSyncPacket a = roundTrip(new GuideConfigSyncPacket(guide, true),
                GuideConfigSyncPacket::encode, GuideConfigSyncPacket::decode);
        assertEquals(guide, a.values());
        assertTrue(a.legacyWorld());
        GuideConfigSyncPacket b = roundTrip(new GuideConfigSyncPacket(new LinkedHashMap<>()),
                GuideConfigSyncPacket::encode, GuideConfigSyncPacket::decode);
        assertTrue(b.values().isEmpty());
        assertFalse(b.legacyWorld());
        // 旧档世界标记是末尾那一个字节
        byte[] on = encode(new GuideConfigSyncPacket(guide, true), GuideConfigSyncPacket::encode);
        byte[] off = encode(new GuideConfigSyncPacket(guide, false), GuideConfigSyncPacket::encode);
        assertEquals(1, on[on.length - 1]);
        assertEquals(0, off[off.length - 1]);
        assertArrayEquals(Arrays.copyOf(on, on.length - 1), Arrays.copyOf(off, off.length - 1));
    }

    @Test
    void kuvaFx() {
        KuvaFxPacket a = roundTrip(new KuvaFxPacket(3, 0, 1.5F, 64.0F, -2.25F, 0, 0), KuvaFxPacket::encode, KuvaFxPacket::decode);
        assertEquals(3, a.fx);
        assertEquals(-2.25F, a.z);
        KuvaFxPacket b = roundTrip(new KuvaFxPacket(17, 1235, -0.5F, 80.125F, 3.0F, 7, 255), KuvaFxPacket::encode, KuvaFxPacket::decode);
        assertEquals(1235, b.entity);
        assertEquals(255, b.b);
    }

    private static LichStatePacket lich() {
        return new LichStatePacket(LichState.PRESENT, WaitReason.NONE, "Vesk Arru", 0x12345678, 3, 5,
                750, 2, 1, 0, 4, false, EphemeraType.SURGE.id());
    }

    @Test
    void lichState() {
        roundTrip(LichStatePacket.EMPTY, LichStatePacket::encode, LichStatePacket::decode);
        LichStatePacket a = roundTrip(lich(), LichStatePacket::encode, LichStatePacket::decode);
        assertEquals(LichState.PRESENT, a.state);
        assertEquals("Vesk Arru", a.name);
        assertEquals(0x12345678, a.seed);
        assertEquals(EphemeraType.SURGE.id(), a.ephemera);
        LichStatePacket b = roundTrip(new LichStatePacket(LichState.COOLDOWN, WaitReason.GRACE, "Tyrr Vok", -559038737, -1, 0, 0, 0, 0,
                120, 1, true), LichStatePacket::encode, LichStatePacket::decode);
        assertEquals(WaitReason.GRACE, b.waitReason);
        assertEquals(120, b.cooldownSec);
        assertTrue(b.paused);
    }

    @Test
    void lichArchive() {
        BitSet slim = new BitSet();
        slim.set(1);
        LichArchivePacket.Data full = new LichArchivePacket.Data(lich(), "minecraft:plains", "minecraft:overworld",
                sword(), 30, 40,
                new LichArchivePacket.Stats(new int[]{120, 80, 100, 150}, 25, 3, 400, 2500, 125, 35, 0b1011, 10, 5),
                115, 85, 0b101, 6, 2, 37, 150,
                new int[]{3, 7, -1},
                new LichArchivePacket.Card[]{new LichArchivePacket.Card(3, 1, 3), LichArchivePacket.Card.EMPTY,
                        new LichArchivePacket.Card(7, 0, 3)},
                new int[]{0x01020304, -1, 7},
                5, Arrays.asList(paper(), sword(), bulky(), new ItemStack(Items.DIAMOND, 64)), slim,
                "Old Kral", 3,
                Arrays.asList(new LichArchivePacket.Ally("Vesk Arru", 2, 4, 0x0BADF00D, 1, "heat", EphemeraType.SURGE.id(),
                                true, false),
                        new LichArchivePacket.Ally("Tyrr Vok", 3, 1, -42, -1, "", "", false, true)),
                3, 1);
        LichArchivePacket.Data d = roundTrip(new LichArchivePacket(full), LichArchivePacket::encode, LichArchivePacket::decode).data();
        assertEquals("minecraft:plains", d.birthBiome());
        assertEquals(4, d.confiscated().size());
        // 第 2 件本来就标了精简，第 3 件 NBT 超上限被剥掉
        assertTrue(d.confiscatedSlim().get(1));
        assertTrue(d.confiscatedSlim().get(2));
        assertFalse(d.confiscatedSlim().get(0));
        assertTrue(ItemStack.areItemStacksEqual(paper(), d.confiscated().get(0)));
        assertFalse(d.confiscated().get(2).hasTagCompound());
        assertEquals(64, d.confiscated().get(3).getCount());
        assertEquals(2, d.roster().size());
        assertEquals("Tyrr Vok", d.roster().get(1).name());
        assertTrue(d.roster().get(1).present());
        assertEquals(3, d.rosterCap());
        assertEquals(1, d.inboxCount());

        LichArchivePacket.Data bare = new LichArchivePacket.Data(LichStatePacket.EMPTY, "", "", ItemStack.EMPTY, 0, 0,
                LichArchivePacket.Stats.NONE, 100, 100, 0, 0, 0, 0, 100,
                new int[]{-1, -1, -1},
                new LichArchivePacket.Card[]{LichArchivePacket.Card.EMPTY, LichArchivePacket.Card.EMPTY,
                        LichArchivePacket.Card.EMPTY},
                new int[0], 0, Collections.emptyList(), "", 0);
        LichArchivePacket.Data e = roundTrip(new LichArchivePacket(bare), LichArchivePacket::encode, LichArchivePacket::decode).data();
        assertTrue(e.confiscated().isEmpty());
        assertTrue(e.roster().isEmpty());
    }

    @Test
    void lichArchiveConfiscatedBudget() {
        // 1024 件带 2 KB 以内 NBT 的物品：超出字节预算的那些去掉 NBT，件数一件不少
        List<ItemStack> many = new ArrayList<>();
        char[] k = new char[1900];
        Arrays.fill(k, 'x');
        String blob = new String(k);
        for (int i = 0; i < LichArchivePacket.MAX_CONFISCATED; i++) {
            ItemStack s = new ItemStack(Items.PAPER);
            KuvaItemData.update(s, t -> t.setString("b", blob));
            many.add(s);
        }
        LichArchivePacket.Data data = new LichArchivePacket.Data(LichStatePacket.EMPTY, "", "", ItemStack.EMPTY, 0, 0,
                LichArchivePacket.Stats.NONE, 100, 100, 0, 0, 0, 0, 100,
                new int[]{-1, -1, -1},
                new LichArchivePacket.Card[]{LichArchivePacket.Card.EMPTY, LichArchivePacket.Card.EMPTY,
                        LichArchivePacket.Card.EMPTY},
                new int[0], many.size(), many, "", 0);
        LichArchivePacket.Data back = roundTrip(new LichArchivePacket(data), LichArchivePacket::encode, LichArchivePacket::decode).data();
        assertEquals(LichArchivePacket.MAX_CONFISCATED, back.confiscated().size());
        assertTrue(back.confiscated().get(0).hasTagCompound());
        assertFalse(back.confiscated().get(back.confiscated().size() - 1).hasTagCompound());
        assertTrue(back.confiscatedSlim().get(back.confiscated().size() - 1));
    }

    @Test
    void kuvaComm() {
        roundTrip(new KuvaCommPacket(CommSpeaker.LOTUS, 0, null,
                Component.translatable("kuvalich.comm.lotus.golden", "Tenno"), null, 3000), KuvaCommPacket::encode, KuvaCommPacket::decode);
        KuvaCommPacket b = roundTrip(new KuvaCommPacket(CommSpeaker.LICH, 3, Component.literal("Vesk Arru"),
                Component.literal("你逃不掉的。").withStyle(TextFormatting.RED),
                new LichLook(0x12345678, 2, (byte) 4, 1234), 4000), KuvaCommPacket::encode, KuvaCommPacket::decode);
        assertEquals(CommSpeaker.LICH, b.speaker);
        assertEquals(3, b.flags);
        assertEquals(new LichLook(0x12345678, 2, (byte) 4, 1234), b.look);
        assertEquals(4000, b.holdMs);
        assertEquals("你逃不掉的。", b.line.getString());
        roundTrip(new KuvaCommPacket(CommSpeaker.ORDIS, 1, Component.literal("Ordis"),
                Component.translatable("item.minecraft.diamond_sword"), null, 0), KuvaCommPacket::encode, KuvaCommPacket::decode);
    }

    @Test
    void notice() {
        roundTrip(new NoticePacket(0, 0xFF5555, "message.kuvalich.golden", new Component[0]),
                NoticePacket::encode, NoticePacket::decode);
        NoticePacket b = roundTrip(new NoticePacket(NoticePacket.CHAT, 0x55FFFF, "message.kuvalich.ally.active", new Component[]{
                Component.literal("Vesk Arru").withStyle(TextFormatting.RED),
                Component.translatable("item.minecraft.diamond_sword")}), NoticePacket::encode, NoticePacket::decode);
        assertEquals(NoticePacket.CHAT, b.flags);
        assertEquals(0x55FFFF, b.rgb);
        assertEquals("message.kuvalich.ally.active", b.key);
        assertEquals(2, b.args.length);
    }

    @Test
    void rivenCycleState() {
        RivenCycleStatePacket a = roundTrip(new RivenCycleStatePacket(5, 3, Arrays.asList(paper(), sword()), 2, 3, (byte) 0),
                RivenCycleStatePacket::encode, RivenCycleStatePacket::decode);
        assertEquals(5, a.containerId());
        assertEquals(3, a.serial());
        assertEquals(2, a.candidates().size());
        assertTrue(ItemStack.areItemStacksEqual(sword(), a.candidates().get(1)));
        RivenCycleStatePacket b = roundTrip(new RivenCycleStatePacket(12, 300, Collections.emptyList(), 0, 0, (byte) 2),
                RivenCycleStatePacket::encode, RivenCycleStatePacket::decode);
        assertEquals((byte) 2, b.reason());
    }

    @Test
    void mercyChoiceOpen() {
        MercyChoiceOpenPacket a = roundTrip(new MercyChoiceOpenPacket(1234, true, 200, "Tyrr Vok"),
                MercyChoiceOpenPacket::encode, MercyChoiceOpenPacket::decode);
        assertEquals(1234, a.entityId);
        assertTrue(a.allowConvert);
        assertEquals(200, a.remainingTicks);
        assertEquals("Tyrr Vok", a.releaseName);
        roundTrip(new MercyChoiceOpenPacket(77, false, 0, ""), MercyChoiceOpenPacket::encode, MercyChoiceOpenPacket::decode);
    }

    @Test
    void ephemeraState() {
        EphemeraStatePacket a = roundTrip(new EphemeraStatePacket(42, EphemeraLook.NONE),
                EphemeraStatePacket::encode, EphemeraStatePacket::decode);
        assertEquals(EphemeraLook.NONE, a.look);
        EphemeraLook look = new EphemeraLook(EphemeraType.SURGE.id(), "ice", 0xFF4400, 0x112233,
                EphemeraItem.GRADIENT_RADIAL, 1.5F, -0.25F);
        EphemeraStatePacket b = roundTrip(new EphemeraStatePacket(42, look), EphemeraStatePacket::encode, EphemeraStatePacket::decode);
        assertEquals(42, b.entityId);
        assertEquals(look, b.look);
    }

    @Test
    void elementDebuff() {
        ElementDebuffPacket a = roundTrip(new ElementDebuffPacket(1234, "heat", 100, 1),
                ElementDebuffPacket::encode, ElementDebuffPacket::decode);
        assertEquals(1234, a.entityId());
        assertEquals("heat", a.element());
        assertEquals(100, a.durationTicks());
        assertEquals(1, a.amplifier());
        roundTrip(new ElementDebuffPacket(7, "toxin", 40, 0), ElementDebuffPacket::encode, ElementDebuffPacket::decode);
    }

    // ---------------- 客户端 → 服务端 ----------------

    @Test
    void codexGiveItem() {
        roundTrip(new CodexGiveItemPacket("serration", true, 0), CodexGiveItemPacket::encode, CodexGiveItemPacket::decode);
        roundTrip(new CodexGiveItemPacket("vitality", false, 3), CodexGiveItemPacket::encode, CodexGiveItemPacket::decode);
    }

    @Test
    void requiemGateFill() {
        assertEquals(0, encode(new RequiemGateFillPacket(), RequiemGateFillPacket::encode).length);
        roundTrip(new RequiemGateFillPacket(), RequiemGateFillPacket::encode, RequiemGateFillPacket::decode);
    }

    @Test
    void codexInstallModule() {
        roundTrip(new CodexInstallModulePacket("serration", true, 2), CodexInstallModulePacket::encode, CodexInstallModulePacket::decode);
        roundTrip(new CodexInstallModulePacket("streamline", false, 1), CodexInstallModulePacket::encode, CodexInstallModulePacket::decode);
    }

    @Test
    void lichArchiveRequest() {
        roundTrip(new LichArchiveRequestPacket(), LichArchiveRequestPacket::encode, LichArchiveRequestPacket::decode);
    }

    @Test
    void mercyRequest() {
        roundTrip(new MercyRequestPacket(1234), MercyRequestPacket::encode, MercyRequestPacket::decode);
        roundTrip(new MercyRequestPacket(0), MercyRequestPacket::encode, MercyRequestPacket::decode);
    }

    @Test
    void rivenCycle() {
        roundTrip(new RivenCyclePacket(5, RivenCyclePacket.ROLL, 1, 0), RivenCyclePacket::encode, RivenCyclePacket::decode);
        roundTrip(new RivenCyclePacket(5, RivenCyclePacket.PICK, 2, 1), RivenCyclePacket::encode, RivenCyclePacket::decode);
        roundTrip(new RivenCyclePacket(12, RivenCyclePacket.SWAP, 300, 2), RivenCyclePacket::encode, RivenCyclePacket::decode);
    }

    @Test
    void mercyChoice() {
        roundTrip(new MercyChoicePacket(MercyChoicePacket.VANQUISH), MercyChoicePacket::encode, MercyChoicePacket::decode);
        roundTrip(new MercyChoicePacket(MercyChoicePacket.CONVERT), MercyChoicePacket::encode, MercyChoicePacket::decode);
    }

    @Test
    void allyCommand() {
        roundTrip(new AllyCommandPacket(AllyCommandPacket.SET_ACTIVE, 2), AllyCommandPacket::encode, AllyCommandPacket::decode);
        roundTrip(new AllyCommandPacket(AllyCommandPacket.RELEASE, 7), AllyCommandPacket::encode, AllyCommandPacket::decode);
    }

    @Test
    void ephemeraTune() {
        EphemeraTunePacket a = roundTrip(new EphemeraTunePacket(3, EphemeraTunePacket.SET, 0xFF4400, 0x00AAFF,
                EphemeraItem.GRADIENT_RADIAL, 1.25F, 0.5F), EphemeraTunePacket::encode, EphemeraTunePacket::decode);
        assertEquals(3, a.containerId);
        roundTrip(EphemeraTunePacket.reset(3), EphemeraTunePacket::encode, EphemeraTunePacket::decode);
    }

    /**
     * 客户端发出的包逐个按能填的最大值量：都远小于 1.12.2 的 32767 字节上限，不用拆。
     * 两个图鉴包的 type 服务端只认 256 个字符以内，按 256 个三字节字符算。
     */
    @Test
    void serverboundUpperBounds() {
        String type = repeat("赤", 256);
        int[] sizes = {
                encode(new CodexGiveItemPacket(type, true, 3), CodexGiveItemPacket::encode).length,
                encode(new CodexInstallModulePacket(type, true, 3), CodexInstallModulePacket::encode).length,
                encode(new RequiemGateFillPacket(), RequiemGateFillPacket::encode).length,
                encode(new LichArchiveRequestPacket(), LichArchiveRequestPacket::encode).length,
                encode(new MercyRequestPacket(Integer.MIN_VALUE), MercyRequestPacket::encode).length,
                encode(new RivenCyclePacket(Integer.MIN_VALUE, RivenCyclePacket.SWAP, Integer.MIN_VALUE, Integer.MIN_VALUE),
                        RivenCyclePacket::encode).length,
                encode(new MercyChoicePacket(MercyChoicePacket.CONVERT), MercyChoicePacket::encode).length,
                encode(new AllyCommandPacket(AllyCommandPacket.RELEASE, Integer.MAX_VALUE), AllyCommandPacket::encode).length,
                encode(new EphemeraTunePacket(Integer.MIN_VALUE, EphemeraTunePacket.SET, -1, -1, EphemeraItem.GRADIENT_FLOW,
                        Float.MAX_VALUE, Float.MAX_VALUE), EphemeraTunePacket::encode).length,
        };
        int[] expected = {775, 775, 0, 0, 5, 16, 1, 6, 23};
        assertArrayEquals(expected, sizes);
        for (int s : sizes) {
            assertTrue(s <= SERVERBOUND_BODY_LIMIT);
        }
    }

    /** 服务端读 type 只认 256 个字符：多一个就读不出来，和 1.20.1 一样 */
    @Test
    void codexTypeOverLimitRejectedByServer() {
        byte[] b = encode(new CodexGiveItemPacket(repeat("a", 257), true, 0), CodexGiveItemPacket::encode);
        FriendlyByteBuf in = new FriendlyByteBuf(Unpooled.wrappedBuffer(b));
        boolean threw = false;
        try {
            CodexGiveItemPacket.decode(in);
        } catch (RuntimeException e) {
            threw = true;
        }
        assertTrue(threw);
    }
}
