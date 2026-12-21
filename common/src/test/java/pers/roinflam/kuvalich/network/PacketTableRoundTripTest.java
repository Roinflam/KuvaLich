package pers.roinflam.kuvalich.network;

import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.comm.CommSpeaker;
import pers.roinflam.kuvalich.comm.LichLook;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraLook;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.WaitReason;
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
import pers.roinflam.kuvalich.platform.PacketTable.Direction;
import pers.roinflam.kuvalich.utils.KuvaItemData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 包表的先后、方向、负载 id 和每个包的往返：样本经表里的编解码（包成 {@link KuvaPayload} 那一层）编一遍、解回来、
 * 再编一遍，两份字节要相同，解码要正好读完。包类大多没有 equals，比重编出来的字节就等于比全部字段。
 */
class PacketTableRoundTripTest {

    private static final Direction C = Direction.TO_CLIENT;
    private static final Direction S = Direction.TO_SERVER;

    /** 先后和方向照 1.20.1 版的包表抄，插错位置、方向写反都在这里拦下 */
    private static final List<Object[]> MAIN_ORDER = List.of(
            new Object[]{DamagePacket.class, C},
            new Object[]{ModuleDiscoveryPacket.class, C},
            new Object[]{CodexGiveItemPacket.class, S},
            new Object[]{WarframeModuleSyncPacket.class, C},
            new Object[]{DecryptionHudPacket.class, C},
            new Object[]{RequiemGateFillPacket.class, S},
            new Object[]{CodexInstallModulePacket.class, S},
            new Object[]{CodexActionResultPacket.class, C},
            new Object[]{GuideConfigSyncPacket.class, C},
            new Object[]{KuvaFxPacket.class, C},
            new Object[]{LichStatePacket.class, C},
            new Object[]{LichArchiveRequestPacket.class, S},
            new Object[]{LichArchivePacket.class, C},
            new Object[]{KuvaCommPacket.class, C},
            new Object[]{MercyRequestPacket.class, S},
            new Object[]{NoticePacket.class, C},
            new Object[]{RivenCyclePacket.class, S},
            new Object[]{RivenCycleStatePacket.class, C},
            new Object[]{MercyChoicePacket.class, S},
            new Object[]{MercyChoiceOpenPacket.class, C},
            new Object[]{AllyCommandPacket.class, S},
            new Object[]{EphemeraStatePacket.class, C},
            new Object[]{EphemeraTunePacket.class, S},
            new Object[]{MeleeSlamPacket.class, S}
    );

    private static RegistryAccess registries;

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    @Test
    void tableOrderAndDirections() {
        List<PacketTable.Entry<?>> main = KuvaPackets.MAIN.entries();
        assertEquals(MAIN_ORDER.size(), main.size(), "主通道包数");
        for (int i = 0; i < main.size(); i++) {
            PacketTable.Entry<?> e = main.get(i);
            assertEquals(i, e.index());
            assertSame(MAIN_ORDER.get(i)[0], e.type(), "主通道序号 " + i);
            assertSame(MAIN_ORDER.get(i)[1], e.direction(), "主通道序号 " + i + " 的方向");
            assertEquals("kuvalich:m" + i, e.id().toString());
            assertEquals(e.id(), e.payloadType().id());
            assertEquals(e.direction() == S, e.handler() != null, "只有往服务端的包带处理函数：" + e.type().getSimpleName());
        }
        List<PacketTable.Entry<?>> element = KuvaPackets.ELEMENT.entries();
        assertEquals(1, element.size());
        assertSame(ElementDebuffPacket.class, element.get(0).type());
        assertSame(C, element.get(0).direction());
        assertEquals("kuvalich:e0", element.get(0).id().toString());

        Set<String> ids = new HashSet<>();
        for (PacketTable table : List.of(KuvaPackets.MAIN, KuvaPackets.ELEMENT)) {
            for (PacketTable.Entry<?> e : table.entries()) {
                assertTrue(ids.add(e.id().toString()), "负载 id 重复：" + e.id());
            }
        }
    }

    @Test
    void everyPacketRoundTrips() {
        Map<Class<?>, List<?>> samples = samples();
        List<String> failures = new ArrayList<>();
        for (PacketTable table : List.of(KuvaPackets.MAIN, KuvaPackets.ELEMENT)) {
            for (PacketTable.Entry<?> e : table.entries()) {
                List<?> list = samples.remove(e.type());
                if (list == null || list.isEmpty()) {
                    failures.add(e.type().getSimpleName() + " 没有样本");
                    continue;
                }
                for (int i = 0; i < list.size(); i++) {
                    String bad = roundTrip(e, list.get(i));
                    if (bad != null) {
                        failures.add(e.type().getSimpleName() + " 样本" + (i + 1) + "：" + bad);
                    }
                }
            }
        }
        for (Class<?> extra : samples.keySet()) {
            failures.add("样本的包不在包表里：" + extra.getSimpleName());
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures));
    }

    private static <T> String roundTrip(PacketTable.Entry<T> e, Object packet) {
        RegistryFriendlyByteBuf first = buffer();
        RegistryFriendlyByteBuf second = buffer();
        try {
            e.codec().encode(first, e.wrap(packet));
            byte[] bytes = ByteBufUtil.getBytes(first);
            KuvaPayload<T> back = e.codec().decode(first);
            if (first.isReadable()) {
                return "解码后还剩 " + first.readableBytes() + " 字节";
            }
            if (back.type() != e.payloadType() || !e.type().isInstance(back.body())) {
                return "解出来的类型不对";
            }
            e.codec().encode(second, back);
            byte[] again = ByteBufUtil.getBytes(second);
            if (!Arrays.equals(bytes, again)) {
                return "重编的字节不同：" + ByteBufUtil.hexDump(bytes) + " / " + ByteBufUtil.hexDump(again);
            }
            return null;
        } catch (RuntimeException ex) {
            return ex.toString();
        } finally {
            first.release();
            second.release();
        }
    }

    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
    }

    // 物品只用原版的、只带内置注册表里有的组件：单测里没有数据包注册表，附魔放不进来
    private static ItemStack sword() {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.setDamageValue(25);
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

    /** 自定义数据超过 LichArchivePacket.MAX_STACK_NBT，档案包里会被剥掉 */
    private static ItemStack bulky() {
        ItemStack s = new ItemStack(Items.WRITABLE_BOOK);
        KuvaItemData.update(s, t -> t.putString("blob", "k".repeat(3000)));
        return s;
    }

    private static Map<Class<?>, List<?>> samples() {
        Map<Class<?>, List<?>> m = new HashMap<>();
        LichStatePacket lich = new LichStatePacket(LichState.PRESENT, WaitReason.NONE, "Vesk Arru", 0x12345678, 3, 5,
                750, 2, 1, 0, 4, false, EphemeraType.SURGE.id());

        m.put(DamagePacket.class, List.of(
                new DamagePacket(42, 123.5F, "§c", "", "", false, DamagePacket.MERGE_GROUP_GENERAL,
                        new Vec3(1.5D, 64.0D, -3.25D)),
                new DamagePacket(DamagePacket.NO_ENTITY, 0.004F, "§b", "🎀", "§9❄", true, "cold",
                        new Vec3(-100.125D, 70.5D, 2000.75D), 3500L)));

        // 解码用的是容量 16 的 HashSet，样本也得是，重编出来的顺序才一样
        m.put(ModuleDiscoveryPacket.class, List.of(
                new ModuleDiscoveryPacket(new HashSet<>(List.of("serration:3", "vitality:0", "point_strike")), true),
                new ModuleDiscoveryPacket(new HashSet<>(), false)));

        m.put(CodexGiveItemPacket.class, List.of(
                new CodexGiveItemPacket("serration", true, 0),
                new CodexGiveItemPacket("vitality", false, 3)));

        ItemStack[] noMods = new ItemStack[8];
        Arrays.fill(noMods, ItemStack.EMPTY);
        ItemStack[] mods = noMods.clone();
        mods[0] = paper();
        mods[3] = sword();
        mods[7] = new ItemStack(Items.DIRT, 64);
        m.put(WarframeModuleSyncPacket.class, List.of(
                new WarframeModuleSyncPacket(noMods, new int[0], new int[0], ItemStack.EMPTY),
                new WarframeModuleSyncPacket(mods, new int[]{3, 0, 7}, new int[]{1, 2}, sword())));

        m.put(DecryptionHudPacket.class, List.of(
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_PROGRESS, 1, 37, 100, 5),
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_REVEAL, 2, 0, 150, 12, 4, new int[]{3, 7, -1}, "", null),
                new DecryptionHudPacket(DecryptionHudPacket.EVENT_COMPLETE, 0, 0, 100, 0, -1, new int[]{3, 7, 11},
                        "Vesk Arru", new int[]{2, 0, -1})));

        m.put(RequiemGateFillPacket.class, List.of(new RequiemGateFillPacket()));

        m.put(CodexInstallModulePacket.class, List.of(
                new CodexInstallModulePacket("serration", true, 2),
                new CodexInstallModulePacket("streamline", false, 1)));

        m.put(CodexActionResultPacket.class, List.of(
                new CodexActionResultPacket("serration:2", CodexActionResultPacket.INSTALLED),
                new CodexActionResultPacket("point_strike:3", CodexActionResultPacket.TAKEN)));

        Map<String, String> guide = new LinkedHashMap<>();
        guide.put("kuva_lich.first_stage", "100");
        guide.put("指南.键", "数值");
        m.put(GuideConfigSyncPacket.class, List.of(
                new GuideConfigSyncPacket(guide),
                new GuideConfigSyncPacket(new LinkedHashMap<>())));

        m.put(KuvaFxPacket.class, List.of(
                new KuvaFxPacket(3, 0, 1.5F, 64.0F, -2.25F, 0, 0),
                new KuvaFxPacket(17, 1235, -0.5F, 80.125F, 3.0F, 7, 255)));

        m.put(LichStatePacket.class, List.of(
                LichStatePacket.EMPTY,
                lich,
                new LichStatePacket(LichState.COOLDOWN, WaitReason.GRACE, "Tyrr Vok", -559038737, -1, 0, 0, 0, 0,
                        120, 1, true)));

        m.put(LichArchiveRequestPacket.class, List.of(new LichArchiveRequestPacket()));

        // 第 2 件标过精简、第 3 件自定义数据超过上限会被剥掉，两条精简路径都走到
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
        m.put(LichArchivePacket.class, List.of(new LichArchivePacket(full), new LichArchivePacket(bare)));

        m.put(KuvaCommPacket.class, List.of(
                new KuvaCommPacket(CommSpeaker.LOTUS, 0, null,
                        Component.translatable("kuvalich.comm.lotus.golden", "Tenno"), null, 3000),
                new KuvaCommPacket(CommSpeaker.LICH, 3, Component.literal("Vesk Arru"),
                        Component.literal("你逃不掉的。").withStyle(ChatFormatting.RED),
                        new LichLook(0x12345678, 2, (byte) 4, 1234), 4000)));

        m.put(MercyRequestPacket.class, List.of(new MercyRequestPacket(1234), new MercyRequestPacket(0)));

        m.put(NoticePacket.class, List.of(
                new NoticePacket(0, 0xFF5555, "message.kuvalich.golden", new Component[0]),
                new NoticePacket(NoticePacket.CHAT, 0x55FFFF, "message.kuvalich.ally.active", new Component[]{
                        Component.literal("Vesk Arru").withStyle(ChatFormatting.RED),
                        Component.translatable("item.minecraft.diamond_sword")})));

        m.put(RivenCyclePacket.class, List.of(
                new RivenCyclePacket(5, RivenCyclePacket.ROLL, 1, 0),
                new RivenCyclePacket(12, RivenCyclePacket.SWAP, 300, 2)));

        m.put(RivenCycleStatePacket.class, List.of(
                new RivenCycleStatePacket(5, 3, List.of(paper(), sword()), 2, 3, (byte) 0),
                new RivenCycleStatePacket(12, 300, List.of(), 0, 0, (byte) 2)));

        m.put(MercyChoicePacket.class, List.of(
                new MercyChoicePacket(MercyChoicePacket.VANQUISH),
                new MercyChoicePacket(MercyChoicePacket.CONVERT)));

        m.put(MercyChoiceOpenPacket.class, List.of(
                new MercyChoiceOpenPacket(1234, true, 200, "Tyrr Vok"),
                new MercyChoiceOpenPacket(77, false, 0, "")));

        m.put(AllyCommandPacket.class, List.of(
                new AllyCommandPacket(AllyCommandPacket.SET_ACTIVE, 2),
                new AllyCommandPacket(AllyCommandPacket.RELEASE, 7)));

        m.put(EphemeraStatePacket.class, List.of(
                new EphemeraStatePacket(42, EphemeraLook.NONE),
                new EphemeraStatePacket(42, new EphemeraLook(EphemeraType.SURGE.id(), "ice", 0xFF4400, 0x112233,
                        EphemeraItem.GRADIENT_RADIAL, 1.5F, -0.25F))));

        m.put(EphemeraTunePacket.class, List.of(
                new EphemeraTunePacket(3, EphemeraTunePacket.SET, 0xFF4400, 0x00AAFF, EphemeraItem.GRADIENT_RADIAL,
                        1.25F, 0.5F),
                EphemeraTunePacket.reset(3)));

        m.put(MeleeSlamPacket.class, List.of(
                new MeleeSlamPacket(1), new MeleeSlamPacket(13), new MeleeSlamPacket(255)));

        m.put(ElementDebuffPacket.class, List.of(
                new ElementDebuffPacket(1234, "heat", 100, 1),
                new ElementDebuffPacket(7, "toxin", 40, 0)));
        return m;
    }
}
