package pers.roinflam.kuvalich.gametest;

import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.ServerSafe;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTBase;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemEvolveMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemGateMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemMenuLogoutGuard;
import pers.roinflam.kuvalich.world.inventory.RequiemRecastMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWeaponTableMenu;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 安魂界面往回退东西的几条边路：开着界面换维度、扉和战甲军械库里被别的模组塞进不认识的东西、武器格放可叠物品。
 * 每条都数一遍件数：背包 + 光标 + 待领取（+ 玩家数据里的卡 / 模组），地上不许有。
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RequiemMenuReturnTests {

    private static final String BATCH = "kl_menu_return";
    // 传送会把玩家带出测试场地，单独一个 batch
    private static final String BATCH_TRAVEL = "kl_menu_return_travel";
    private static final String WEAPON_MODULES = Reference.MOD_ID + "_weaponModules";
    private static final int WEAPON_SLOT = 8;
    private static final int WEAPON_INV = 9;

    // 1.12.2 的维度是整数编号，原版物品里没有泥土、石头这两个方块物品的常量
    private static final int NETHER = -1;
    private static final int END = 1;
    private static final Item DIRT = Item.getItemFromBlock(Blocks.DIRT);
    private static final Item STONE = Item.getItemFromBlock(Blocks.STONE);

    private RequiemMenuReturnTests() {
    }

    // 1.20.1 的 teleportTo 直接落在给定坐标；1.12.2 走 changeDimension，落点由传送器指定，不去找传送门
    private static void travel(EntityPlayerMP p, int dimension, Vec3d at) {
        ITeleporter teleporter = (world, entity, yaw) -> entity.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);
        p.changeDimension(dimension, teleporter);
    }

    private static int countItem(IInventory inventory, Item item) {
        int n = 0;
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            ItemStack s = inventory.getStackInSlot(i);
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        return n;
    }

    // ==================== 换维度 ====================

    @GameTest(template = "empty", batch = BATCH_TRAVEL, timeoutTicks = 60)
    public static void travelReturnsEveryMenu(GameTestHelper h) {
        WorldServer overworld = h.getLevel();
        WorldServer nether = overworld.getMinecraftServer().getWorld(NETHER);
        WorldServer end = overworld.getMinecraftServer().getWorld(END);
        h.assertTrue(nether != null && end != null, "测试服应当有下界和末地");
        nether.getChunkFromChunkCoords(0, 0);
        Vec3d netherAt = new Vec3d(0.5D, 100.0D, 0.5D);

        ItemStack a = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");
        ItemStack b = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "reach", "attackRange");
        ItemStack c = module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "true_steel", "meleeCriticalStrikeProbability");

        // 武器军械库：武器格 + 两张模组（写在武器 NBT 里），光标上一张
        EntityPlayerMP pw = KuvaTestKit.player(h);
        Vec3d from = pw.getPositionVector();
        RequiemWeaponTableMenu wt = new RequiemWeaponTableMenu(1, pw.inventory, pw.world, new BlockPos(pw));
        pw.openContainer = wt;
        wt.getSlot(WEAPON_SLOT).putStack(baseWeapon());
        wt.getSlot(0).putStack(a.copy());
        wt.getSlot(1).putStack(b.copy());
        pw.inventory.setItemStack(c.copy());
        Map<Item, Integer> before = Compat.mapOf(Items.IRON_SWORD, 1, c.getItem(), 1);
        travel(pw, NETHER, netherAt);
        h.assertTrue(pw.world == nether && pw.openContainer == pw.inventoryContainer, "武器军械库：到了下界、界面关了");
        assertSame(h, "武器军械库", before, owned(pw));
        ItemStack back = find(pw, Items.IRON_SWORD);
        h.assertTrue(moduleCount(back) == 2,
                "武器军械库：退回的武器上还带着两张模组，实际 " + moduleCount(back));

        // 安魂之铸：两个输入格，光标上一张卡
        EntityPlayerMP pr = KuvaTestKit.player(h);
        RequiemRecastMenu rc = new RequiemRecastMenu(1, pr.inventory, pr.world, new BlockPos(pr));
        pr.openContainer = rc;
        rc.getSlot(0).putStack(card(0));
        rc.getSlot(1).putStack(a.copy());
        pr.inventory.setItemStack(card(1));
        Map<Item, Integer> beforeR = Compat.mapOf(card(0).getItem(), 1, a.getItem(), 1, card(1).getItem(), 1);
        travel(pr, NETHER, netherAt);
        h.assertTrue(pr.world == nether && pr.openContainer == pr.inventoryContainer, "安魂之铸：到了下界、界面关了");
        assertSame(h, "安魂之铸", beforeR, owned(pr));
        h.assertTrue(owned(pr).getOrDefault(KuvaLichItems.ENDO.get(), 0) == 0, "安魂之铸：分解预览的内融核心不退");

        // 安魂之融：物品格、材料格，光标上一组内融核心；走 changeDimension（去末地不用传送门入口）
        EntityPlayerMP pe = KuvaTestKit.player(h);
        RequiemEvolveMenu ev = new RequiemEvolveMenu(1, pe.inventory, pe.world, new BlockPos(pe));
        pe.openContainer = ev;
        ev.getSlot(0).putStack(new ItemStack(Items.DIAMOND_SWORD));
        ev.getSlot(1).putStack(new ItemStack(KuvaLichItems.KUVA.get(), 12));
        pe.inventory.setItemStack(new ItemStack(KuvaLichItems.ENDO.get(), 5));
        Map<Item, Integer> beforeE = Compat.mapOf(Items.DIAMOND_SWORD, 1, KuvaLichItems.KUVA.get(), 12, KuvaLichItems.ENDO.get(), 5);
        travel(pe, END, new Vec3d(0.5D, 100.0D, 0.5D));
        h.assertTrue(pe.world == end && pe.openContainer == pe.inventoryContainer, "安魂之融：到了末地、界面关了");
        assertSame(h, "安魂之融", beforeE, owned(pe));

        // 灭骸之扉：卡格里那张一直在玩家数据里，光标上那张要回背包
        EntityPlayerMP pg = KuvaTestKit.player(h);
        RequiemGateMenu gm = new RequiemGateMenu(1, pg.inventory, pg.world, new BlockPos(pg));
        pg.openContainer = gm;
        gm.getSlot(0).putStack(card(0));
        pg.inventory.setItemStack(card(4));
        travel(pg, NETHER, netherAt);
        h.assertTrue(pg.world == nether && pg.openContainer == pg.inventoryContainer, "灭骸之扉：到了下界、界面关了");
        RequiemCard rcard = KuvaPlayerData.get().card(pg);
        h.assertTrue(rcard != null && rcard.getOneCard().getItem() == card(0).getItem(), "灭骸之扉：卡格里那张还在玩家数据里");
        assertSame(h, "灭骸之扉光标", Compat.mapOf(card(4).getItem(), 1), owned(pg));

        h.assertTrue(onGround(overworld, from) == 0, "原维度地上不该有东西，实际 " + onGround(overworld, from) + " 件");
        h.assertTrue(onGround(nether, netherAt) == 0, "下界落点地上不该有东西，实际 " + onGround(nether, netherAt) + " 件");
        h.assertTrue(onGround(end, pe.getPositionVector()) == 0, "末地落点地上不该有东西");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void travelCancelledOrRepeated(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        Vec3d at = p.getPositionVector();
        RequiemWeaponTableMenu wt = new RequiemWeaponTableMenu(1, p.inventory, p.world, new BlockPos(p));
        p.openContainer = wt;
        wt.getSlot(WEAPON_SLOT).putStack(baseWeapon());
        p.inventory.setItemStack(new ItemStack(DIRT, 7));

        EntityTravelToDimensionEvent stay = new EntityTravelToDimensionEvent(p, NETHER);
        stay.setCanceled(true);
        RequiemMenuLogoutGuard.closeArmoryBeforeTravel(stay);
        h.assertTrue(p.openContainer == wt && p.inventory.getItemStack().getCount() == 7 && wt.getSlot(WEAPON_SLOT).getHasStack(),
                "前面已经被取消的不动");

        // 只发事件、不真的传送，等于在本模组之后被别的监听取消；同一 tick 再发一次也不能多退
        Services.testing().fireTravelToDimension(p, NETHER);
        Services.testing().fireTravelToDimension(p, NETHER);
        h.assertTrue(p.world == h.getLevel() && p.openContainer == p.inventoryContainer, "人还在原地，界面关了");
        assertSame(h, "取消 / 重复", Compat.mapOf(Items.IRON_SWORD, 1, DIRT, 7), owned(p));
        h.assertTrue(onGround(h.getLevel(), at) == 0, "地上不该有东西");
        h.succeed();
    }

    // ==================== 灭骸之扉：不是安魂卡的 ====================

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void gateReturnsForeignItem(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        Vec3d at = p.getPositionVector();
        RequiemGateMenu gm = new RequiemGateMenu(1, p.inventory, p.world, new BlockPos(p));
        p.openContainer = gm;
        // Slot.set 不过 mayPlace，等于别的模组直接往格子里写
        gm.getSlot(0).putStack(new ItemStack(DIRT, 3));
        gm.getSlot(1).putStack(card(1));
        p.closeScreen();
        RequiemCard rcard = KuvaPlayerData.get().card(p);
        h.assertTrue(rcard != null && rcard.getOneCard().isEmpty() && rcard.getTwoCard().getItem() == card(1).getItem(),
                "泥土不进玩家数据，卡照常存");
        assertSame(h, "关界面", Compat.mapOf(DIRT, 3), owned(p));
        h.assertTrue(onGround(h.getLevel(), at) == 0, "关界面：地上不该有东西");

        // 背包满时下线：进待领取
        EntityPlayerMP q = KuvaTestKit.player(h);
        fill(q);
        RequiemGateMenu qm = new RequiemGateMenu(1, q.inventory, q.world, new BlockPos(q));
        q.openContainer = qm;
        qm.getSlot(2).putStack(new ItemStack(DIRT, 5));
        h.getLevel().getMinecraftServer().getPlayerList().playerLoggedOut(q);
        int inbox = 0;
        for (ItemStack s : PlayerLedger.getInbox(q)) {
            if (s.getItem() == DIRT) {
                inbox += s.getCount();
            }
        }
        h.assertTrue(inbox == 5, "背包满时下线：5 块泥土进待领取，实际 " + inbox);
        h.assertTrue(onGround(h.getLevel(), at) == 0, "下线：地上不该有东西");
        h.succeed();
    }

    // ==================== 战甲军械库：不是战甲模组的 ====================

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void warframeReturnsForeignItem(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        Vec3d at = p.getPositionVector();
        RequiemWarframeTableMenu menu = new RequiemWarframeTableMenu(1, p.inventory, p.world, new BlockPos(p));
        p.openContainer = menu;
        menu.getSlot(0).putStack(new ItemStack(DIRT, 2));
        WarframeModules wm = KuvaPlayerData.get().modules(p);
        h.assertTrue(!menu.getSlot(0).getHasStack() && wm != null && wm.getOne().isEmpty(), "格子和玩家数据里都不留");
        assertSame(h, "放进去", Compat.mapOf(DIRT, 2), owned(p));
        p.closeScreen();
        RequiemWarframeTableMenu again = new RequiemWarframeTableMenu(2, p.inventory, p.world, new BlockPos(p));
        p.openContainer = again;
        h.assertTrue(!again.getSlot(0).getHasStack(), "再开也不会冒出来");
        p.closeScreen();
        assertSame(h, "再开再关", Compat.mapOf(DIRT, 2), owned(p));
        h.assertTrue(onGround(h.getLevel(), at) == 0, "地上不该有东西");
        h.succeed();
    }

    // ==================== 武器军械库：武器格只放一件 ====================

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void weaponSlotHoldsOne(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);

        RequiemWeaponTableMenu wt = reopenWithSticks(p, 1);
        wt.slotClick(WEAPON_INV, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(wt.getSlot(WEAPON_SLOT).getStack().getCount() == 1 && p.inventory.getStackInSlot(0).getCount() == 3,
                "Shift 移入只进一件：格里 " + wt.getSlot(WEAPON_SLOT).getStack().getCount() + "，背包 " + p.inventory.getStackInSlot(0).getCount());
        wt.slotClick(WEAPON_INV, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(wt.getSlot(WEAPON_SLOT).getStack().getCount() == 1, "已经有一件时 Shift 叠不上去");
        p.closeScreen();
        h.assertTrue(countItem(p.inventory, Items.STICK) == 4, "Shift：关界面后四件都在，实际 " + countItem(p.inventory, Items.STICK));

        wt = reopenWithSticks(p, 2);
        wt.slotClick(WEAPON_INV, 0, ClickType.PICKUP, p);
        wt.slotClick(WEAPON_SLOT, 0, ClickType.PICKUP, p);
        h.assertTrue(wt.getSlot(WEAPON_SLOT).getStack().getCount() == 1 && p.inventory.getItemStack().getCount() == 3,
                "左键整组放只进一件，光标剩 " + p.inventory.getItemStack().getCount());
        wt.slotClick(WEAPON_INV, 0, ClickType.PICKUP, p);
        p.closeScreen();
        h.assertTrue(countItem(p.inventory, Items.STICK) == 4, "左键：关界面后四件都在，实际 " + countItem(p.inventory, Items.STICK));

        wt = reopenWithSticks(p, 3);
        wt.slotClick(WEAPON_SLOT, 0, ClickType.SWAP, p);
        h.assertTrue(wt.getSlot(WEAPON_SLOT).getStack().getCount() == 1 && p.inventory.getStackInSlot(0).getCount() == 3,
                "数字键换入只进一件，实际 " + wt.getSlot(WEAPON_SLOT).getStack().getCount());
        p.closeScreen();
        h.assertTrue(countItem(p.inventory, Items.STICK) == 4, "数字键：关界面后四件都在，实际 " + countItem(p.inventory, Items.STICK));
        h.succeed();
    }

    /** 背包清空，快捷栏 0 放一组 4 件，开武器军械库 */
    private static RequiemWeaponTableMenu reopenWithSticks(EntityPlayerMP p, int windowId) {
        p.inventory.clear();
        p.inventory.setInventorySlotContents(0, stackableBase(4));
        RequiemWeaponTableMenu wt = new RequiemWeaponTableMenu(windowId, p.inventory, p.world, new BlockPos(p));
        p.openContainer = wt;
        return wt;
    }

    // ==================== 工具 ====================

    private static ItemStack card(int id) {
        return new ItemStack(KuvaLichItems.getRequiemCard(id));
    }

    private static ItemStack module(Item item, String type, String attribute) {
        ItemStack s = new ItemStack(item);
        AbstractModule.setType(s, type);
        AbstractModule.addAttributes(s, attribute, 1.2D);
        return s;
    }

    private static ItemStack baseWeapon() {
        ItemStack s = new ItemStack(Items.IRON_SWORD);
        NBTTagCompound base = new NBTTagCompound();
        base.setDouble("damage", 1.0D);
        KuvaItemData.update(s, t -> t.setTag(WEAPON_MODULES, base));
        return s;
    }

    /** 能叠的、带基础面板标签的东西（正常拿不到，别的模组的物品可能有） */
    private static ItemStack stackableBase(int n) {
        ItemStack s = new ItemStack(Items.STICK, n);
        NBTTagCompound base = new NBTTagCompound();
        base.setDouble("damage", 1.0D);
        KuvaItemData.update(s, t -> t.setTag(WEAPON_MODULES, base));
        return s;
    }

    private static int moduleCount(ItemStack weapon) {
        int n = 0;
        for (var slot : KuvaItemData.readStacks(weapon, WEAPON_MODULES, "modules")) {
            if (!slot.stack().isEmpty()) {
                n++;
            }
        }
        return n;
    }

    private static void fill(EntityPlayerMP p) {
        for (int i = 0; i < 36; i++) {
            p.inventory.setInventorySlotContents(i, new ItemStack(STONE, 64));
        }
        p.inventory.setInventorySlotContents(40, new ItemStack(STONE, 64));
    }

    private static ItemStack find(EntityPlayerMP p, Item item) {
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            if (p.inventory.getStackInSlot(i).getItem() == item) {
                return p.inventory.getStackInSlot(i);
            }
        }
        return ItemStack.EMPTY;
    }

    /** 背包 + 光标 + 待领取，按物品数件数（石头是填背包用的，冒险指南是进服发的，都不算） */
    private static Map<Item, Integer> owned(EntityPlayerMP p) {
        Map<Item, Integer> m = new HashMap<>();
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            add(m, p.inventory.getStackInSlot(i));
        }
        add(m, p.inventory.getItemStack());
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            add(m, s);
        }
        return m;
    }

    private static void add(Map<Item, Integer> m, ItemStack s) {
        if (!s.isEmpty() && s.getItem() != STONE && s.getItem() != KuvaLichItems.KUVALICH_GUIDE.get()) {
            m.merge(s.getItem(), s.getCount(), Integer::sum);
        }
    }

    private static void assertSame(GameTestHelper h, String what, Map<Item, Integer> want, Map<Item, Integer> got) {
        h.assertTrue(new HashMap<>(want).equals(got), what + "：件数应当是 " + want + "，实际 " + got);
    }

    private static final Set<Item> IGNORED_ON_GROUND = Compat.setOf(STONE);

    // 前面批次打死奴仆随机掉的赤毒会留在场地边上，落进 8 格内就误报；这里的测试最长 60 tick，比它老的不是这次掉的
    private static final int LEFTOVER_AGE = 200;

    private static int onGround(WorldServer level, Vec3d at) {
        int n = 0;
        for (EntityItem e : level.getEntitiesWithinAABB(EntityItem.class, ServerSafe.box(at, at).grow(8.0D))) {
            if (!IGNORED_ON_GROUND.contains(e.getItem().getItem()) && ServerSafe.age(e) <= LEFTOVER_AGE) {
                n += e.getItem().getCount();
            }
        }
        return n;
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = BATCH_TRAVEL)
    public static void afterTravel(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
