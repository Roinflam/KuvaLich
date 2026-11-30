package pers.roinflam.kuvalich.capability;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 2.0.0 存下的玩家档读进新版的两个能力。
 * <p>
 * 单元测试里本模组的物品没注册，档里的安魂卡、战甲卡在这里都是「读不出」的那一类，正好拿来验原样保留；
 * 原版物品照常读。武器等级区间按缺 {@code weaponLevelRangeFixed} 补基础值（默认配置 10 / 25，封顶 25 / 60）。
 */
class LegacyCapabilityTest {

    private static NBTTagCompound player;

    @BeforeAll
    static void load() throws IOException {
        Bootstrap.register();
        try (InputStream in = LegacyCapabilityTest.class.getResourceAsStream("/pers/roinflam/kuvalich/legacy/S0Player-2.0.0.dat")) {
            assertNotNull(in, "样本档不在测试资源里");
            player = CompressedStreamTools.readCompressed(in);
        }
    }

    private static NBTTagCompound caps(String key) {
        return player.getCompoundTag("ForgeCaps").getCompoundTag(key).copy();
    }

    private static RequiemCard oldCard() {
        RequiemCard card = new RequiemCard();
        card.deserializeNBT(caps("kuvalich:requiem_card"));
        return card;
    }

    @Test
    void requiemCardFieldsFrom200() {
        RequiemCard card = oldCard();
        assertEquals(2, card.getUnlockedCardStatus());
        assertEquals(3, card.getDecryptionProgress());
        assertEquals(5, card.getKuvaLevel());
        assertEquals(0, card.getOneRiddle());
        assertEquals(5, card.getTwoRiddle());
        assertEquals(-1, card.getThreeRiddle());
        assertEquals(0, card.getOneAnswer());
        assertEquals(1, card.getTwoAnswer());
        assertEquals(2, card.getThreeAnswer());
    }

    @Test
    void weaponLevelRangeGetsBaseOnce() {
        RequiemCard card = oldCard();
        // 10 / 40 → min(25, 10 + 10) / min(60, 40 + 25)
        assertEquals(20, card.getMinimumLevelWeapon());
        assertEquals(60, card.getMaximumLevelWeapon());

        NBTTagCompound saved = card.serializeNBT();
        assertTrue(saved.getBoolean("weaponLevelRangeFixed"));
        RequiemCard again = new RequiemCard();
        again.deserializeNBT(saved);
        assertEquals(20, again.getMinimumLevelWeapon());
        assertEquals(60, again.getMaximumLevelWeapon());
    }

    @Test
    void confiscatedItemsKeepUnreadableRaw() {
        NBTTagList original = caps("kuvalich:requiem_card").getTagList("confiscatedItems", Constants.NBT.TAG_COMPOUND);
        RequiemCard card = oldCard();

        List<ItemStack> items = card.getConfiscatedItems();
        assertEquals(2, items.size());
        ItemStack sword = items.get(0);
        assertEquals(Items.GOLDEN_SWORD, sword.getItem());
        assertEquals("S0 confiscated sword", sword.getDisplayName());
        assertEquals(34, sword.getEnchantmentTagList().getCompoundTagAt(0).getShort("id"));
        assertEquals(2, sword.getEnchantmentTagList().getCompoundTagAt(0).getShort("lvl"));
        ItemStack apple = items.get(1);
        assertEquals(Items.GOLDEN_APPLE, apple.getItem());
        assertEquals(16, apple.getCount());
        assertEquals(1, apple.getMetadata());

        // 戒指（别的模组的东西）读不出，存回去是原样；读得出的排在前面
        NBTTagList saved = card.serializeNBT().getTagList("confiscatedItems", Constants.NBT.TAG_COMPOUND);
        assertEquals(3, saved.tagCount());
        assertEquals(original.getCompoundTagAt(1), saved.getCompoundTagAt(2));
        assertEquals("baubles:ring", saved.getCompoundTagAt(2).getString("id"));
        assertEquals(original.getCompoundTagAt(0), saved.getCompoundTagAt(0));
        assertEquals(original.getCompoundTagAt(2), saved.getCompoundTagAt(1));
    }

    @Test
    void cardSlotsKeepUnreadableRaw() {
        NBTTagCompound original = caps("kuvalich:requiem_card");
        RequiemCard card = oldCard();
        for (int i = 0; i < 3; i++) {
            assertTrue(card.isCardUnreadable(i), "第 " + (i + 1) + " 格");
        }
        assertTrue(card.getOneCard().isEmpty());
        NBTTagCompound saved = card.serializeNBT();
        for (String key : new String[]{"oneCard", "twoCard", "threeCard"}) {
            assertEquals(original.getCompoundTag(key), saved.getCompoundTag(key), key);
        }
    }

    @Test
    void lichDataStartsEmpty() {
        RequiemCard card = oldCard();
        assertEquals(RequiemCard.LICH_DATA_VERSION, card.getLichDataVersion());
        assertFalse(card.hasLich());
        assertEquals("", card.getLichName());
        assertEquals(-1, card.getLichWeapon());
        assertEquals(-1, card.getLarvlingWait());
        assertEquals(0, card.getHistory().size());
        assertFalse(card.isLichEphemeraRolled());
        assertFalse(card.ensureEphemeraRolled());
        assertEquals(RequiemCard.LICH_DATA_VERSION, card.serializeNBT().getInteger("lichDataVersion"));
    }

    @Test
    void masteryAndDiscoveryStartEmpty() {
        RequiemCard card = oldCard();
        assertTrue(card.getAllMastery().isEmpty());
        assertEquals(0, card.getDiscoveredModuleCount());
    }

    @Test
    void ephemeraBackfillOnlyOnce() {
        RequiemCard card = new RequiemCard();
        card.beginLich("Test", 42L, 0, "plains", "overworld");
        NBTTagCompound saved = card.serializeNBT();
        saved.removeTag("lichEphemera");
        saved.removeTag("lichEphemeraRolled");

        RequiemCard loaded = new RequiemCard();
        loaded.deserializeNBT(saved);
        assertTrue(loaded.hasLich());
        assertFalse(loaded.isLichEphemeraRolled());
        assertTrue(loaded.ensureEphemeraRolled());
        assertFalse(loaded.ensureEphemeraRolled());

        RequiemCard reloaded = new RequiemCard();
        reloaded.deserializeNBT(loaded.serializeNBT());
        assertTrue(reloaded.isLichEphemeraRolled());
        assertFalse(reloaded.ensureEphemeraRolled());
    }

    @Test
    void requiemCardSaveIsStable() {
        NBTTagCompound first = oldCard().serializeNBT();
        RequiemCard card = new RequiemCard();
        card.deserializeNBT(first.copy());
        assertEquals(first, card.serializeNBT());

        // 同一份旧档读两遍，各自存出来一样
        assertEquals(first, oldCard().serializeNBT());
    }

    @Test
    void warframeSlotsKeepUnreadableRaw() {
        NBTTagCompound original = caps("kuvalich:warframe_modules");
        WarframeModules modules = new WarframeModules();
        modules.deserializeNBT(original.copy());
        String[] keys = {"one", "two", "three", "four", "five", "six", "seven", "eight"};
        for (int i = 0; i < keys.length; i++) {
            assertTrue(modules.isUnreadable(i), keys[i]);
        }
        // 2.0.0 没有幻纹格
        assertFalse(modules.isUnreadable(8));
        assertTrue(modules.getEphemera().isEmpty());

        NBTTagCompound saved = modules.serializeNBT();
        for (String key : keys) {
            assertEquals(original.getCompoundTag(key), saved.getCompoundTag(key), key);
        }
        assertEquals("s0_executioner", saved.getCompoundTag("eight").getCompoundTag("tag")
                .getCompoundTag("kuvalich_modules").getString("type"));

        WarframeModules again = new WarframeModules();
        again.deserializeNBT(saved.copy());
        assertEquals(saved, again.serializeNBT());
    }

    @Test
    void readableCardsRoundTrip() {
        NBTTagCompound tag = new NBTTagCompound();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setStackDisplayName("x");
        tag.setTag("oneCard", sword.writeToNBT(new NBTTagCompound()));
        RequiemCard card = new RequiemCard();
        card.deserializeNBT(tag);
        assertFalse(card.isCardUnreadable(0));
        assertEquals(Items.DIAMOND_SWORD, card.getOneCard().getItem());
        // 改读出来的物品不碰原数据
        card.getOneCard().setStackDisplayName("y");
        assertEquals("x", tag.getCompoundTag("oneCard").getCompoundTag("tag").getCompoundTag("display").getString("Name"));
        assertTrue(card.getTwoCard().isEmpty());
        assertFalse(card.isCardUnreadable(1));
    }
}
