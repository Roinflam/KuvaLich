package pers.roinflam.kuvalich.data;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.utils.KuvaStackIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerDataIOTest {

    private static HolderLookup.Provider regs;

    private static final String GHOST = "{id:\"kuvalich:not_registered\",Count:1b,tag:{ModuleLevel:2}}";
    private static final String STONE = "{id:\"minecraft:stone\",Count:3b,tag:{k:1b}}";

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        regs = VanillaRegistries.createLookup();
    }

    private static CompoundTag snbt(String s) throws Exception {
        return TagParser.parseTag(s);
    }

    private static CompoundTag oldCard() throws Exception {
        return snbt("{oneCard:" + GHOST + ",twoCard:" + STONE + ",threeCard:{id:\"minecraft:air\",Count:0b},"
                + "kuvaLevel:4,confiscatedItems:[" + STONE + "," + GHOST + "]}");
    }

    private static CompoundTag oldModules() throws Exception {
        return snbt("{one:" + STONE + ",two:" + GHOST + ",ephemera:{id:\"minecraft:air\",Count:0b}}");
    }

    private static CompoundTag oldLedger() throws Exception {
        return snbt("{inbox:[" + GHOST + "," + STONE + "],allies:[]}");
    }

    private static ListTag inbox(PlayerDataIO.Parts parts) {
        return parts.persisted().getCompound("kuvalich").getList("inbox", Tag.TAG_COMPOUND);
    }

    private static void assertLegacyFrom(ListTag legacy, String... froms) {
        assertEquals(froms.length, legacy.size(), "legacy：" + legacy);
        for (int i = 0; i < froms.length; i++) {
            CompoundTag e = legacy.getCompound(i);
            assertEquals(froms[i], e.getString("from"));
            assertEquals(KuvaStackIO.LEGACY_DATA_VERSION, e.getInt("dv"));
            assertTrue(KuvaStackIO.load(e.getCompound("tag"), regs).unreadable());
        }
    }

    @Test
    void forgeSourceImportsOnlyOwnKeys() throws Exception {
        CompoundTag player = new CompoundTag();
        CompoundTag caps = new CompoundTag();
        caps.put("kuvalich:requiem_card", oldCard());
        caps.put("kuvalich:warframe_modules", oldModules());
        caps.put("curios:inventory", snbt("{x:1b}"));
        player.put("ForgeCaps", caps);
        CompoundTag persisted = new CompoundTag();
        persisted.put("kuvalich", oldLedger());
        persisted.putBoolean("kuvalich:guidebook_v2_given", true);
        persisted.putInt("othermod", 7);
        CompoundTag forgeData = new CompoundTag();
        forgeData.put("PlayerPersisted", persisted);
        player.put("ForgeData", forgeData);

        PlayerDataIO.Parts parts = PlayerDataIO.read(player, regs, "t");
        assertNotNull(parts.card());
        assertNotNull(parts.modules());
        assertEquals(4, parts.card().getInt("kuvaLevel"));
        assertTrue(parts.persisted().getBoolean("kuvalich:guidebook_v2_given"), "指南标记要搬过来");
        assertFalse(parts.persisted().contains("othermod"), "别的模组的键不搬");
        assertNull(parts.legacyRaw());

        // 固定格子里读不出的挪进 legacy、格子空出来；读得出的留在原位
        assertLegacyFrom(parts.legacy(), "card[0]", "confiscated[1]", "modules[1]");
        assertTrue(parts.card().getCompound("oneCard").isEmpty());
        assertEquals("minecraft:stone", parts.card().getCompound("twoCard").getString("id"));
        assertEquals(1, parts.card().getList("confiscatedItems", Tag.TAG_COMPOUND).size());
        assertTrue(parts.modules().getCompound("two").isEmpty());
        // 收件箱里读不出的照旧原样留在原位
        assertEquals(2, inbox(parts).size());
        assertEquals(snbt(GHOST), inbox(parts).getCompound(0));
    }

    @Test
    void fabric1201SourceHarvests() throws Exception {
        CompoundTag root = new CompoundTag();
        root.put("requiem_card", oldCard());
        root.put("warframe_modules", oldModules());
        root.put("persisted", snbt("{kuvalich:{inbox:[]},\"kuvalich:guidebook_v2_given\":1b}"));
        CompoundTag player = new CompoundTag();
        player.put("KuvaLich", root);

        PlayerDataIO.Parts parts = PlayerDataIO.read(player, regs, "t");
        assertLegacyFrom(parts.legacy(), "card[0]", "confiscated[1]", "modules[1]");
        assertTrue(parts.persisted().getBoolean("kuvalich:guidebook_v2_given"));
    }

    @Test
    void currentSourceReadsAsIs() throws Exception {
        CompoundTag root = PlayerDataIO.write(oldCard(), oldModules(), null, new ListTag(), null);
        assertEquals(KuvaStackIO.currentDataVersion(), root.getInt("DataVersion"));
        assertFalse(root.contains("persisted"));
        CompoundTag player = new CompoundTag();
        player.put("KuvaLich", root);

        PlayerDataIO.Parts parts = PlayerDataIO.read(player, regs, "t");
        // 1.21.1 自己写的档不再往 legacy 挪，读不出的照旧锁在原格
        assertTrue(parts.legacy().isEmpty());
        assertEquals(snbt(GHOST), parts.card().getCompound("oneCard"));
        assertNull(parts.persisted());
    }

    @Test
    void newPlayer() {
        PlayerDataIO.Parts parts = PlayerDataIO.read(new CompoundTag(), regs, "t");
        assertNull(parts.card());
        assertNull(parts.modules());
        assertNull(parts.persisted());
        assertNull(parts.legacyRaw());
        assertNull(parts.source());
        assertTrue(parts.legacy().isEmpty());

        CompoundTag otherModOnly = new CompoundTag();
        otherModOnly.put("ForgeCaps", new CompoundTag());
        assertNull(PlayerDataIO.read(otherModOnly, regs, "t").card());
    }

    @Test
    void legacyRetryDeliversOnce() throws Exception {
        ListTag legacy = new ListTag();
        CompoundTag readable = new CompoundTag();
        readable.putString("from", "card[1]");
        readable.putInt("dv", KuvaStackIO.LEGACY_DATA_VERSION);
        readable.put("tag", snbt(STONE));
        legacy.add(readable);
        CompoundTag still = new CompoundTag();
        still.putString("from", "modules[2]");
        still.putInt("dv", KuvaStackIO.LEGACY_DATA_VERSION);
        still.put("tag", snbt(GHOST));
        legacy.add(still);
        CompoundTag persisted = snbt("{kuvalich:{inbox:[" + GHOST + "]}}");
        CompoundTag player = new CompoundTag();
        player.put("KuvaLich", PlayerDataIO.write(new CompoundTag(), new CompoundTag(), persisted, legacy, null));

        PlayerDataIO.Parts first = PlayerDataIO.read(player, regs, "t");
        assertEquals(1, first.legacy().size(), "读出来的删掉，读不出的留着");
        assertEquals("modules[2]", first.legacy().getCompound(0).getString("from"));
        ListTag box = inbox(first);
        assertEquals(2, box.size(), "补读出来的接在收件箱后面，原有的不动");
        KuvaStackIO.Loaded delivered = KuvaStackIO.load(box.getCompound(1), regs);
        assertEquals(3, delivered.stack().getCount());

        // 存一次再读：不会再补一遍
        CompoundTag again = new CompoundTag();
        again.put("KuvaLich", PlayerDataIO.write(first.card(), first.modules(), first.persisted(), first.legacy(),
                first.legacyRaw()));
        PlayerDataIO.Parts second = PlayerDataIO.read(again, regs, "t");
        assertEquals(2, inbox(second).size());
        assertEquals(1, second.legacy().size());
    }

    @Test
    void wholeTreeUnreadableImportsNothing() throws Exception {
        CompoundTag player = new CompoundTag();
        CompoundTag caps = new CompoundTag();
        caps.put("kuvalich:requiem_card", StringTag.valueOf("broken"));
        caps.put("kuvalich:warframe_modules", oldModules());
        player.put("ForgeCaps", caps);
        CompoundTag persisted = new CompoundTag();
        persisted.put("kuvalich", oldLedger());
        CompoundTag forgeData = new CompoundTag();
        forgeData.put("PlayerPersisted", persisted);
        player.put("ForgeData", forgeData);

        PlayerDataIO.Parts parts = PlayerDataIO.read(player, regs, "t");
        assertNull(parts.card());
        assertNull(parts.modules(), "整棵读不出时读得出的那份也不导");
        assertNull(parts.persisted());
        assertTrue(parts.legacy().isEmpty());
        CompoundTag raw = parts.legacyRaw();
        assertNotNull(raw);
        assertEquals("ForgeCaps", raw.getString("from"));
        assertEquals(StringTag.valueOf("broken"), raw.getCompound("tag").getCompound("ForgeCaps").get("kuvalich:requiem_card"));
        assertEquals(oldLedger(), raw.getCompound("tag").getCompound("PlayerPersisted").getCompound("kuvalich"));

        // 存下来再读：legacy_raw 原样留着，不自动重试
        CompoundTag again = new CompoundTag();
        again.put("KuvaLich", PlayerDataIO.write(new CompoundTag(), new CompoundTag(), null, parts.legacy(), raw));
        PlayerDataIO.Parts second = PlayerDataIO.read(again, regs, "t");
        assertEquals(raw, second.legacyRaw());
        assertTrue(second.legacy().isEmpty());
        assertTrue(second.card().isEmpty());

        CompoundTag badRoot = new CompoundTag();
        badRoot.put("KuvaLich", StringTag.valueOf("x"));
        PlayerDataIO.Parts bad = PlayerDataIO.read(badRoot, regs, "t");
        assertNull(bad.card());
        assertEquals(StringTag.valueOf("x"), bad.legacyRaw().get("tag"));
    }

    @Test
    void laterFailureKeepsWholeSource() throws Exception {
        CompoundTag player = new CompoundTag();
        player.put("KuvaLich", PlayerDataIO.write(oldCard(), oldModules(), oldLedger(), new ListTag(), null));
        PlayerDataIO.Parts parts = PlayerDataIO.read(player, regs, "t");
        PlayerDataIO.Parts failed = parts.failed("t", "测试");
        assertNull(failed.card());
        assertNull(failed.persisted());
        assertEquals(player.getCompound("KuvaLich"), failed.legacyRaw().getCompound("tag"));
    }
}
