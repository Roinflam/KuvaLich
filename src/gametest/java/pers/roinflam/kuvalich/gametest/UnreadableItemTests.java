package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTBase;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemGateMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWeaponTableMenu;
import net.minecraftforge.common.util.Constants;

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
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();
        ItemStack first = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");
        ItemStack weapon = weaponWith(first, ghost("card"));

        RequiemWeaponTableMenu wt = open(p, 1);
        wt.getSlot(WEAPON_SLOT).putStack(weapon);
        h.assertTrue(wt.isSlotUnreadable(1) && !wt.getSlot(1).getHasStack() && wt.getSlot(0).getHasStack(),
                "读不出的那格应当空着、锁住，读得出的照常摆上");
        ItemStack second = module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "reach", "attackRange");
        h.assertTrue(!wt.getSlot(1).isItemValid(second), "锁住的格子不许放");

        // 改别的格子会整表写回
        wt.getSlot(2).putStack(second);
        NBTTagList mods = modules(wt.weaponHandler.getStackInSlot(0));
        h.assertTrue(mods.tagCount() == 8 && mods.getCompoundTagAt(1).equals(ghost("card")),
                "放进第 3 格之后第 2 格应当原样写回：" + mods);
        h.assertTrue(new ItemStack(mods.getCompoundTagAt(2)).getItem() == second.getItem(), "第 3 格应当是新放的卡");

        // 取走第 1 格的卡，再关界面
        wt.slotClick(0, 0, ClickType.QUICK_MOVE, p);
        wt.onContainerClosed(p);
        p.openContainer = p.inventoryContainer;
        ItemStack back = find(p, Items.IRON_SWORD);
        h.assertTrue(!back.isEmpty(), "武器应当退回背包");
        mods = modules(back);
        h.assertTrue(mods.getCompoundTagAt(1).equals(ghost("card")), "关界面后读不出的卡应当原样留在武器上：" + mods);
        h.assertTrue(new ItemStack(mods.getCompoundTagAt(0)).isEmpty(), "取走的那张不该还在武器上");
        h.assertTrue(base(back).getDouble("damage") == 1.0D, "基础词条应当还在");
        h.assertTrue(count(mods, ghost("card")) == 1, "读不出的卡只能有一份");

        // 再开一次，照样锁着
        RequiemWeaponTableMenu again = open(p, 2);
        again.getSlot(WEAPON_SLOT).putStack(back.copy());
        h.assertTrue(again.isSlotUnreadable(1) && !again.isSlotUnreadable(0), "再开还是第 2 格锁着");
        again.getSlot(WEAPON_SLOT).putStack(ItemStack.EMPTY);
        h.assertTrue(!again.isSlotUnreadable(1), "武器拿走后不再锁");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void codexInstallKeepsBaseAttributes(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();
        ItemStack weapon = weaponWith(ghost("card"));
        RequiemWeaponTableMenu wt = open(p, 1);
        wt.getSlot(WEAPON_SLOT).putStack(weapon);

        ItemStack card = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");
        h.assertTrue(wt.installFirstAvailable(card), "一键装配应当装上");
        ItemStack after = wt.weaponHandler.getStackInSlot(0);
        NBTTagCompound sub = base(after);
        h.assertTrue(sub.getDouble("damage") == 1.0D && sub.getDouble("criticalStrikeProbability") == 0.25D,
                "一键装配之后基础词条应当还在：" + sub);
        NBTTagList mods = modules(after);
        h.assertTrue(mods.getCompoundTagAt(0).equals(ghost("card")), "锁住的第 1 格应当跳过、原样写回：" + mods);
        h.assertTrue(new ItemStack(mods.getCompoundTagAt(1)).getItem() == card.getItem(), "应当装进第 2 格：" + mods);
        wt.onContainerClosed(p);
        p.openContainer = p.inventoryContainer;
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void playerDataKeepsUnreadable(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);

        NBTTagCompound saved = new RequiemCard().serializeNBT();
        NBTTagList conf = new NBTTagList();
        conf.appendTag(new ItemStack(Items.DIAMOND, 3).writeToNBT(new NBTTagCompound()));
        conf.appendTag(ghost("confiscated"));
        saved.setTag("confiscatedItems", conf);
        saved.setTag("threeCard", ghost("card"));

        RequiemCard card = new RequiemCard();
        card.deserializeNBT(saved);
        h.assertTrue(card.getConfiscatedItemCount() == 1 && card.getConfiscatedItems().get(0).getItem() == Items.DIAMOND,
                "没收物品里读不出的不显示、不算数");
        h.assertTrue(card.getThreeCard().isEmpty() && card.isCardUnreadable(2), "读不出的卡槽是空的、记着原样");
        // 扉上关界面会把空格写回来
        card.setThreeCard(ItemStack.EMPTY);
        RequiemCard copy = new RequiemCard();
        copy.clone(card);
        NBTTagCompound out = copy.serializeNBT();
        h.assertTrue(out.getCompoundTag("threeCard").equals(ghost("card")), "卡槽应当原样存回：" + out.getCompoundTag("threeCard"));
        NBTTagList outConf = out.getTagList("confiscatedItems", Constants.NBT.TAG_COMPOUND);
        h.assertTrue(outConf.tagCount() == 2 && count(outConf, ghost("confiscated")) == 1,
                "没收物品应当原样存回、只有一份：" + outConf);

        // 消灭玄骸归还没收物品：读得出的还掉，读不出的留着
        h.assertTrue(card.clearAndGetConfiscatedItems().size() == 1, "只还读得出的");
        NBTTagList left = card.serializeNBT().getTagList("confiscatedItems", Constants.NBT.TAG_COMPOUND);
        h.assertTrue(left.tagCount() == 1 && left.getCompoundTagAt(0).equals(ghost("confiscated")), "读不出的留着：" + left);

        NBTTagCompound ws = new WarframeModules().serializeNBT();
        ws.setTag("eight", ghost("eight"));
        ws.setTag("ephemera", ghost("ephemera"));
        WarframeModules wm = new WarframeModules();
        wm.deserializeNBT(ws);
        h.assertTrue(wm.getEight().isEmpty() && wm.isUnreadable(7) && wm.isUnreadable(8), "战甲槽读不出的是空的、记着原样");
        wm.setEight(ItemStack.EMPTY);
        wm.setEphemera(ItemStack.EMPTY);
        WarframeModules wcopy = new WarframeModules();
        wcopy.clone(wm);
        NBTTagCompound wout = wcopy.serializeNBT();
        h.assertTrue(wout.getCompoundTag("eight").equals(ghost("eight")) && wout.getCompoundTag("ephemera").equals(ghost("ephemera")),
                "战甲槽应当原样存回：" + wout);

        // 界面里锁住的格子不许放
        KuvaPlayerData.get().card(p).deserializeNBT(saved);
        RequiemGateMenu gate = new RequiemGateMenu(1, p.inventory, p.world, new BlockPos(p));
        p.openContainer = gate;
        h.assertTrue(!gate.getSlot(2).isItemValid(new ItemStack(KuvaLichItems.getRequiemCard(0))), "扉上读不出的那格不许放");
        h.assertTrue(gate.getSlot(0).isItemValid(new ItemStack(KuvaLichItems.getRequiemCard(0))), "别的格子照常");
        gate.onContainerClosed(p);
        h.assertTrue(KuvaPlayerData.get().card(p).serializeNBT().getCompoundTag("threeCard").equals(ghost("card")),
                "关扉之后卡槽还是原样");

        KuvaPlayerData.get().modules(p).deserializeNBT(ws);
        RequiemWarframeTableMenu table = new RequiemWarframeTableMenu(2, p.inventory, p.world, new BlockPos(p));
        p.openContainer = table;
        ItemStack mod = new ItemStack(KuvaLichItems.WARFRAME_COMMON_MODULE.get());
        AbstractModule.setType(mod, "vitality");
        AbstractModule.addAttributes(mod, "health", 0.4D);
        h.assertTrue(!table.getSlot(7).isItemValid(mod), "战甲军械库读不出的那格不许放");
        h.assertTrue(table.installFirstAvailable(p, mod), "一键装配应当装进别的格子");
        table.onContainerClosed(p);
        p.openContainer = p.inventoryContainer;
        NBTTagCompound wsAfter = KuvaPlayerData.get().modules(p).serializeNBT();
        h.assertTrue(wsAfter.getCompoundTag("eight").equals(ghost("eight")) && !new ItemStack(wsAfter.getCompoundTag("one")).isEmpty(),
                "关军械库之后读不出的还在、新装的在第 1 格：" + wsAfter);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void airEntriesReadAsEmpty(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();

        // 旧版把读不出的存成了 air 带数量，这种当空，不锁格
        NBTTagCompound blankId = airGhost("blank");
        blankId.setString("id", "");
        for (NBTTagCompound bad : new NBTTagCompound[]{airGhost("air"), blankId}) {
            KuvaStackIO.Loaded r = KuvaStackIO.load(bad);
            h.assertTrue(!r.unreadable() && r.stack().isEmpty(), "id 是空或 air 的应当读成空：" + bad);
        }
        h.assertTrue(KuvaStackIO.load(ghost("x")).unreadable(), "认不出的 id 照旧算读不出");

        NBTTagCompound saved = new RequiemCard().serializeNBT();
        saved.setTag("threeCard", airGhost("card"));
        KuvaPlayerData.get().card(p).deserializeNBT(saved);
        RequiemCard card = KuvaPlayerData.get().card(p);
        h.assertTrue(card.getThreeCard().isEmpty() && !card.isCardUnreadable(2), "air 的卡槽是空的、不锁");
        RequiemGateMenu gate = new RequiemGateMenu(1, p.inventory, p.world, new BlockPos(p));
        p.openContainer = gate;
        h.assertTrue(gate.getSlot(2).isItemValid(new ItemStack(KuvaLichItems.getRequiemCard(0))), "air 的卡槽照常能放");
        gate.onContainerClosed(p);

        NBTTagCompound ws = new WarframeModules().serializeNBT();
        ws.setTag("eight", airGhost("eight"));
        WarframeModules wm = new WarframeModules();
        wm.deserializeNBT(ws);
        h.assertTrue(wm.getEight().isEmpty() && !wm.isUnreadable(7), "air 的战甲槽是空的、不锁");

        RequiemWeaponTableMenu wt = open(p, 2);
        wt.getSlot(WEAPON_SLOT).putStack(weaponWith(airGhost("card")));
        ItemStack second = module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "reach", "attackRange");
        h.assertTrue(!wt.isSlotUnreadable(0) && wt.getSlot(0).isItemValid(second), "武器上 air 的那格不锁、能放");
        wt.onContainerClosed(p);
        p.openContainer = p.inventoryContainer;
        h.assertTrue(inbox(p).hasNoTags(), "air 的条目不该进收件箱：" + inbox(p));
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void bypassedLockGoesToInbox(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();

        NBTTagCompound saved = new RequiemCard().serializeNBT();
        saved.setTag("threeCard", ghost("card"));
        RequiemCard card = KuvaPlayerData.get().card(p);
        card.deserializeNBT(saved);
        card.setThreeCard(new ItemStack(KuvaLichItems.getRequiemCard(0)));
        h.assertTrue(!card.isCardUnreadable(2) && count(inbox(p), ghost("card")) == 1, "被挤掉的卡应当进收件箱：" + inbox(p));
        card.setThreeCard(new ItemStack(KuvaLichItems.getRequiemCard(1)));
        NBTTagCompound third = card.serializeNBT().getCompoundTag("threeCard");
        h.assertTrue(count(inbox(p), ghost("card")) == 1 && new ItemStack(third).getItem() == KuvaLichItems.getRequiemCard(1),
                "再换一次不该再进一份，卡槽存的是新卡：" + third);

        NBTTagCompound ws = new WarframeModules().serializeNBT();
        ws.setTag("eight", ghost("eight"));
        WarframeModules wm = KuvaPlayerData.get().modules(p);
        wm.deserializeNBT(ws);
        ItemStack mod = new ItemStack(KuvaLichItems.WARFRAME_COMMON_MODULE.get());
        AbstractModule.setType(mod, "vitality");
        AbstractModule.addAttributes(mod, "health", 0.4D);
        wm.setEight(mod);
        wm.setEight(mod.copy());
        NBTTagCompound eight = wm.serializeNBT().getCompoundTag("eight");
        h.assertTrue(!wm.isUnreadable(7) && count(inbox(p), ghost("eight")) == 1 && !eight.equals(ghost("eight")),
                "战甲槽被挤掉的应当进收件箱、只有一份：" + inbox(p));

        ItemStack weapon = weaponWith(ItemStack.EMPTY, ghost("weapon"));
        RequiemWeaponTableMenu wt = open(p, 1);
        wt.getSlot(WEAPON_SLOT).putStack(weapon);
        // 绕过 mayPlace 直接塞进锁着的格子，再改别的格子触发写回
        ItemStack second = module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "reach", "attackRange");
        wt.moduleHandler.setStackInSlot(1, second);
        wt.getSlot(2).putStack(module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage"));
        NBTTagList mods = modules(wt.weaponHandler.getStackInSlot(0));
        h.assertTrue(!wt.isSlotUnreadable(1) && new ItemStack(mods.getCompoundTagAt(1)).getItem() == second.getItem()
                && count(inbox(p), ghost("weapon")) == 1, "武器上被挤掉的卡应当进收件箱：" + mods + " / " + inbox(p));
        wt.onContainerClosed(p);
        p.openContainer = p.inventoryContainer;
        ItemStack back = find(p, Items.IRON_SWORD);
        h.assertTrue(count(modules(back), ghost("weapon")) == 0 && count(inbox(p), ghost("weapon")) == 1,
                "关界面以后原数据只在收件箱里有一份：" + modules(back));

        // 没绑玩家的只记日志，不出错
        RequiemCard loose = new RequiemCard();
        loose.deserializeNBT(saved);
        loose.setThreeCard(new ItemStack(KuvaLichItems.getRequiemCard(0)));
        h.assertTrue(!loose.isCardUnreadable(2) && count(inbox(p), ghost("card")) == 1, "没绑玩家的不往别人收件箱里放");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void resetClearsLockedCards(GameTestHelper h) {
        NBTTagCompound saved = new RequiemCard().serializeNBT();
        saved.setTag("oneCard", ghost("card"));
        RequiemCard card = new RequiemCard();
        card.deserializeNBT(saved);
        card.reset();
        h.assertTrue(!card.isCardUnreadable(0) && !card.serializeNBT().getCompoundTag("oneCard").equals(ghost("card")),
                "整套清零以后锁格也清掉");
        h.succeed();
    }

    // ==================== 工具 ====================

    /** 旧版存丢以后留下的样子：id 成了 air，数量和 tag 还在 */
    private static NBTTagCompound airGhost(String from) {
        NBTTagCompound tag = ghost(from);
        tag.setString("id", "minecraft:air");
        return tag;
    }

    private static NBTTagList inbox(EntityPlayerMP p) {
        return KuvaPlayerData.get().persistedRead(p).getCompoundTag(PlayerLedger.ROOT).getTagList("inbox", Constants.NBT.TAG_COMPOUND);
    }

    /** 附属模组的东西，模组没装：数量大于 0、id 认不出 */
    private static NBTTagCompound ghost(String from) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("id", "klmissingmod:relic");
        tag.setByte("Count", (byte) 2);
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("Power", 9);
        data.setString("From", from);
        tag.setTag("tag", data);
        return tag;
    }

    private static NBTTagCompound tagOf(ItemStack s) {
        if (!s.hasTagCompound()) {
            s.setTagCompound(new NBTTagCompound());
        }
        return s.getTagCompound();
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
        NBTTagCompound sub = new NBTTagCompound();
        sub.setDouble("damage", 1.0D);
        sub.setDouble("criticalStrikeProbability", 0.25D);
        NBTTagList list = new NBTTagList();
        for (Object o : slots) {
            list.appendTag(o instanceof ItemStack stack ? stack.writeToNBT(new NBTTagCompound()) : ((NBTTagCompound) o).copy());
        }
        while (list.tagCount() < 8) {
            list.appendTag(ItemStack.EMPTY.writeToNBT(new NBTTagCompound()));
        }
        sub.setTag("modules", list);
        tagOf(s).setTag(WEAPON_MODULES, sub);
        return s;
    }

    private static RequiemWeaponTableMenu open(EntityPlayerMP p, int windowId) {
        RequiemWeaponTableMenu wt = new RequiemWeaponTableMenu(windowId, p.inventory, p.world, new BlockPos(p));
        p.openContainer = wt;
        return wt;
    }

    private static NBTTagCompound base(ItemStack weapon) {
        return weapon.getTagCompound() == null ? new NBTTagCompound() : weapon.getTagCompound().getCompoundTag(WEAPON_MODULES);
    }

    private static NBTTagList modules(ItemStack weapon) {
        return base(weapon).getTagList("modules", Constants.NBT.TAG_COMPOUND);
    }

    private static int count(NBTTagList list, NBTTagCompound want) {
        int n = 0;
        for (int i = 0; i < list.tagCount(); i++) {
            if (list.getCompoundTagAt(i).equals(want)) {
                n++;
            }
        }
        return n;
    }

    private static ItemStack find(EntityPlayerMP p, Item item) {
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            if (p.inventory.getStackInSlot(i).getItem() == item) {
                return p.inventory.getStackInSlot(i);
            }
        }
        return ItemStack.EMPTY;
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
