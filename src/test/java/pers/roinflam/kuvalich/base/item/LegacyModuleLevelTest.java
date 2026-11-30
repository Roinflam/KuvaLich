package pers.roinflam.kuvalich.base.item;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.mc112.config.ConfigTestSupport;
import pers.roinflam.kuvalich.mc112.migration.LegacyWorld;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// 2.0.0 的老卡：有 type、没有格式戳、没有等级，从 2.0.0 升上来的世界里恒按当前等级上限算
class LegacyModuleLevelTest {

    private static final AbstractModule CARD = new AbstractModule() {
        @Override
        public boolean isWarframe() {
            return true;
        }
    };

    @BeforeAll
    static void boot() throws Exception {
        Bootstrap.register();
        ConfigTestSupport.loadDefaults();
    }

    @AfterEach
    void reset() {
        LegacyWorld.applyFromServer(false);
        ModConfig.KUVA_LICH.enableModuleLevelSystem.set(true);
        ModConfig.KUVA_LICH.moduleMaxLevel.set(10);
    }

    // 照 2.0.0 存档里的样子：kuvalich_modules 下只有 type、attributeList、Random
    private static ItemStack oldCard(String type, String attr, double value) {
        NBTTagCompound entry = new NBTTagCompound();
        entry.setString("attributeType", attr);
        entry.setDouble("attributeValue", value);
        NBTTagList list = new NBTTagList();
        list.appendTag(entry);
        NBTTagCompound module = new NBTTagCompound();
        module.setString("type", type);
        module.setTag("attributeList", list);
        module.setBoolean("Random", false);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("kuvalich_modules", module);
        ItemStack stack = new ItemStack(CARD);
        stack.setTagCompound(tag);
        return stack;
    }

    private static ItemStack newCard(String type, String attr, double value) {
        ItemStack stack = new ItemStack(CARD);
        AbstractModule.addAttributes(stack, attr, value);
        AbstractModule.setType(stack, type);
        return stack;
    }

    @Test
    void setTypeStampsFormat() {
        ItemStack stack = newCard("vitality", "health", 1.0001D);
        NBTTagCompound module = stack.getTagCompound().getCompoundTag("kuvalich_modules");
        assertEquals("vitality", module.getString("type"));
        assertEquals(2, module.getInteger("Fmt"));
        assertFalse(module.hasKey("ModuleLevel"));
    }

    // X1 第 3 项之一：等级系统先关后开，关着时新掉的卡打开后是 1 级
    @Test
    void newCardDroppedWhileLevelSystemOffIsLevelOneAfterTurningOn() {
        LegacyWorld.applyFromServer(true);
        ModConfig.KUVA_LICH.enableModuleLevelSystem.set(false);
        ItemStack dropped = newCard("vitality", "health", 1.0001D);
        assertEquals(10, ModuleLevelHelper.getModuleLevel(dropped));
        assertEquals(1.0D, ModuleLevelHelper.getEffectiveMultiplier(dropped), 1e-9);

        ModConfig.KUVA_LICH.enableModuleLevelSystem.set(true);
        assertFalse(AbstractModule.isLegacyCard(dropped));
        assertEquals(1, ModuleLevelHelper.getModuleLevel(dropped));
        assertEquals(0.1D, ModuleLevelHelper.getEffectiveMultiplier(dropped), 1e-9);

        ItemStack old = oldCard("vitality", "health", 1.0001D);
        assertTrue(AbstractModule.isLegacyCard(old));
        assertEquals(10, ModuleLevelHelper.getModuleLevel(old));
    }

    // X1 第 3 项之二：调高等级上限后老卡倍率不变，等级跟着上限走，卡上不补写
    @Test
    void raisingLevelCapKeepsLegacyMultiplier() {
        LegacyWorld.applyFromServer(true);
        ItemStack old = oldCard("armor_lock", "fixedShield", 60.0001D);
        NBTTagCompound before = old.getTagCompound().copy();

        assertEquals(10, ModuleLevelHelper.getModuleLevel(old));
        assertEquals(1.0D, ModuleLevelHelper.getEffectiveMultiplier(old), 1e-9);
        assertTrue(ModuleLevelHelper.isMaxLevel(old));

        ModConfig.KUVA_LICH.moduleMaxLevel.set(20);
        assertEquals(20, ModuleLevelHelper.getModuleLevel(old));
        assertEquals(1.0D, ModuleLevelHelper.getEffectiveMultiplier(old), 1e-9);

        assertEquals(before, old.getTagCompound());
        assertFalse(ModuleLevelHelper.hasLevelTag(old));
    }

    // X1 第 3 项之三：装在武器里的老卡和背包里的同一种老卡效果相同
    @Test
    void legacyCardInsideWeaponMatchesInventoryCopy() {
        LegacyWorld.applyFromServer(true);
        ItemStack inBag = oldCard("health_lock", "fixedHealth", 20.0001D);

        // 武器卡槽里存的是整张卡的 tag，读出来是同一份数据；背包那张反复读过也没被写过
        for (int i = 0; i < 3; i++) {
            ModuleLevelHelper.getModuleLevel(inBag);
            ModuleLevelHelper.getEffectiveMultiplier(inBag);
        }
        NBTTagCompound slot = new NBTTagCompound();
        slot.setTag("tag", oldCard("health_lock", "fixedHealth", 20.0001D).getTagCompound().copy());
        ItemStack inWeapon = new ItemStack(CARD);
        inWeapon.setTagCompound(slot.getCompoundTag("tag").copy());

        assertEquals(inBag.getTagCompound(), inWeapon.getTagCompound());
        assertEquals(ModuleLevelHelper.getModuleLevel(inBag), ModuleLevelHelper.getModuleLevel(inWeapon));
        assertEquals(ModuleLevelHelper.getEffectiveMultiplier(inBag), ModuleLevelHelper.getEffectiveMultiplier(inWeapon), 1e-12);
        assertEquals(attrs(inBag), attrs(inWeapon));

        ModConfig.KUVA_LICH.moduleMaxLevel.set(15);
        assertEquals(15, ModuleLevelHelper.getModuleLevel(inBag));
        assertEquals(15, ModuleLevelHelper.getModuleLevel(inWeapon));
    }

    // X1 第 3 项之四：新建世界里手写一张没戳的卡是 1 级
    @Test
    void unstampedCardInNewWorldIsLevelOne() {
        LegacyWorld.applyFromServer(false);
        ItemStack handWritten = oldCard("vitality", "health", 1.0001D);
        assertFalse(AbstractModule.isLegacyCard(handWritten));
        assertEquals(1, ModuleLevelHelper.getModuleLevel(handWritten));
        assertEquals(0.1D, ModuleLevelHelper.getEffectiveMultiplier(handWritten), 1e-9);
    }

    @Test
    void upgradedLegacyCardUsesWrittenLevel() {
        LegacyWorld.applyFromServer(true);
        ItemStack old = oldCard("vitality", "health", 1.0001D);
        ModuleLevelHelper.setModuleLevel(old, 4);
        assertFalse(AbstractModule.isLegacyCard(old));
        assertEquals(4, ModuleLevelHelper.getModuleLevel(old));
        ModConfig.KUVA_LICH.moduleMaxLevel.set(20);
        assertEquals(4, ModuleLevelHelper.getModuleLevel(old));
    }

    @Test
    void cardWithoutTypeIsNotLegacy() {
        LegacyWorld.applyFromServer(true);
        ItemStack blank = new ItemStack(CARD);
        assertFalse(AbstractModule.isLegacyCard(blank));
        assertEquals(1, ModuleLevelHelper.getModuleLevel(blank));
        assertFalse(AbstractModule.isLegacyCard(ItemStack.EMPTY));
    }

    // 2.0.0 独有、2.9.0 删掉的卡照卡上写的词条生效
    @Test
    void removedCardTypesKeepStoredAttributes() {
        LegacyWorld.applyFromServer(true);
        ItemStack old = oldCard("shield_lock", "responseRate", 1.3001D);
        assertEquals("shield_lock", AbstractModule.getType(old));
        assertEquals(1.3001D, attrs(old).get("responseRate"), 1e-9);
        assertEquals(1.0D, ModuleLevelHelper.getEffectiveMultiplier(old), 1e-9);
    }

    private static Map<String, Double> attrs(ItemStack stack) {
        Map<String, Double> out = new HashMap<>();
        for (Map.Entry<String, Double> e : AbstractModule.getAttributes(stack)) {
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }
}
