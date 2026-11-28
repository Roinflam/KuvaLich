package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemGateMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWeaponTableMenu;

/**
 * 所属模组没装、读不出来的物品：武器里的卡、安魂卡槽、没收物品、战甲槽。读进来、改别的、存回去，原始数据一字不差地还在，
 * 也不会被复制出第二份。
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UnreadableItemTests {

    private static final String BATCH = "kl_unreadable";
    private static final String WEAPON_MODULES = Reference.MOD_ID + "_weaponModules";
    private static final int WEAPON_SLOT = 8;

    private UnreadableItemTests() {
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void armoryKeepsUnreadableCard(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        p.getInventory().clearContent();
        ItemStack first = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");
        ItemStack weapon = weaponWith(first, ghost("card"));

        RequiemWeaponTableMenu wt = open(p, 1);
        wt.getSlot(WEAPON_SLOT).set(weapon);
        h.assertTrue(wt.isSlotUnreadable(1) && !wt.getSlot(1).hasItem() && wt.getSlot(0).hasItem(),
                "读不出的那格应当空着、锁住，读得出的照常摆上");
        ItemStack second = module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "reach", "attackRange");
        h.assertTrue(!wt.getSlot(1).mayPlace(second), "锁住的格子不许放");

        // 改别的格子会整表写回
        wt.getSlot(2).set(second);
        ListTag mods = modules(wt.weaponHandler.getStackInSlot(0));
        h.assertTrue(mods.size() == 8 && mods.getCompound(1).equals(ghost("card")),
                "放进第 3 格之后第 2 格应当原样写回：" + mods);
        h.assertTrue(ItemStack.of(mods.getCompound(2)).is(second.getItem()), "第 3 格应当是新放的卡");

        // 取走第 1 格的卡，再关界面
        wt.clicked(0, 0, ClickType.QUICK_MOVE, p);
        wt.removed(p);
        p.containerMenu = p.inventoryMenu;
        ItemStack back = find(p, Items.IRON_SWORD);
        h.assertTrue(!back.isEmpty(), "武器应当退回背包");
        mods = modules(back);
        h.assertTrue(mods.getCompound(1).equals(ghost("card")), "关界面后读不出的卡应当原样留在武器上：" + mods);
        h.assertTrue(ItemStack.of(mods.getCompound(0)).isEmpty(), "取走的那张不该还在武器上");
        h.assertTrue(base(back).getDouble("damage") == 1.0D, "基础词条应当还在");
        h.assertTrue(count(mods, ghost("card")) == 1, "读不出的卡只能有一份");

        // 再开一次，照样锁着
        RequiemWeaponTableMenu again = open(p, 2);
        again.getSlot(WEAPON_SLOT).set(back.copy());
        h.assertTrue(again.isSlotUnreadable(1) && !again.isSlotUnreadable(0), "再开还是第 2 格锁着");
        again.getSlot(WEAPON_SLOT).set(ItemStack.EMPTY);
        h.assertTrue(!again.isSlotUnreadable(1), "武器拿走后不再锁");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void codexInstallKeepsBaseAttributes(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        p.getInventory().clearContent();
        ItemStack weapon = weaponWith(ghost("card"));
        RequiemWeaponTableMenu wt = open(p, 1);
        wt.getSlot(WEAPON_SLOT).set(weapon);

        ItemStack card = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");
        h.assertTrue(wt.installFirstAvailable(card), "一键装配应当装上");
        ItemStack after = wt.weaponHandler.getStackInSlot(0);
        CompoundTag sub = base(after);
        h.assertTrue(sub.getDouble("damage") == 1.0D && sub.getDouble("criticalStrikeProbability") == 0.25D,
                "一键装配之后基础词条应当还在：" + sub);
        ListTag mods = modules(after);
        h.assertTrue(mods.getCompound(0).equals(ghost("card")), "锁住的第 1 格应当跳过、原样写回：" + mods);
        h.assertTrue(ItemStack.of(mods.getCompound(1)).is(card.getItem()), "应当装进第 2 格：" + mods);
        wt.removed(p);
        p.containerMenu = p.inventoryMenu;
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void playerDataKeepsUnreadable(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        HolderLookup.Provider regs = h.getLevel().registryAccess();

        CompoundTag saved = new RequiemCard().serializeNBT(regs);
        ListTag conf = new ListTag();
        conf.add(new ItemStack(Items.DIAMOND, 3).save(new CompoundTag()));
        conf.add(ghost("confiscated"));
        saved.put("confiscatedItems", conf);
        saved.put("threeCard", ghost("card"));

        RequiemCard card = new RequiemCard();
        card.deserializeNBT(regs, saved);
        h.assertTrue(card.getConfiscatedItemCount() == 1 && card.getConfiscatedItems().get(0).is(Items.DIAMOND),
                "没收物品里读不出的不显示、不算数");
        h.assertTrue(card.getThreeCard().isEmpty() && card.isCardUnreadable(2), "读不出的卡槽是空的、记着原样");
        // 扉上关界面会把空格写回来
        card.setThreeCard(ItemStack.EMPTY);
        RequiemCard copy = new RequiemCard();
        copy.clone(card);
        CompoundTag out = copy.serializeNBT(regs);
        h.assertTrue(out.getCompound("threeCard").equals(ghost("card")), "卡槽应当原样存回：" + out.getCompound("threeCard"));
        ListTag outConf = out.getList("confiscatedItems", Tag.TAG_COMPOUND);
        h.assertTrue(outConf.size() == 2 && count(outConf, ghost("confiscated")) == 1,
                "没收物品应当原样存回、只有一份：" + outConf);

        // 消灭玄骸归还没收物品：读得出的还掉，读不出的留着
        h.assertTrue(card.clearAndGetConfiscatedItems().size() == 1, "只还读得出的");
        ListTag left = card.serializeNBT(regs).getList("confiscatedItems", Tag.TAG_COMPOUND);
        h.assertTrue(left.size() == 1 && left.getCompound(0).equals(ghost("confiscated")), "读不出的留着：" + left);

        CompoundTag ws = new WarframeModules().serializeNBT(regs);
        ws.put("eight", ghost("eight"));
        ws.put("ephemera", ghost("ephemera"));
        WarframeModules wm = new WarframeModules();
        wm.deserializeNBT(regs, ws);
        h.assertTrue(wm.getEight().isEmpty() && wm.isUnreadable(7) && wm.isUnreadable(8), "战甲槽读不出的是空的、记着原样");
        wm.setEight(ItemStack.EMPTY);
        wm.setEphemera(ItemStack.EMPTY);
        WarframeModules wcopy = new WarframeModules();
        wcopy.clone(wm);
        CompoundTag wout = wcopy.serializeNBT(regs);
        h.assertTrue(wout.getCompound("eight").equals(ghost("eight")) && wout.getCompound("ephemera").equals(ghost("ephemera")),
                "战甲槽应当原样存回：" + wout);

        // 界面里锁住的格子不许放
        KuvaPlayerData.get().card(p).deserializeNBT(regs, saved);
        RequiemGateMenu gate = new RequiemGateMenu(1, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = gate;
        h.assertTrue(!gate.getSlot(2).mayPlace(new ItemStack(KuvaLichItems.getRequiemCard(0))), "扉上读不出的那格不许放");
        h.assertTrue(gate.getSlot(0).mayPlace(new ItemStack(KuvaLichItems.getRequiemCard(0))), "别的格子照常");
        gate.removed(p);
        h.assertTrue(KuvaPlayerData.get().card(p).serializeNBT(regs).getCompound("threeCard").equals(ghost("card")),
                "关扉之后卡槽还是原样");

        KuvaPlayerData.get().modules(p).deserializeNBT(regs, ws);
        RequiemWarframeTableMenu table = new RequiemWarframeTableMenu(2, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = table;
        ItemStack mod = new ItemStack(KuvaLichItems.WARFRAME_COMMON_MODULE.get());
        AbstractModule.setType(mod, "vitality");
        AbstractModule.addAttributes(mod, "health", 0.4D);
        h.assertTrue(!table.getSlot(7).mayPlace(mod), "战甲军械库读不出的那格不许放");
        h.assertTrue(table.installFirstAvailable(p, mod), "一键装配应当装进别的格子");
        table.removed(p);
        p.containerMenu = p.inventoryMenu;
        CompoundTag wsAfter = KuvaPlayerData.get().modules(p).serializeNBT(regs);
        h.assertTrue(wsAfter.getCompound("eight").equals(ghost("eight")) && !ItemStack.of(wsAfter.getCompound("one")).isEmpty(),
                "关军械库之后读不出的还在、新装的在第 1 格：" + wsAfter);
        h.succeed();
    }

    // ==================== 工具 ====================

    /** 附属模组的东西，模组没装：数量大于 0、id 认不出 */
    private static CompoundTag ghost(String from) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "klmissingmod:relic");
        tag.putByte("Count", (byte) 2);
        CompoundTag data = new CompoundTag();
        data.putInt("Power", 9);
        data.putString("From", from);
        tag.put("tag", data);
        return tag;
    }

    private static ItemStack module(Item item, String type, String attribute) {
        ItemStack s = new ItemStack(item);
        AbstractModule.setType(s, type);
        AbstractModule.addAttributes(s, attribute, 1.2D);
        return s;
    }

    /** 带两条基础词条的铁剑，模组列表按给的顺序排，补满 8 格空位 */
    private static ItemStack weaponWith(Object... slots) {
        ItemStack s = new ItemStack(Items.IRON_SWORD);
        CompoundTag sub = new CompoundTag();
        sub.putDouble("damage", 1.0D);
        sub.putDouble("criticalStrikeProbability", 0.25D);
        ListTag list = new ListTag();
        for (Object o : slots) {
            list.add(o instanceof ItemStack stack ? stack.save(new CompoundTag()) : ((CompoundTag) o).copy());
        }
        while (list.size() < 8) {
            list.add(ItemStack.EMPTY.save(new CompoundTag()));
        }
        sub.put("modules", list);
        s.getOrCreateTag().put(WEAPON_MODULES, sub);
        return s;
    }

    private static RequiemWeaponTableMenu open(ServerPlayer p, int windowId) {
        RequiemWeaponTableMenu wt = new RequiemWeaponTableMenu(windowId, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = wt;
        return wt;
    }

    private static CompoundTag base(ItemStack weapon) {
        return weapon.getTag() == null ? new CompoundTag() : weapon.getTag().getCompound(WEAPON_MODULES);
    }

    private static ListTag modules(ItemStack weapon) {
        return base(weapon).getList("modules", Tag.TAG_COMPOUND);
    }

    private static int count(ListTag list, CompoundTag want) {
        int n = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.getCompound(i).equals(want)) {
                n++;
            }
        }
        return n;
    }

    private static ItemStack find(ServerPlayer p, Item item) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).is(item)) {
                return p.getInventory().getItem(i);
            }
        }
        return ItemStack.EMPTY;
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
