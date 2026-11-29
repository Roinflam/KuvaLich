package pers.roinflam.kuvalich.utils;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KuvaStackIOTest {

    private static HolderLookup.Provider regs;

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        regs = VanillaRegistries.createLookup();
    }

    private static CompoundTag snbt(String s) throws Exception {
        return TagParser.parseTag(s);
    }

    private static void assertEmpty(KuvaStackIO.Loaded r) {
        assertFalse(r.unreadable(), "不该算读不出");
        assertTrue(r.stack().isEmpty(), "应该是空物品：" + r.stack());
        assertTrue(r.extra().isEmpty());
    }

    private static void assertUnreadable(KuvaStackIO.Loaded r, CompoundTag original) {
        assertTrue(r.unreadable(), "应该算读不出");
        assertTrue(r.stack().isEmpty());
        assertEquals(original, r.raw(), "原始 tag 要原样带回");
        assertTrue(r.all().isEmpty());
    }

    @Test
    void emptyCompoundIsEmpty() {
        assertEmpty(KuvaStackIO.load(new CompoundTag(), regs));
    }

    @Test
    void airPlaceholderIsEmpty() throws Exception {
        assertEmpty(KuvaStackIO.load(snbt("{id:\"minecraft:air\",Count:0b}"), regs));
        // 旧版把读不出的存成过带数量的 air，当成读不出会锁死那一格
        assertEmpty(KuvaStackIO.load(snbt("{id:\"minecraft:air\",Count:2b,tag:{x:1b}}"), regs));
    }

    @Test
    void legacyCountZeroOrNegativeIsEmpty() throws Exception {
        assertEmpty(KuvaStackIO.load(snbt("{id:\"minecraft:stone\",Count:0b}"), regs));
        // 修复器把负数原样写成 count，直接解析会变成 1 件
        assertEmpty(KuvaStackIO.load(snbt("{id:\"minecraft:stone\",Count:-3b,tag:{x:1b}}"), regs));
    }

    @Test
    void legacyCountOver99IsSplit() throws Exception {
        CompoundTag tag = snbt("{id:\"minecraft:stone\",Count:120b,tag:{kuvalich_formaLocked:1b}}");
        KuvaStackIO.Loaded r = KuvaStackIO.load(tag, regs);
        assertFalse(r.unreadable());
        assertEquals(99, r.stack().getCount());
        assertEquals(1, r.extra().size());
        assertEquals(21, r.extra().get(0).getCount());
        int total = 0;
        for (ItemStack s : r.all()) {
            total += s.getCount();
            assertTrue(KuvaItemData.getBoolean(s, "kuvalich_formaLocked", false), "拆出来的每一堆都带着数据");
        }
        assertEquals(120, total);
        assertThrows(IllegalArgumentException.class, () -> KuvaStackIO.save(r, regs), "带余堆的不许只存本格");

        assertUnreadable(KuvaStackIO.loadSingle(tag, regs), tag);
    }

    @Test
    void legacyItemKeepsModData() throws Exception {
        CompoundTag tag = snbt("{id:\"minecraft:diamond_sword\",Count:1b,tag:{Damage:5,display:{Name:'{\"text\":\"Named\"}'},"
                + "kuvalich_weaponModules:{damage:2.5d,modules:[{id:\"minecraft:stone\",Count:1b,tag:{ModuleLevel:3}},"
                + "{id:\"minecraft:air\",Count:0b}]}}}");
        KuvaStackIO.Loaded r = KuvaStackIO.load(tag, regs);
        assertFalse(r.unreadable());
        ItemStack sword = r.stack();
        assertEquals(Items.DIAMOND_SWORD, sword.getItem());
        assertEquals(1, sword.getCount());
        assertEquals(5, sword.getDamageValue());
        assertEquals("Named", KuvaItemData.getName(sword).getString());
        assertEquals(2.5D, KuvaItemData.getDouble(sword, "kuvalich_weaponModules", "damage", 0.0D));

        // 嵌在里面的卡原版修不到，逐张再走一遍
        List<KuvaStackIO.Loaded> modules = KuvaItemData.readStacks(sword, "kuvalich_weaponModules", "modules", regs);
        assertEquals(2, modules.size());
        assertEquals(Items.STONE, modules.get(0).stack().getItem());
        assertEquals(3, KuvaItemData.getInt(modules.get(0).stack(), "ModuleLevel", 0));
        assertEmpty(modules.get(1));
    }

    @Test
    void legacyCountKept() throws Exception {
        KuvaStackIO.Loaded r = KuvaStackIO.load(snbt("{id:\"minecraft:stone\",Count:5b,tag:{x:1b}}"), regs);
        assertEquals(5, r.stack().getCount());
        assertEquals(1, KuvaItemData.getInt(r.stack(), "x", 0));
    }

    @Test
    void partialResultWithUnknownEnchantmentIsUnreadable() throws Exception {
        CompoundTag legacy = snbt("{id:\"minecraft:diamond_sword\",Count:1b,tag:{Enchantments:["
                + "{id:\"minecraft:sharpness\",lvl:5s},{id:\"kuvalich:not_registered\",lvl:2s}]}}");
        assertUnreadable(KuvaStackIO.load(legacy, regs), legacy);

        CompoundTag current = snbt("{id:\"minecraft:diamond_sword\",count:1,components:{\"minecraft:enchantments\":"
                + "{levels:{\"minecraft:sharpness\":5,\"kuvalich:not_registered\":2}}}}");
        assertUnreadable(KuvaStackIO.load(current, regs), current);
    }

    @Test
    void knownEnchantmentReads() throws Exception {
        CompoundTag legacy = snbt("{id:\"minecraft:diamond_sword\",Count:1b,tag:{Enchantments:[{id:\"minecraft:sharpness\",lvl:5s}]}}");
        KuvaStackIO.Loaded r = KuvaStackIO.load(legacy, regs);
        assertFalse(r.unreadable());
        assertEquals(1, r.stack().get(DataComponents.ENCHANTMENTS).size());
    }

    @Test
    void unknownItemIdIsUnreadable() throws Exception {
        CompoundTag legacy = snbt("{id:\"kuvalich:not_registered\",Count:1b,tag:{x:1b}}");
        assertUnreadable(KuvaStackIO.load(legacy, regs), legacy);
        CompoundTag current = snbt("{id:\"kuvalich:not_registered\",count:1}");
        assertUnreadable(KuvaStackIO.load(current, regs), current);
    }

    @Test
    void saveEmptyIsEmptyCompound() {
        assertTrue(KuvaStackIO.save(ItemStack.EMPTY, regs).isEmpty());
        assertTrue(KuvaStackIO.save(KuvaStackIO.Loaded.of(ItemStack.EMPTY), regs).isEmpty());
    }

    @Test
    void saveLoadRoundTrip() {
        ItemStack stack = new ItemStack(Items.DIAMOND, 7);
        KuvaItemData.update(stack, t -> t.putInt("k", 4));
        KuvaItemData.setName(stack, Component.literal("n"));
        CompoundTag saved = KuvaStackIO.save(stack, regs);
        assertFalse(KuvaStackIO.legacyFormat(saved));
        ItemStack back = KuvaStackIO.load(saved, regs).stack();
        assertTrue(ItemStack.matches(stack, back));
    }

    @Test
    void saveOver99KeepsCount() {
        ItemStack stack = new ItemStack(Items.DIAMOND, 150);
        KuvaItemData.update(stack, t -> t.putInt("k", 4));
        KuvaStackIO.Loaded r = KuvaStackIO.load(KuvaStackIO.save(stack, regs), regs);
        int total = 0;
        for (ItemStack s : r.all()) {
            total += s.getCount();
            assertEquals(4, KuvaItemData.getInt(s, "k", 0));
        }
        assertEquals(150, total);
    }

    @Test
    void unreadableSlotWrittenBackVerbatim() throws Exception {
        CompoundTag ghost = snbt("{id:\"kuvalich:not_registered\",Count:1b,tag:{ModuleLevel:2}}");
        KuvaStackIO.Loaded r = KuvaStackIO.load(ghost, regs);
        assertEquals(ghost, KuvaStackIO.save(r, regs));

        ItemStack weapon = new ItemStack(Items.IRON_SWORD);
        KuvaItemData.updateSub(weapon, "kuvalich_weaponModules", t -> t.putDouble("damage", 1.5D));
        KuvaItemData.writeStacks(weapon, "kuvalich_weaponModules", "modules",
                List.of(r, KuvaStackIO.Loaded.of(new ItemStack(Items.STONE)), KuvaStackIO.Loaded.of(ItemStack.EMPTY)), regs);
        List<KuvaStackIO.Loaded> back = KuvaItemData.readStacks(weapon, "kuvalich_weaponModules", "modules", regs);
        assertUnreadable(back.get(0), ghost);
        assertEquals(Items.STONE, back.get(1).stack().getItem());
        assertEmpty(back.get(2));
        assertEquals(1.5D, KuvaItemData.getDouble(weapon, "kuvalich_weaponModules", "damage", 0.0D), "同层的词条不动");
    }

    @Test
    void writesNeverLeaveEmptyComponent() {
        ItemStack stack = new ItemStack(Items.STONE);
        KuvaItemData.update(stack, t -> t.putInt("a", 1));
        KuvaItemData.remove(stack, "a");
        assertFalse(KuvaItemData.hasData(stack), "改空了组件要整个去掉");
        assertTrue(ItemStack.isSameItemSameComponents(stack, new ItemStack(Items.STONE)));

        ItemStack untouched = new ItemStack(Items.STONE);
        KuvaItemData.remove(untouched, "a");
        assertFalse(KuvaItemData.hasData(untouched), "删不存在的键不建");
        assertNull(KuvaItemData.identity(untouched));
    }

    @Test
    void readsDoNotLeakLiveTag() {
        ItemStack a = new ItemStack(Items.STONE);
        KuvaItemData.update(a, t -> t.put("sub", new CompoundTag()));
        ItemStack b = a.copy();
        KuvaItemData.getCompoundCopy(b, "sub").putInt("x", 1);
        KuvaItemData.updateSub(b, "sub", t -> t.putInt("y", 2));
        assertFalse(KuvaItemData.has(a, "sub", "y"), "改副本不许改到原件");
        assertTrue(KuvaItemData.has(b, "sub", "y"));
    }

    @Test
    void sameDataTreatsEmptyCustomDataAsNone() {
        ItemStack none = new ItemStack(Items.STONE);
        ItemStack emptyData = new ItemStack(Items.STONE);
        emptyData.set(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        assertFalse(ItemStack.isSameItemSameComponents(none, emptyData));
        assertTrue(KuvaItemData.sameData(none, emptyData));

        ItemStack named = new ItemStack(Items.STONE);
        KuvaItemData.setName(named, Component.literal("x"));
        assertFalse(KuvaItemData.sameData(none, named), "名字不同的不能叠");

        ItemStack data = new ItemStack(Items.STONE);
        KuvaItemData.update(data, t -> t.putInt("k", 1));
        assertFalse(KuvaItemData.sameData(none, data));
    }

    @Test
    void withoutDataDropsWholePatch() {
        ItemStack stack = new ItemStack(Items.DIAMOND_SWORD, 1);
        KuvaItemData.update(stack, t -> t.putInt("k", 1));
        KuvaItemData.setName(stack, Component.literal("n"));
        ItemStack bare = KuvaItemData.withoutData(stack);
        assertTrue(bare.getComponentsPatch().isEmpty());
        assertTrue(KuvaItemData.hasData(stack), "原件不动");
    }
}
