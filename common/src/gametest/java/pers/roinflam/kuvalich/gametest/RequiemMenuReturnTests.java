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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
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

    private RequiemMenuReturnTests() {
    }

    // ==================== 换维度 ====================

    @GameTest(template = "empty", batch = BATCH_TRAVEL, timeoutTicks = 60)
    public static void travelReturnsEveryMenu(GameTestHelper h) {
        ServerLevel overworld = h.getLevel();
        ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        ServerLevel end = overworld.getServer().getLevel(Level.END);
        h.assertTrue(nether != null && end != null, "测试服应当有下界和末地");
        nether.getChunk(0, 0);
        Vec3 netherAt = new Vec3(0.5D, 100.0D, 0.5D);

        ItemStack a = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");
        ItemStack b = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "reach", "attackRange");
        ItemStack c = module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "true_steel", "meleeCriticalStrikeProbability");

        // 武器军械库：武器格 + 两张模组（写在武器 NBT 里），光标上一张
        ServerPlayer pw = KuvaTestKit.player(h);
        Vec3 from = pw.position();
        RequiemWeaponTableMenu wt = new RequiemWeaponTableMenu(1, pw.getInventory(), pw.level(), pw.blockPosition());
        pw.containerMenu = wt;
        wt.getSlot(WEAPON_SLOT).set(baseWeapon());
        wt.getSlot(0).set(a.copy());
        wt.getSlot(1).set(b.copy());
        wt.setCarried(c.copy());
        Map<Item, Integer> before = Map.of(Items.IRON_SWORD, 1, c.getItem(), 1);
        pw.teleportTo(nether, netherAt.x, netherAt.y, netherAt.z, 0.0F, 0.0F);
        h.assertTrue(pw.level() == nether && pw.containerMenu == pw.inventoryMenu, "武器军械库：到了下界、界面关了");
        assertSame(h, "武器军械库", before, owned(pw));
        ItemStack back = find(pw, Items.IRON_SWORD);
        h.assertTrue(moduleCount(back, h.getLevel().registryAccess()) == 2,
                "武器军械库：退回的武器上还带着两张模组，实际 " + moduleCount(back, h.getLevel().registryAccess()));

        // 安魂之铸：两个输入格，光标上一张卡
        ServerPlayer pr = KuvaTestKit.player(h);
        RequiemRecastMenu rc = new RequiemRecastMenu(1, pr.getInventory(), pr.level(), pr.blockPosition());
        pr.containerMenu = rc;
        rc.getSlot(0).set(card(0));
        rc.getSlot(1).set(a.copy());
        rc.setCarried(card(1));
        Map<Item, Integer> beforeR = Map.of(card(0).getItem(), 1, a.getItem(), 1, card(1).getItem(), 1);
        pr.teleportTo(nether, netherAt.x, netherAt.y, netherAt.z, 0.0F, 0.0F);
        h.assertTrue(pr.level() == nether && pr.containerMenu == pr.inventoryMenu, "安魂之铸：到了下界、界面关了");
        assertSame(h, "安魂之铸", beforeR, owned(pr));
        h.assertTrue(owned(pr).getOrDefault(KuvaLichItems.ENDO.get(), 0) == 0, "安魂之铸：分解预览的内融核心不退");

        // 安魂之融：物品格、材料格，光标上一组内融核心；走 changeDimension（去末地不用传送门入口）
        ServerPlayer pe = KuvaTestKit.player(h);
        RequiemEvolveMenu ev = new RequiemEvolveMenu(1, pe.getInventory(), pe.level(), pe.blockPosition());
        pe.containerMenu = ev;
        ev.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
        ev.getSlot(1).set(new ItemStack(KuvaLichItems.KUVA.get(), 12));
        ev.setCarried(new ItemStack(KuvaLichItems.ENDO.get(), 5));
        Map<Item, Integer> beforeE = Map.of(Items.DIAMOND_SWORD, 1, KuvaLichItems.KUVA.get(), 12, KuvaLichItems.ENDO.get(), 5);
        KuvaTestKit.toEnd(pe);
        h.assertTrue(pe.level() == end && pe.containerMenu == pe.inventoryMenu, "安魂之融：到了末地、界面关了");
        assertSame(h, "安魂之融", beforeE, owned(pe));

        // 灭骸之扉：卡格里那张一直在玩家数据里，光标上那张要回背包
        ServerPlayer pg = KuvaTestKit.player(h);
        RequiemGateMenu gm = new RequiemGateMenu(1, pg.getInventory(), pg.level(), pg.blockPosition());
        pg.containerMenu = gm;
        gm.getSlot(0).set(card(0));
        gm.setCarried(card(4));
        pg.teleportTo(nether, netherAt.x, netherAt.y, netherAt.z, 0.0F, 0.0F);
        h.assertTrue(pg.level() == nether && pg.containerMenu == pg.inventoryMenu, "灭骸之扉：到了下界、界面关了");
        RequiemCard rcard = KuvaPlayerData.get().card(pg);
        h.assertTrue(rcard != null && rcard.getOneCard().is(card(0).getItem()), "灭骸之扉：卡格里那张还在玩家数据里");
        assertSame(h, "灭骸之扉光标", Map.of(card(4).getItem(), 1), owned(pg));

        h.assertTrue(onGround(overworld, from) == 0, "原维度地上不该有东西，实际 " + onGround(overworld, from) + " 件");
        h.assertTrue(onGround(nether, netherAt) == 0, "下界落点地上不该有东西，实际 " + onGround(nether, netherAt) + " 件");
        h.assertTrue(onGround(end, pe.position()) == 0, "末地落点地上不该有东西");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void travelCancelledOrRepeated(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Vec3 at = p.position();
        RequiemWeaponTableMenu wt = new RequiemWeaponTableMenu(1, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = wt;
        wt.getSlot(WEAPON_SLOT).set(baseWeapon());
        wt.setCarried(new ItemStack(Items.DIRT, 7));

        EntityTravelToDimensionEvent stay = new EntityTravelToDimensionEvent(p, Level.NETHER);
        stay.setCanceled(true);
        RequiemMenuLogoutGuard.closeArmoryBeforeTravel(stay);
        h.assertTrue(p.containerMenu == wt && wt.getCarried().getCount() == 7 && wt.getSlot(WEAPON_SLOT).hasItem(),
                "前面已经被取消的不动");

        // 只发事件、不真的传送，等于在本模组之后被别的监听取消；同一 tick 再发一次也不能多退
        Services.testing().fireTravelToDimension(p, Level.NETHER);
        Services.testing().fireTravelToDimension(p, Level.NETHER);
        h.assertTrue(p.level() == h.getLevel() && p.containerMenu == p.inventoryMenu, "人还在原地，界面关了");
        assertSame(h, "取消 / 重复", Map.of(Items.IRON_SWORD, 1, Items.DIRT, 7), owned(p));
        h.assertTrue(onGround(h.getLevel(), at) == 0, "地上不该有东西");
        h.succeed();
    }

    // ==================== 灭骸之扉：不是安魂卡的 ====================

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void gateReturnsForeignItem(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);
        Vec3 at = p.position();
        RequiemGateMenu gm = new RequiemGateMenu(1, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = gm;
        // Slot.set 不过 mayPlace，等于别的模组直接往格子里写
        gm.getSlot(0).set(new ItemStack(Items.DIRT, 3));
        gm.getSlot(1).set(card(1));
        p.closeContainer();
        RequiemCard rcard = KuvaPlayerData.get().card(p);
        h.assertTrue(rcard != null && rcard.getOneCard().isEmpty() && rcard.getTwoCard().is(card(1).getItem()),
                "泥土不进玩家数据，卡照常存");
        assertSame(h, "关界面", Map.of(Items.DIRT, 3), owned(p));
        h.assertTrue(onGround(h.getLevel(), at) == 0, "关界面：地上不该有东西");

        // 背包满时下线：进待领取
        ServerPlayer q = KuvaTestKit.player(h);
        fill(q);
        RequiemGateMenu qm = new RequiemGateMenu(1, q.getInventory(), q.level(), q.blockPosition());
        q.containerMenu = qm;
        qm.getSlot(2).set(new ItemStack(Items.DIRT, 5));
        h.getLevel().getServer().getPlayerList().remove(q);
        int inbox = 0;
        for (ItemStack s : PlayerLedger.getInbox(q)) {
            if (s.is(Items.DIRT)) {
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
        ServerPlayer p = KuvaTestKit.player(h);
        Vec3 at = p.position();
        RequiemWarframeTableMenu menu = new RequiemWarframeTableMenu(1, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = menu;
        menu.getSlot(0).set(new ItemStack(Items.DIRT, 2));
        WarframeModules wm = KuvaPlayerData.get().modules(p);
        h.assertTrue(!menu.getSlot(0).hasItem() && wm != null && wm.getOne().isEmpty(), "格子和玩家数据里都不留");
        assertSame(h, "放进去", Map.of(Items.DIRT, 2), owned(p));
        p.closeContainer();
        RequiemWarframeTableMenu again = new RequiemWarframeTableMenu(2, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = again;
        h.assertTrue(!again.getSlot(0).hasItem(), "再开也不会冒出来");
        p.closeContainer();
        assertSame(h, "再开再关", Map.of(Items.DIRT, 2), owned(p));
        h.assertTrue(onGround(h.getLevel(), at) == 0, "地上不该有东西");
        h.succeed();
    }

    // ==================== 武器军械库：武器格只放一件 ====================

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 40)
    public static void weaponSlotHoldsOne(GameTestHelper h) {
        ServerPlayer p = KuvaTestKit.player(h);

        RequiemWeaponTableMenu wt = reopenWithSticks(p, 1);
        wt.clicked(WEAPON_INV, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(wt.getSlot(WEAPON_SLOT).getItem().getCount() == 1 && p.getInventory().getItem(0).getCount() == 3,
                "Shift 移入只进一件：格里 " + wt.getSlot(WEAPON_SLOT).getItem().getCount() + "，背包 " + p.getInventory().getItem(0).getCount());
        wt.clicked(WEAPON_INV, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(wt.getSlot(WEAPON_SLOT).getItem().getCount() == 1, "已经有一件时 Shift 叠不上去");
        p.closeContainer();
        h.assertTrue(p.getInventory().countItem(Items.STICK) == 4, "Shift：关界面后四件都在，实际 " + p.getInventory().countItem(Items.STICK));

        wt = reopenWithSticks(p, 2);
        wt.clicked(WEAPON_INV, 0, ClickType.PICKUP, p);
        wt.clicked(WEAPON_SLOT, 0, ClickType.PICKUP, p);
        h.assertTrue(wt.getSlot(WEAPON_SLOT).getItem().getCount() == 1 && wt.getCarried().getCount() == 3,
                "左键整组放只进一件，光标剩 " + wt.getCarried().getCount());
        wt.clicked(WEAPON_INV, 0, ClickType.PICKUP, p);
        p.closeContainer();
        h.assertTrue(p.getInventory().countItem(Items.STICK) == 4, "左键：关界面后四件都在，实际 " + p.getInventory().countItem(Items.STICK));

        wt = reopenWithSticks(p, 3);
        wt.clicked(WEAPON_SLOT, 0, ClickType.SWAP, p);
        h.assertTrue(wt.getSlot(WEAPON_SLOT).getItem().getCount() == 1 && p.getInventory().getItem(0).getCount() == 3,
                "数字键换入只进一件，实际 " + wt.getSlot(WEAPON_SLOT).getItem().getCount());
        p.closeContainer();
        h.assertTrue(p.getInventory().countItem(Items.STICK) == 4, "数字键：关界面后四件都在，实际 " + p.getInventory().countItem(Items.STICK));
        h.succeed();
    }

    /** 背包清空，快捷栏 0 放一组 4 件，开武器军械库 */
    private static RequiemWeaponTableMenu reopenWithSticks(ServerPlayer p, int windowId) {
        p.getInventory().clearContent();
        p.getInventory().setItem(0, stackableBase(4));
        RequiemWeaponTableMenu wt = new RequiemWeaponTableMenu(windowId, p.getInventory(), p.level(), p.blockPosition());
        p.containerMenu = wt;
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
        CompoundTag base = new CompoundTag();
        base.putDouble("damage", 1.0D);
        KuvaItemData.update(s, t -> t.put(WEAPON_MODULES, base));
        return s;
    }

    /** 能叠的、带基础面板标签的东西（正常拿不到，别的模组的物品可能有） */
    private static ItemStack stackableBase(int n) {
        ItemStack s = new ItemStack(Items.STICK, n);
        CompoundTag base = new CompoundTag();
        base.putDouble("damage", 1.0D);
        KuvaItemData.update(s, t -> t.put(WEAPON_MODULES, base));
        return s;
    }

    private static int moduleCount(ItemStack weapon, HolderLookup.Provider regs) {
        int n = 0;
        for (var slot : KuvaItemData.readStacks(weapon, WEAPON_MODULES, "modules", regs)) {
            if (!slot.stack().isEmpty()) {
                n++;
            }
        }
        return n;
    }

    private static void fill(ServerPlayer p) {
        for (int i = 0; i < 36; i++) {
            p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        }
        p.getInventory().setItem(40, new ItemStack(Items.STONE, 64));
    }

    private static ItemStack find(ServerPlayer p, Item item) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).is(item)) {
                return p.getInventory().getItem(i);
            }
        }
        return ItemStack.EMPTY;
    }

    /** 背包 + 光标 + 待领取，按物品数件数（石头是填背包用的，冒险指南是进服发的，都不算） */
    private static Map<Item, Integer> owned(ServerPlayer p) {
        Map<Item, Integer> m = new HashMap<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            add(m, p.getInventory().getItem(i));
        }
        add(m, p.containerMenu.getCarried());
        for (ItemStack s : PlayerLedger.getInbox(p)) {
            add(m, s);
        }
        return m;
    }

    private static void add(Map<Item, Integer> m, ItemStack s) {
        if (!s.isEmpty() && !s.is(Items.STONE) && !s.is(KuvaLichItems.KUVALICH_GUIDE.get())) {
            m.merge(s.getItem(), s.getCount(), Integer::sum);
        }
    }

    private static void assertSame(GameTestHelper h, String what, Map<Item, Integer> want, Map<Item, Integer> got) {
        h.assertTrue(new HashMap<>(want).equals(got), what + "：件数应当是 " + want + "，实际 " + got);
    }

    private static final Set<Item> IGNORED_ON_GROUND = Set.of(Items.STONE);

    // 前面批次打死奴仆随机掉的赤毒会留在场地边上，落进 8 格内就误报；这里的测试最长 60 tick，比它老的不是这次掉的
    private static final int LEFTOVER_AGE = 200;

    private static int onGround(ServerLevel level, Vec3 at) {
        int n = 0;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(8.0D))) {
            if (!IGNORED_ON_GROUND.contains(e.getItem().getItem()) && e.getAge() <= LEFTOVER_AGE) {
                n += e.getItem().getCount();
            }
        }
        return n;
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = BATCH_TRAVEL)
    public static void afterTravel(ServerLevel level) {
        KuvaTestKit.afterBatch(level);
    }
}
