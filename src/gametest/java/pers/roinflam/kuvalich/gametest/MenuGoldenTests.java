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
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.base.item.AbstractRequiemCard;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.module.level.ModuleLevelHelper;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemEvolveMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemGateMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemRecastMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;
import pers.roinflam.kuvalich.world.inventory.RequiemWeaponTableMenu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 五个安魂界面的点击基准：每个界面一组固定脚本，每步之后把界面格子、背包、光标、待领取、地上的掉落和相关能力写进
 * {@code MenuGolden_<界面>}。拍的是现在的行为，以后换掉 ItemStackHandler / SlotItemHandler 重跑，文本要逐字相同。
 * 除了物品总数守恒，别的都不断言。
 *
 * <p>整组在同一 tick 里跑完，中间不过 tick：玩家不 tick 就不会捡东西、不会触发投递，掉落物也不会动。
 * 每次点击走 {@link #clickSynced}：照服务端处理点击包那样，对上了才调一次 detectAndSendChanges，铸、融的预览就是在那里出来的。
 * 铸三张安魂卡、融的裂罅碎片开光会掷骰（RandomUtil 设不了种子），那两段只写件数和物品 id。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MenuGoldenTests {

    private static final String GATE = "kl_menu_golden_gate";
    private static final String RECAST = "kl_menu_golden_recast";
    private static final String EVOLVE = "kl_menu_golden_evolve";
    private static final String WEAPON = "kl_menu_golden_weapon";
    private static final String WARFRAME = "kl_menu_golden_warframe";

    // 赤毒、裂罅碎片是 GeckoLib 物品，播过动画就带上一个全服自增的编号，两次跑不一样
    private static final Set<String> UNSTABLE_KEYS = Compat.setOf("GeckoLibID");
    private static final String WEAPON_MODULES = Reference.MOD_ID + "_weaponModules";
    private static final String CARD_KIND = "安魂卡";

    private static final int KHRA = 0;
    private static final int JAHU = 1;
    private static final int NETRA = 4;
    private static final int VOME = 5;
    private static final int XATA = 6;

    // 1.12.2 的原版物品里没有泥土的常量
    private static final Item DIRT = Item.getItemFromBlock(Blocks.DIRT);

    private MenuGoldenTests() {
    }

    /**
     * 对上了才同步：服务端处理点击包时，客户端预测的结果和服务端算出来的一致，才会补一次
     * detectAndSendChanges。金样里没有客户端，当作永远一致。
     */
    public static ItemStack clickSynced(Container menu, EntityPlayerMP p, int slot, int button, ClickType type) {
        ItemStack result = menu.slotClick(slot, button, type, p);
        if (p.openContainer == menu) {
            menu.detectAndSendChanges();
        }
        return result;
    }

    /**
     * 对不上：1.12.2 在预测和结果不一致时不做同步，只整窗重发。这里什么都不补，
     * 两次点击之间界面不会再广播，用来查「改过的客户端连发点击」拿旧预览的口子。
     */
    public static ItemStack clickUnsynced(Container menu, EntityPlayerMP p, int slot, int button, ClickType type) {
        return menu.slotClick(slot, button, type, p);
    }

    // ==================== 灭骸之扉 ====================

    @GameTest(template = "empty", batch = GATE, timeoutTicks = 200)
    public static void gateGolden(GameTestHelper h) {
        Run r = new Run(h, GATE_KIND, "MenuGolden_Gate");
        try {
            EntityPlayerMP p = r.newPlayer("玩家A");
            InventoryPlayer inv = p.inventory;

            r.begin("放入、取出、Shift 点击");
            inv.setInventorySlotContents(0, card(KHRA));
            inv.setInventorySlotContents(1, card(JAHU));
            inv.setInventorySlotContents(2, card(NETRA));
            inv.setInventorySlotContents(3, dirt(16));
            r.open();
            r.baseline();
            r.pick("拿起快捷栏 0 的 Khra", r.inv(0));
            r.pick("放进卡槽 0", 0);
            r.pick("从卡槽 0 拿起", 0);
            r.pick("放到背包 12", r.inv(12));
            r.pick("拿起泥土", r.inv(3));
            r.pick("泥土点卡槽 1", 1);
            r.pick("泥土放回快捷栏 3", r.inv(3));
            r.shift("Shift 快捷栏 1", r.inv(1));
            r.shift("Shift 快捷栏 2", r.inv(2));
            r.shift("Shift 卡槽 0", 0);
            r.close();
            r.reopen();
            r.close();
            r.end();

            r.begin("拖拽分堆");
            inv.setInventorySlotContents(0, card(NETRA));
            inv.setInventorySlotContents(1, dirt(30));
            r.open();
            r.baseline();
            r.pick("拿起 Netra", r.inv(0));
            r.drag("左键拖过卡槽 0、1、2", 0, 0, 1, 2);
            r.pick("拿起 30 泥土", r.inv(1));
            r.drag("左键拖过背包 20、21、22 和卡槽 1", 0, r.inv(20), r.inv(21), r.inv(22), 1);
            r.pick("拿起背包 20 的泥土", r.inv(20));
            r.drag("右键拖过背包 23、24、25", 1, r.inv(23), r.inv(24), r.inv(25));
            r.pick("剩下的放到背包 26", r.inv(26));
            r.close();
            r.end();

            r.begin("数字键交换");
            inv.setInventorySlotContents(0, card(VOME));
            inv.setInventorySlotContents(2, card(XATA));
            inv.setInventorySlotContents(40, card(KHRA));
            requiem(p).setTwoCard(card(JAHU));
            r.open();
            r.baseline();
            r.swap("数字键 1 对卡槽 0", 0, 0);
            r.swap("数字键 3 对卡槽 1", 1, 2);
            r.swap("数字键 6 对卡槽 1", 1, 5);
            r.swap("副手键对卡槽 2", 2, 40);
            r.swap("数字键 3 对卡槽 0", 0, 2);
            r.close();
            r.end();

            r.begin("双击收集");
            inv.setInventorySlotContents(0, dirt(10));
            inv.setInventorySlotContents(5, dirt(20));
            inv.setInventorySlotContents(14, dirt(30));
            inv.setInventorySlotContents(20, dirt(64));
            inv.setInventorySlotContents(1, card(KHRA));
            r.open();
            r.baseline();
            r.pick("拿起快捷栏 0 的泥土", r.inv(0));
            r.collect("双击快捷栏 0", r.inv(0));
            r.pick("放回快捷栏 0", r.inv(0));
            r.pick("拿起 Khra", r.inv(1));
            r.collect("双击快捷栏 1", r.inv(1));
            r.pick("放进卡槽 0", 0);
            r.close();
            r.end();

            r.begin("带着光标关界面");
            inv.setInventorySlotContents(0, card(KHRA));
            inv.setInventorySlotContents(1, card(JAHU));
            r.open();
            r.baseline();
            r.pick("拿起 Khra", r.inv(0));
            r.pick("放进卡槽 1", 1);
            r.pick("拿起 Jahu", r.inv(1));
            r.close("光标拿着 Jahu 关界面");
            r.reopen();
            r.close();
            r.end();

            r.begin("背包满时关界面");
            requiem(p).setOneCard(card(NETRA));
            r.fill();
            r.open();
            r.carry(card(KHRA));
            r.baseline();
            r.close("背包满、光标拿着 Khra 关界面");
            r.end();

            r.begin("开着界面下线");
            requiem(p).setTwoCard(card(VOME));
            r.fill();
            r.open();
            r.carry(card(XATA));
            r.baseline();
            r.logout();
            r.end();

            EntityPlayerMP q = r.newPlayer("玩家B");
            r.begin("开着界面死亡");
            requiem(q).setOneCard(card(KHRA));
            q.inventory.setInventorySlotContents(0, card(JAHU));
            q.inventory.setInventorySlotContents(1, dirt(64));
            r.open();
            r.carry(card(NETRA));
            r.baseline();
            r.die();
            r.end();
        } finally {
            r.write();
        }
        h.succeed();
    }

    // ==================== 安魂之铸 ====================

    @GameTest(template = "empty", batch = RECAST, timeoutTicks = 200)
    public static void recastGolden(GameTestHelper h) {
        pinModuleLevels();
        Run r = new Run(h, RECAST_KIND, "MenuGolden_Recast");
        try {
            EntityPlayerMP p = r.newPlayer("玩家A");
            InventoryPlayer inv = p.inventory;
            ItemStack common = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");
            ItemStack uncommon = module(KuvaLichItems.ITEM_UNCOMMON_MODULE.get(), "reach", "attackRange");

            r.begin("放入、取出、Shift 点击");
            inv.setInventorySlotContents(0, card(KHRA));
            inv.setInventorySlotContents(1, card(JAHU));
            inv.setInventorySlotContents(2, uncommon.copy());
            inv.setInventorySlotContents(3, dirt(16));
            r.open();
            r.baseline();
            r.pick("拿起 Khra", r.inv(0));
            r.pick("放进输入 0", 0);
            r.pick("拿起泥土", r.inv(3));
            r.pick("泥土点输入 1", 1);
            r.pick("泥土放回快捷栏 3", r.inv(3));
            r.shift("Shift 快捷栏 1", r.inv(1));
            r.shift("Shift 快捷栏 2（两张卡一张模组）", r.inv(2));
            r.pick("从输入 0 拿起", 0);
            r.pick("放到背包 10", r.inv(10));
            r.shift("Shift 输入 1（只剩一张模组，出分解预览）", 1);
            r.shift("Shift 输入 2", 2);
            r.close();
            r.end();

            r.begin("拖拽分堆");
            inv.setInventorySlotContents(0, card(KHRA));
            inv.setInventorySlotContents(1, dirt(30));
            r.open();
            r.baseline();
            r.pick("拿起 Khra", r.inv(0));
            r.drag("左键拖过输入 0、1、2", 0, 0, 1, 2);
            r.pick("拿起 30 泥土", r.inv(1));
            r.drag("左键拖过背包 20、21、22 和输入 1", 0, r.inv(20), r.inv(21), r.inv(22), 1);
            r.pick("拿起背包 20 的泥土", r.inv(20));
            r.drag("右键拖过背包 23、24、25", 1, r.inv(23), r.inv(24), r.inv(25));
            r.pick("剩下的放到背包 26", r.inv(26));
            r.close();
            r.end();

            r.begin("数字键交换");
            inv.setInventorySlotContents(0, common.copy());
            inv.setInventorySlotContents(2, card(KHRA));
            inv.setInventorySlotContents(40, card(JAHU));
            r.open();
            r.baseline();
            r.swap("数字键 1 对输入 0（出分解预览）", 0, 0);
            r.swap("数字键 3 对输入 1", 1, 2);
            r.swap("副手键对输入 2", 2, 40);
            r.swap("数字键 3 对输入 0", 0, 2);
            r.close();
            r.end();

            r.begin("双击收集");
            inv.setInventorySlotContents(0, dirt(10));
            inv.setInventorySlotContents(5, dirt(20));
            inv.setInventorySlotContents(14, dirt(30));
            inv.setInventorySlotContents(20, dirt(64));
            inv.setInventorySlotContents(1, card(KHRA));
            r.open();
            r.baseline();
            r.pick("拿起快捷栏 0 的泥土", r.inv(0));
            r.collect("双击快捷栏 0", r.inv(0));
            r.pick("放回快捷栏 0", r.inv(0));
            r.pick("拿起 Khra", r.inv(1));
            r.collect("双击快捷栏 1", r.inv(1));
            r.pick("放进输入 0", 0);
            r.close();
            r.end();

            r.begin("带着光标关界面");
            inv.setInventorySlotContents(0, card(KHRA));
            inv.setInventorySlotContents(1, uncommon.copy());
            r.open();
            r.baseline();
            r.pick("拿起 Khra", r.inv(0));
            r.pick("放进输入 0", 0);
            r.pick("拿起模组", r.inv(1));
            r.close("光标拿着模组关界面");
            r.end();

            r.begin("背包满时关界面");
            r.open();
            r.put(0, card(KHRA));
            r.put(1, common.copy());
            r.fill();
            r.carry(card(JAHU));
            r.baseline();
            r.close("背包满、光标拿着 Jahu 关界面");
            r.end();

            r.begin("分解预览时关界面");
            inv.setInventorySlotContents(0, uncommon.copy());
            r.open();
            r.baseline();
            r.pick("拿起模组", r.inv(0));
            r.pick("放进输入 0", 0);
            r.close();
            r.end();

            r.begin("分解：取走内融核心");
            inv.setInventorySlotContents(0, uncommon.copy());
            r.open();
            r.baseline();
            r.pick("拿起模组", r.inv(0));
            r.pick("放进输入 0", 0);
            int beans = r.slot(3).getItem() == KuvaLichItems.ENDO.get() ? r.slot(3).getCount() : 0;
            h.assertTrue(beans > 0, "单放一张银卡应当出内融核心预览：" + r.slot(3));
            r.click("右键拿一半", 3, 1, ClickType.PICKUP);
            r.pick("放到背包 5", r.inv(5));
            r.pick("拿起剩下的", 3);
            r.pick("叠到背包 5", r.inv(5));
            r.close();
            r.end(Compat.mapOf(id(uncommon), -1, id(endo(1)), beans));

            r.beginMasked("三张安魂卡合成");
            inv.setInventorySlotContents(0, card(KHRA));
            inv.setInventorySlotContents(1, card(JAHU));
            inv.setInventorySlotContents(2, card(NETRA));
            r.open();
            r.baseline();
            r.shift("Shift 快捷栏 0", r.inv(0));
            r.shift("Shift 快捷栏 1", r.inv(1));
            r.shift("Shift 快捷栏 2（放齐当场合成）", r.inv(2));
            h.assertTrue(r.slot(0).isEmpty() && r.slot(1).isEmpty() && r.slot(2).isEmpty(), "三张放齐后输入格应当清空");
            h.assertTrue(r.slot(3).getItem() instanceof AbstractRequiemCard && r.slot(3).getCount() == 1,
                    "三张放齐后输出格应当是一张安魂卡：" + r.slot(3));
            r.pick("拿起产物", 3);
            r.pick("放到背包 5", r.inv(5));
            r.close();
            r.end(Compat.mapOf(CARD_KIND, -2));

            r.begin("开着界面下线");
            r.open();
            r.put(0, card(KHRA));
            r.put(1, common.copy());
            r.fill();
            r.carry(card(JAHU));
            r.baseline();
            r.logout();
            r.end();

            EntityPlayerMP q = r.newPlayer("玩家B");
            r.begin("开着界面死亡");
            q.inventory.setInventorySlotContents(0, dirt(64));
            r.open();
            r.put(0, card(KHRA));
            r.put(1, common.copy());
            r.carry(card(JAHU));
            r.baseline();
            r.die();
            r.end();
        } finally {
            r.write();
        }
        h.succeed();
    }

    // ==================== 安魂之融 ====================

    @GameTest(template = "empty", batch = EVOLVE, timeoutTicks = 200)
    public static void evolveGolden(GameTestHelper h) {
        pinModuleLevels();
        KuvaTestKit.override(ModConfig.KUVA_LICH.upgradeMultiplier, 0.1D);
        KuvaTestKit.override(ModConfig.KUVA_LICH.upgradeLimit, 9999);
        Run r = new Run(h, EVOLVE_KIND, "MenuGolden_Evolve");
        try {
            EntityPlayerMP p = r.newPlayer("玩家A");
            InventoryPlayer inv = p.inventory;
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            ItemStack fireSword = KuvaWeaponUtil.getItem(Items.DIAMOND_SWORD, "fire", 20);
            ItemStack iceSword = KuvaWeaponUtil.getItem(Items.DIAMOND_SWORD, "ice", 30);
            ItemStack mod = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");

            r.begin("放入、取出、Shift 点击");
            inv.setInventorySlotContents(0, sword.copy());
            inv.setInventorySlotContents(1, kuva(20));
            inv.setInventorySlotContents(2, endo(10));
            r.open();
            r.baseline();
            r.pick("拿起剑", r.inv(0));
            r.pick("放进物品格", 0);
            r.shift("Shift 赤毒", r.inv(1));
            r.shift("Shift 内融核心（材料格已有赤毒）", r.inv(2));
            r.pick("从材料格拿起", 1);
            r.pick("放到背包 10", r.inv(10));
            r.shift("Shift 背包 10", r.inv(10));
            r.shift("Shift 物品格", 0);
            r.shift("Shift 材料格", 1);
            r.close();
            r.end();

            r.begin("拖拽分堆");
            inv.setInventorySlotContents(0, kuva(30));
            inv.setInventorySlotContents(1, dirt(3));
            r.open();
            r.baseline();
            r.pick("拿起 30 赤毒", r.inv(0));
            r.drag("左键拖过物品格、材料格、背包 20、21", 0, 0, 1, r.inv(20), r.inv(21));
            r.pick("拿起 3 泥土", r.inv(1));
            r.drag("右键拖过物品格、背包 22、23", 1, 0, r.inv(22), r.inv(23));
            r.pick("剩下一块泥土点物品格", 0);
            r.close();
            r.end();

            r.begin("数字键交换");
            inv.setInventorySlotContents(0, sword.copy());
            inv.setInventorySlotContents(2, kuva(5));
            inv.setInventorySlotContents(40, endo(3));
            r.open();
            r.baseline();
            r.swap("数字键 1 对物品格", 0, 0);
            r.swap("数字键 3 对材料格", 1, 2);
            r.swap("副手键对材料格", 1, 40);
            r.swap("数字键 5 对物品格", 0, 4);
            r.close();
            r.end();

            r.begin("双击收集");
            inv.setInventorySlotContents(0, kuva(10));
            inv.setInventorySlotContents(5, kuva(20));
            inv.setInventorySlotContents(6, kuva(30));
            r.open();
            r.baseline();
            r.shift("Shift 快捷栏 6 进材料格", r.inv(6));
            r.pick("拿起快捷栏 0 的赤毒", r.inv(0));
            r.collect("双击快捷栏 0", r.inv(0));
            r.pick("放回快捷栏 0", r.inv(0));
            r.close();
            r.end();

            r.begin("带着光标关界面");
            inv.setInventorySlotContents(0, sword.copy());
            inv.setInventorySlotContents(1, kuva(7));
            r.open();
            r.baseline();
            r.pick("拿起剑", r.inv(0));
            r.pick("放进物品格", 0);
            r.pick("拿起赤毒", r.inv(1));
            r.close("光标拿着赤毒关界面");
            r.end();

            r.begin("背包满时关界面");
            r.open();
            r.put(0, sword.copy());
            r.put(1, kuva(12));
            r.fill();
            r.carry(endo(5));
            r.baseline();
            r.close("背包满、光标拿着内融核心关界面");
            r.end();

            r.begin("融合预览时关界面");
            inv.setInventorySlotContents(0, fireSword.copy());
            inv.setInventorySlotContents(1, iceSword.copy());
            r.open();
            r.baseline();
            r.shift("Shift 火属性武器", r.inv(0));
            r.shift("Shift 冰属性武器（出融合预览）", r.inv(1));
            r.close();
            r.end();

            r.begin("融合：取走结果");
            inv.setInventorySlotContents(0, fireSword.copy());
            inv.setInventorySlotContents(1, iceSword.copy());
            r.open();
            r.baseline();
            r.shift("Shift 火属性武器", r.inv(0));
            r.shift("Shift 冰属性武器", r.inv(1));
            h.assertTrue(!r.slot(2).isEmpty(), "两把赤毒武器放齐应当出融合预览");
            r.pick("拿起结果", 2);
            r.pick("放到背包 5", r.inv(5));
            r.close();
            r.end(Compat.mapOf(id(sword), -1));

            r.begin("模组升级：取走结果");
            int cost = ModuleLevelHelper.getUpgradeCost(ModuleLevelHelper.getModuleLevel(mod), mod);
            inv.setInventorySlotContents(0, mod.copy());
            inv.setInventorySlotContents(1, endo(64));
            r.open();
            r.baseline();
            r.shift("Shift 模组", r.inv(0));
            r.shift("Shift 内融核心（出升级预览）", r.inv(1));
            h.assertTrue(!r.slot(2).isEmpty() && cost > 0, "1 级模组配 64 内融核心应当出升级预览，价格 " + cost);
            r.pick("拿起结果", 2);
            r.pick("放到背包 5", r.inv(5));
            r.close();
            r.end(Compat.mapOf(id(endo(1)), -cost));

            r.beginMasked("裂罅碎片开光");
            inv.setInventorySlotContents(0, sword.copy());
            inv.setInventorySlotContents(1, new ItemStack(KuvaLichItems.RIVEN_SLIVER.get(), 3));
            r.open();
            r.baseline();
            r.shift("Shift 剑", r.inv(0));
            r.shift("Shift 裂罅碎片（放齐当场开光）", r.inv(1));
            h.assertTrue(r.slot(0).isEmpty() && r.slot(2).getItem() == Items.DIAMOND_SWORD && r.slot(1).getCount() == 2,
                    "开光后物品格空、结果格是剑、碎片扣一块：" + r.slot(0) + " / " + r.slot(1) + " / " + r.slot(2));
            r.pick("拿起结果", 2);
            r.pick("放到背包 5", r.inv(5));
            r.close();
            r.end(Compat.mapOf(id(new ItemStack(KuvaLichItems.RIVEN_SLIVER.get())), -1));

            r.begin("开着界面下线");
            r.open();
            r.put(0, sword.copy());
            r.put(1, kuva(12));
            r.fill();
            r.carry(endo(5));
            r.baseline();
            r.logout();
            r.end();

            EntityPlayerMP q = r.newPlayer("玩家B");
            r.begin("开着界面死亡");
            q.inventory.setInventorySlotContents(0, dirt(64));
            r.open();
            r.put(0, sword.copy());
            r.put(1, kuva(12));
            r.carry(endo(5));
            r.baseline();
            r.die();
            r.end();
        } finally {
            r.write();
        }
        h.succeed();
    }

    // ==================== 武器军械库 ====================

    @GameTest(template = "empty", batch = WEAPON, timeoutTicks = 200)
    public static void weaponTableGolden(GameTestHelper h) {
        Run r = new Run(h, WEAPON_KIND, "MenuGolden_WeaponTable");
        try {
            EntityPlayerMP p = r.newPlayer("玩家A");
            InventoryPlayer inv = p.inventory;
            ItemStack weapon = baseWeapon();
            ItemStack a = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "pressure_point", "meleeDamage");
            ItemStack b = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "reach", "attackRange");
            ItemStack c = module(KuvaLichItems.ITEM_COMMON_MODULE.get(), "true_steel", "meleeCriticalStrikeProbability");

            r.begin("放入、取出、Shift 点击");
            inv.setInventorySlotContents(0, weapon.copy());
            inv.setInventorySlotContents(1, a.copy());
            inv.setInventorySlotContents(2, b.copy());
            inv.setInventorySlotContents(3, dirt(5));
            r.open();
            r.baseline();
            r.pick("拿起模组 A", r.inv(1));
            r.pick("没放武器时点模组格 0", 0);
            r.pick("模组 A 放回快捷栏 1", r.inv(1));
            r.pick("拿起武器", r.inv(0));
            r.pick("放进武器格", 8);
            r.pick("拿起模组 A", r.inv(1));
            r.pick("放进模组格 0", 0);
            r.shift("Shift 模组 B", r.inv(2));
            r.shift("Shift 泥土", r.inv(3));
            r.pick("从模组格 0 拿起", 0);
            r.pick("放到背包 10", r.inv(10));
            r.shift("Shift 模组格 1", 1);
            r.shift("Shift 背包 10", r.inv(10));
            r.shift("Shift 武器格", 8);
            r.pick("拿起背包里的武器", r.inv(r.find(Items.IRON_SWORD)));
            r.pick("放回武器格", 8);
            r.close();
            r.end();

            r.begin("拖拽分堆");
            inv.setInventorySlotContents(0, weapon.copy());
            inv.setInventorySlotContents(1, a.copy());
            inv.setInventorySlotContents(2, dirt(30));
            r.open();
            r.baseline();
            r.pick("拿起武器", r.inv(0));
            r.pick("放进武器格", 8);
            r.pick("拿起模组 A", r.inv(1));
            r.drag("左键拖过模组格 0、1、2", 0, 0, 1, 2);
            r.pick("拿起 30 泥土", r.inv(2));
            r.drag("左键拖过背包 20、21、22 和模组格 3", 0, r.inv(20), r.inv(21), r.inv(22), 3);
            r.close();
            r.end();

            r.begin("数字键交换");
            inv.setInventorySlotContents(0, weapon.copy());
            inv.setInventorySlotContents(1, a.copy());
            inv.setInventorySlotContents(2, c.copy());
            inv.setInventorySlotContents(40, b.copy());
            r.open();
            r.baseline();
            r.swap("数字键 1 对武器格", 8, 0);
            r.swap("数字键 2 对模组格 0", 0, 1);
            r.swap("副手键对模组格 1", 1, 40);
            r.swap("数字键 3 对模组格 0（已占）", 0, 2);
            r.swap("数字键 6 对模组格 1", 1, 5);
            r.swap("数字键 7 对武器格", 8, 6);
            r.close();
            r.end();

            r.begin("双击收集");
            inv.setInventorySlotContents(0, weapon.copy());
            inv.setInventorySlotContents(1, dirt(10));
            inv.setInventorySlotContents(5, dirt(20));
            inv.setInventorySlotContents(14, dirt(30));
            inv.setInventorySlotContents(20, dirt(64));
            r.open();
            r.baseline();
            r.pick("拿起武器", r.inv(0));
            r.pick("放进武器格", 8);
            r.pick("拿起快捷栏 1 的泥土", r.inv(1));
            r.collect("双击快捷栏 1", r.inv(1));
            r.pick("放回快捷栏 1", r.inv(1));
            r.close();
            r.end();

            r.begin("带着光标关界面");
            inv.setInventorySlotContents(0, weapon.copy());
            inv.setInventorySlotContents(1, a.copy());
            inv.setInventorySlotContents(2, b.copy());
            r.open();
            r.baseline();
            r.pick("拿起武器", r.inv(0));
            r.pick("放进武器格", 8);
            r.pick("拿起模组 A", r.inv(1));
            r.pick("放进模组格 0", 0);
            r.pick("拿起模组 B", r.inv(2));
            r.close("光标拿着模组 B 关界面");
            r.end();

            r.begin("背包满时关界面");
            r.open();
            r.put(8, weapon.copy());
            r.put(0, a.copy());
            r.fill();
            r.carry(b.copy());
            r.baseline();
            r.close("背包满、光标拿着模组 B 关界面");
            r.end();

            r.begin("开着界面下线");
            r.open();
            r.put(8, weapon.copy());
            r.put(0, a.copy());
            r.put(1, b.copy());
            r.fill();
            r.carry(c.copy());
            r.baseline();
            r.logout();
            r.end();

            EntityPlayerMP q = r.newPlayer("玩家B");
            r.begin("开着界面死亡");
            q.inventory.setInventorySlotContents(0, dirt(64));
            r.open();
            r.put(8, weapon.copy());
            r.put(0, a.copy());
            r.carry(b.copy());
            r.baseline();
            r.die();
            r.end();
        } finally {
            r.write();
        }
        h.succeed();
    }

    // ==================== 战甲军械库 ====================

    @GameTest(template = "empty", batch = WARFRAME, timeoutTicks = 200)
    public static void warframeTableGolden(GameTestHelper h) {
        Run r = new Run(h, WARFRAME_KIND, "MenuGolden_WarframeTable");
        int eph = RequiemWarframeTableMenu.EPHEMERA_SLOT;
        try {
            EntityPlayerMP p = r.newPlayer("玩家A");
            InventoryPlayer inv = p.inventory;
            ItemStack wa = module(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), "vitality", "armor");
            ItemStack wb = module(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), "redirection", "shield");
            ItemStack wc = module(KuvaLichItems.WARFRAME_COMMON_MODULE.get(), "steel_fiber", "toughness");
            ItemStack e1 = EphemeraItem.create(EphemeraType.SURGE, "fire", "Vesk Arru");
            ItemStack e2 = EphemeraItem.create(EphemeraType.ORBIT, "ice", "Vesk Arru");

            r.begin("放入、取出、Shift 点击");
            inv.setInventorySlotContents(0, wa.copy());
            inv.setInventorySlotContents(1, wb.copy());
            inv.setInventorySlotContents(2, e1.copy());
            inv.setInventorySlotContents(3, dirt(5));
            r.open();
            r.baseline();
            r.pick("拿起模组 A", r.inv(0));
            r.pick("放进模组格 0", 0);
            r.shift("Shift 模组 B", r.inv(1));
            r.shift("Shift 幻纹", r.inv(2));
            r.shift("Shift 泥土", r.inv(3));
            r.pick("从幻纹格拿起", eph);
            r.pick("放到背包 10", r.inv(10));
            r.shift("Shift 模组格 0", 0);
            r.close();
            r.reopen();
            r.close();
            r.end();

            r.begin("拖拽分堆");
            inv.setInventorySlotContents(0, wa.copy());
            inv.setInventorySlotContents(1, dirt(30));
            inv.setInventorySlotContents(2, e1.copy());
            r.open();
            r.baseline();
            r.pick("拿起模组 A", r.inv(0));
            r.drag("左键拖过模组格 0、1", 0, 0, 1);
            r.pick("拿起 30 泥土", r.inv(1));
            r.drag("左键拖过背包 20、21、22 和幻纹格", 0, r.inv(20), r.inv(21), r.inv(22), eph);
            r.pick("拿起幻纹", r.inv(2));
            r.drag("左键拖过幻纹格、背包 23", 0, eph, r.inv(23));
            r.close();
            r.end();

            r.begin("数字键交换");
            inv.setInventorySlotContents(0, wa.copy());
            inv.setInventorySlotContents(2, e1.copy());
            inv.setInventorySlotContents(40, e2.copy());
            warframe(p).setThree(wc.copy());
            r.open();
            r.baseline();
            r.swap("数字键 1 对模组格 0", 0, 0);
            r.swap("数字键 3 对幻纹格", eph, 2);
            r.swap("副手键对幻纹格", eph, 40);
            r.swap("数字键 6 对模组格 2", 2, 5);
            r.close();
            r.end();

            r.begin("双击收集");
            inv.setInventorySlotContents(0, dirt(10));
            inv.setInventorySlotContents(5, dirt(20));
            inv.setInventorySlotContents(14, dirt(30));
            inv.setInventorySlotContents(20, dirt(64));
            inv.setInventorySlotContents(1, e1.copy());
            r.open();
            r.baseline();
            r.pick("拿起快捷栏 0 的泥土", r.inv(0));
            r.collect("双击快捷栏 0", r.inv(0));
            r.pick("放回快捷栏 0", r.inv(0));
            r.pick("拿起幻纹", r.inv(1));
            r.collect("双击快捷栏 1", r.inv(1));
            r.pick("放进幻纹格", eph);
            r.close();
            r.end();

            r.begin("带着光标关界面");
            inv.setInventorySlotContents(0, wa.copy());
            inv.setInventorySlotContents(1, e1.copy());
            r.open();
            r.baseline();
            r.pick("拿起模组 A", r.inv(0));
            r.pick("放进模组格 0", 0);
            r.pick("拿起幻纹", r.inv(1));
            r.close("光标拿着幻纹关界面");
            r.reopen();
            r.close();
            r.end();

            r.begin("背包满时关界面");
            warframe(p).setOne(wa.copy());
            warframe(p).setEphemera(e1.copy());
            r.fill();
            r.open();
            r.carry(wb.copy());
            r.baseline();
            r.close("背包满、光标拿着模组 B 关界面");
            r.end();

            r.begin("开着界面下线");
            warframe(p).setTwo(wb.copy());
            warframe(p).setEphemera(e2.copy());
            r.fill();
            r.open();
            r.carry(wc.copy());
            r.baseline();
            r.logout();
            r.end();

            EntityPlayerMP q = r.newPlayer("玩家B");
            r.begin("开着界面死亡");
            warframe(q).setOne(wa.copy());
            q.inventory.setInventorySlotContents(0, dirt(64));
            r.open();
            r.carry(e1.copy());
            r.baseline();
            r.die();
            r.end();
        } finally {
            r.write();
        }
        h.succeed();
    }

    @AfterBatch(batch = GATE)
    public static void afterGate(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = RECAST)
    public static void afterRecast(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = EVOLVE)
    public static void afterEvolve(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = WEAPON)
    public static void afterWeapon(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    @AfterBatch(batch = WARFRAME)
    public static void afterWarframe(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 各界面 ====================

    private interface Kind {
        Container open(EntityPlayerMP p, int windowId);

        /** 背包第 0 格在界面里的序号，背包第 i 格就是它加 i */
        int invStart();

        /** 开着界面时界面里算数的东西。预览格里还没付钱的产物不算，算了就是凭空多一份 */
        void held(Container menu, List<ItemStack> out);

        /** 关着界面时存在能力里的东西 */
        default void stored(EntityPlayerMP p, List<ItemStack> out) {
        }

        default void clearStored(EntityPlayerMP p) {
        }

        default void capText(EntityPlayerMP p, GoldenText g, Function<ItemStack, String> show) {
        }
    }

    private static final Kind GATE_KIND = new Kind() {
        @Override
        public Container open(EntityPlayerMP p, int windowId) {
            return new RequiemGateMenu(windowId, p.inventory, p.world, new BlockPos(p));
        }

        @Override
        public int invStart() {
            return 3;
        }

        // 开着时卡槽和能力是同一批卡的两份，只数卡槽
        @Override
        public void held(Container menu, List<ItemStack> out) {
            for (int i = 0; i < 3; i++) {
                out.add(menu.getSlot(i).getStack());
            }
        }

        @Override
        public void stored(EntityPlayerMP p, List<ItemStack> out) {
            RequiemCard c = requiem(p);
            out.add(c.getOneCard());
            out.add(c.getTwoCard());
            out.add(c.getThreeCard());
        }

        @Override
        public void clearStored(EntityPlayerMP p) {
            RequiemCard c = requiem(p);
            c.setOneCard(ItemStack.EMPTY);
            c.setTwoCard(ItemStack.EMPTY);
            c.setThreeCard(ItemStack.EMPTY);
        }

        @Override
        public void capText(EntityPlayerMP p, GoldenText g, Function<ItemStack, String> show) {
            RequiemCard c = requiem(p);
            g.kv("能力", capState(p, KuvaPlayerData.get()::card));
            g.kv("能力 卡 1", show.apply(c.getOneCard()));
            g.kv("能力 卡 2", show.apply(c.getTwoCard()));
            g.kv("能力 卡 3", show.apply(c.getThreeCard()));
        }
    };

    private static final Kind RECAST_KIND = new Kind() {
        @Override
        public Container open(EntityPlayerMP p, int windowId) {
            return new RequiemRecastMenu(windowId, p.inventory, p.world, new BlockPos(p));
        }

        @Override
        public int invStart() {
            return 4;
        }

        // 输入格有东西时输出格是分解预览；输入全空时才是付过的产物（合成产物、拿了一半剩下的内融核心）
        @Override
        public void held(Container menu, List<ItemStack> out) {
            boolean inputsEmpty = true;
            for (int i = 0; i < 3; i++) {
                out.add(menu.getSlot(i).getStack());
                inputsEmpty &= menu.getSlot(i).getStack().isEmpty();
            }
            if (inputsEmpty) {
                out.add(menu.getSlot(3).getStack());
            }
        }
    };

    private static final Kind EVOLVE_KIND = new Kind() {
        @Override
        public Container open(EntityPlayerMP p, int windowId) {
            return new RequiemEvolveMenu(windowId, p.inventory, p.world, new BlockPos(p));
        }

        @Override
        public int invStart() {
            return 3;
        }

        // 物品格还在时结果格是预览（融合、升级）；开光这类当场扣料的会把物品格清掉，结果格才是真的
        @Override
        public void held(Container menu, List<ItemStack> out) {
            out.add(menu.getSlot(0).getStack());
            out.add(menu.getSlot(1).getStack());
            if (menu.getSlot(0).getStack().isEmpty()) {
                out.add(menu.getSlot(2).getStack());
            }
        }

        @Override
        public void capText(EntityPlayerMP p, GoldenText g, Function<ItemStack, String> show) {
            g.kv("能力", capState(p, KuvaPlayerData.get()::card));
            g.kv("能力 精通", new TreeMap<>(requiem(p).getAllMastery()));
        }
    };

    private static final Kind WEAPON_KIND = new Kind() {
        @Override
        public Container open(EntityPlayerMP p, int windowId) {
            return new RequiemWeaponTableMenu(windowId, p.inventory, p.world, new BlockPos(p));
        }

        @Override
        public int invStart() {
            return 9;
        }

        // 武器格里那把的 NBT 和模组格是同一批模组的两份，这里只数格子，不展开武器 NBT
        @Override
        public void held(Container menu, List<ItemStack> out) {
            for (int i = 0; i < 9; i++) {
                out.add(menu.getSlot(i).getStack());
            }
        }
    };

    private static final Kind WARFRAME_KIND = new Kind() {
        @Override
        public Container open(EntityPlayerMP p, int windowId) {
            return new RequiemWarframeTableMenu(windowId, p.inventory, p.world, new BlockPos(p));
        }

        @Override
        public int invStart() {
            return RequiemWarframeTableMenu.INV_START;
        }

        // 开着时格子和能力是两份，只数格子
        @Override
        public void held(Container menu, List<ItemStack> out) {
            for (int i = 0; i < 8; i++) {
                out.add(menu.getSlot(i).getStack());
            }
            out.add(menu.getSlot(RequiemWarframeTableMenu.EPHEMERA_SLOT).getStack());
        }

        @Override
        public void stored(EntityPlayerMP p, List<ItemStack> out) {
            WarframeModules w = warframe(p);
            out.addAll(Compat.listOf(w.getOne(), w.getTwo(), w.getThree(), w.getFour(),
                    w.getFive(), w.getSix(), w.getSeven(), w.getEight(), w.getEphemera()));
        }

        @Override
        public void clearStored(EntityPlayerMP p) {
            WarframeModules w = warframe(p);
            w.setOne(ItemStack.EMPTY);
            w.setTwo(ItemStack.EMPTY);
            w.setThree(ItemStack.EMPTY);
            w.setFour(ItemStack.EMPTY);
            w.setFive(ItemStack.EMPTY);
            w.setSix(ItemStack.EMPTY);
            w.setSeven(ItemStack.EMPTY);
            w.setEight(ItemStack.EMPTY);
            w.setEphemera(ItemStack.EMPTY);
        }

        @Override
        public void capText(EntityPlayerMP p, GoldenText g, Function<ItemStack, String> show) {
            WarframeModules w = warframe(p);
            g.kv("能力", capState(p, KuvaPlayerData.get()::modules));
            ItemStack[] modules = {w.getOne(), w.getTwo(), w.getThree(), w.getFour(),
                    w.getFive(), w.getSix(), w.getSeven(), w.getEight()};
            for (int i = 0; i < modules.length; i++) {
                g.kv("能力 模组 " + (i + 1), show.apply(modules[i]));
            }
            g.kv("能力 幻纹", show.apply(w.getEphemera()));
        }
    };

    // ==================== 跑脚本、写文本 ====================

    private static final class Run {
        private final GameTestHelper h;
        private final Kind kind;
        private final GoldenText g;
        /** 同一套步骤的逻辑值版，物品按逻辑值写，别的行和原文版一样 */
        private final LogicText lg;
        /** 这一段开始前就在场地里的掉落物（不是这一段掉的），不算 */
        private final Set<EntityItem> oldDrops = Collections.newSetFromMap(new IdentityHashMap<>());
        private AxisAlignedBB area;
        private EntityPlayerMP p;
        private Container menu;
        private int windowId;
        private int stepNo;
        private String title = "";
        private boolean masked;
        private Map<String, Integer> before = Compat.mapOf();

        Run(GameTestHelper h, Kind kind, String name) {
            this.h = h;
            this.kind = kind;
            this.g = new GoldenText(name);
            this.lg = new LogicText(name);
            both("# " + name);
        }

        EntityPlayerMP newPlayer(String tag) {
            p = KuvaTestKit.player(h);
            g.alias(p.getUniqueID(), tag);
            lg.alias(p.getUniqueID(), tag);
            menu = null;
            if (area == null) {
                area = new AxisAlignedBB(new BlockPos(p)).grow(16.0D);
            }
            both("");
            both("## " + tag);
            return p;
        }

        int inv(int i) {
            return kind.invStart() + i;
        }

        void begin(String t) {
            begin(t, false);
        }

        /** 会掷骰的一段：只写件数和 id，安魂卡不写是哪张 */
        void beginMasked(String t) {
            begin(t, true);
        }

        private void begin(String t, boolean mask) {
            if (isOpen()) {
                menu.onContainerClosed(p);
                p.openContainer = p.inventoryContainer;
            }
            menu = null;
            discardNewDrops();
            if (!p.isDead) {
                p.inventory.clear();
                kind.clearStored(p);
                PlayerLedger.setInbox(p, Compat.listOf());
            }
            oldDrops.clear();
            oldDrops.addAll(h.getLevel().getEntitiesWithinAABB(EntityItem.class, area, e -> true));
            title = t;
            masked = mask;
            stepNo = 0;
            both("");
            both("== " + t + (mask ? "（掷骰，只写不变量）" : "") + " ==");
        }

        void open() {
            menu = kind.open(p, ++windowId);
            p.openContainer = menu;
        }

        void reopen() {
            open();
            snap("再开");
        }

        /** 准备阶段直接往格子里摆，不算一步 */
        void put(int slot, ItemStack stack) {
            menu.getSlot(slot).putStack(stack);
        }

        void carry(ItemStack stack) {
            p.inventory.setItemStack(stack);
        }

        void fill() {
            InventoryPlayer inv = p.inventory;
            for (int i = 0; i < 36; i++) {
                if (inv.getStackInSlot(i).isEmpty()) {
                    inv.setInventorySlotContents(i, dirt(64));
                }
            }
            if (inv.getStackInSlot(40).isEmpty()) {
                inv.setInventorySlotContents(40, dirt(64));
            }
        }

        int find(Item item) {
            for (int i = 0; i < 36; i++) {
                if (p.inventory.getStackInSlot(i).getItem() == item) {
                    return i;
                }
            }
            h.fail(title + "：背包里找不到 " + item);
            return -1;
        }

        ItemStack slot(int i) {
            return menu.getSlot(i).getStack();
        }

        void baseline() {
            before = tally();
            snap("准备好");
        }

        void click(String label, int slot, int button, ClickType type) {
            act(label, () -> clickRaw(slot, button, type));
        }

        void pick(String label, int slot) {
            click(label, slot, 0, ClickType.PICKUP);
        }

        void shift(String label, int slot) {
            click(label, slot, 0, ClickType.QUICK_MOVE);
        }

        void swap(String label, int slot, int key) {
            click(label, slot, key, ClickType.SWAP);
        }

        void collect(String label, int slot) {
            click(label, slot, 0, ClickType.PICKUP_ALL);
        }

        /** 拖拽三段：开始、逐格经过、松手。type 0 是左键平分，1 是右键每格一个 */
        void drag(String label, int type, int... slots) {
            act(label, () -> {
                clickRaw(-999, ServerSafe.quickcraftMask(0, type), ClickType.QUICK_CRAFT);
                for (int s : slots) {
                    clickRaw(s, ServerSafe.quickcraftMask(1, type), ClickType.QUICK_CRAFT);
                }
                clickRaw(-999, ServerSafe.quickcraftMask(2, type), ClickType.QUICK_CRAFT);
            });
        }

        // 金样走「对上了才同步」：客户端的预测和服务端结果一致，铸、融的预览和扉的回写在这次同步里出来
        private void clickRaw(int slot, int button, ClickType type) {
            clickSynced(menu, p, slot, button, type);
        }

        void close() {
            close("关界面");
        }

        void close(String label) {
            act(label, () -> {
                menu.onContainerClosed(p);
                p.openContainer = p.inventoryContainer;
            });
        }

        void logout() {
            act("开着界面下线", () -> h.getLevel().getMinecraftServer().getPlayerList().playerLoggedOut(p));
        }

        void die() {
            act("死亡", () -> p.attackEntityFrom(DamageSource.OUT_OF_WORLD, Float.MAX_VALUE));
            // 测试玩家没有真连接，不会走到死后移除那一步，这里照那一步关界面
            if (isOpen()) {
                act("死后关界面", p::closeContainer);
            } else {
                act("死后界面已经关了", () -> {
                });
            }
        }

        void act(String label, Runnable r) {
            r.run();
            snap(label);
        }

        void end() {
            end(Compat.mapOf());
        }

        /** 物品总数前后对比；delta 是这一段本来就该变的（分解、合成、升级扣料） */
        void end(Map<String, Integer> delta) {
            Map<String, Integer> after = tally();
            Map<String, Integer> want = new TreeMap<>(before);
            delta.forEach((k, d) -> want.merge(k, d, Integer::sum));
            want.values().removeIf(v -> v == 0);
            both("合计 = " + after);
            discardNewDrops();
            if (!want.equals(after)) {
                h.fail(title + "：物品总数对不上，应为 " + want + "，实际 " + after);
            }
        }

        void write() {
            g.write(h.getLevel().getMinecraftServer());
            lg.write(h.getLevel().getMinecraftServer());
        }

        private void both(String line) {
            g.line(line);
            lg.line(line);
        }

        private boolean isOpen() {
            return menu != null && p.openContainer == menu;
        }

        private List<EntityItem> newDrops() {
            return h.getLevel().getEntitiesWithinAABB(EntityItem.class, area, e -> !e.isDead && !oldDrops.contains(e));
        }

        private void discardNewDrops() {
            if (area != null) {
                newDrops().forEach(EntityItem::setDead);
            }
        }

        /** 背包 + 光标 + 界面里（或能力里）+ 待领取 + 地上，按物品汇总；武器 NBT 里装着的模组也展开算 */
        private Map<String, Integer> tally() {
            Map<String, Integer> m = new TreeMap<>();
            InventoryPlayer inv = p.inventory;
            for (int i = 0; i < inv.getSizeInventory(); i++) {
                loose(m, inv.getStackInSlot(i));
            }
            List<ItemStack> held = new ArrayList<>();
            if (isOpen()) {
                loose(m, p.inventory.getItemStack());
                kind.held(menu, held);
            } else {
                kind.stored(p, held);
            }
            held.forEach(s -> add(m, s));
            PlayerLedger.getInbox(p).forEach(s -> loose(m, s));
            newDrops().forEach(e -> loose(m, e.getItem()));
            return m;
        }

        private void loose(Map<String, Integer> m, ItemStack s) {
            // 1.12.2 的光标挂在背包上、换界面不清，放下整堆后留着一个数量 0 的旧物品（NBT 还在），不能再展开数一遍
            if (s.isEmpty()) {
                return;
            }
            add(m, s);
            KuvaItemData.readStacks(s, WEAPON_MODULES, "modules")
                    .forEach(slot -> add(m, slot.stack()));
        }

        private void add(Map<String, Integer> m, ItemStack s) {
            if (!s.isEmpty()) {
                m.merge(key(s), s.getCount(), Integer::sum);
            }
        }

        private String key(ItemStack s) {
            return masked && s.getItem() instanceof AbstractRequiemCard ? CARD_KIND : id(s);
        }

        private String show(ItemStack s) {
            if (s.isEmpty()) {
                return "-";
            }
            return masked ? key(s) + " x" + s.getCount() : GoldenText.stack(stable(s));
        }

        private String showLogic(ItemStack s) {
            if (s.isEmpty()) {
                return "-";
            }
            return masked ? key(s) + " x" + s.getCount() : LogicText.item(s);
        }

        private void snap(String label) {
            String head = "-- " + (++stepNo) + " " + label;
            g.line(snapText(head, this::show));
            lg.line(snapText(head, this::showLogic));
        }

        private String snapText(String head, Function<ItemStack, String> show) {
            GoldenText t = new GoldenText("");
            t.line(head);
            t.kv("玩家", p.isDead ? "已移出世界" : p.isEntityAlive() ? "在场" : "已死亡");
            InventoryPlayer inv = p.inventory;
            if (isOpen()) {
                for (Slot s : menu.inventorySlots) {
                    if (s.inventory != inv) {
                        t.kv("格 " + s.slotNumber, show.apply(s.getStack()));
                    }
                }
                t.kv("光标", show.apply(p.inventory.getItemStack()));
            } else {
                t.line("界面已关");
            }
            for (int i = 0; i < inv.getSizeInventory(); i++) {
                if (!inv.getStackInSlot(i).isEmpty()) {
                    t.kv("背包 " + i, show.apply(inv.getStackInSlot(i)));
                }
            }
            List<ItemStack> inbox = PlayerLedger.getInbox(p);
            for (int i = 0; i < inbox.size(); i++) {
                t.kv("待领取 " + i, show.apply(inbox.get(i)));
            }
            // 实体遍历顺序不保证，排序后再写
            newDrops().stream().map(e -> show.apply(e.getItem())).sorted().forEach(s -> t.kv("地上", s));
            kind.capText(p, t, show);
            String text = t.text();
            return text.substring(0, text.length() - 1);
        }
    }

    // ==================== 工具 ====================

    /** 等级和内融核心价格按配置算，钉成默认值，文本不随服务器配置变 */
    private static void pinModuleLevels() {
        KuvaTestKit.override(ModConfig.KUVA_LICH.enableModuleLevelSystem, true);
        KuvaTestKit.override(ModConfig.KUVA_LICH.moduleMaxLevel, 10);
        KuvaTestKit.override(ModConfig.KUVA_LICH.endoLastLevelCost, 64);
        KuvaTestKit.override(ModConfig.KUVA_LICH.endoCostExponent, 2.0D);
    }

    /**
     * 下线、死亡后玩家数据会失效，要读那一刻的数据先临时恢复，读完再失效回去
     * （同 Forge 版克隆玩家时的做法）
     */
    private static <T> T cap(EntityPlayerMP p, Function<EntityPlayer, T> get) {
        T live = get.apply(p);
        if (live != null) {
            return live;
        }
        Services.testing().revivePlayerData(p);
        try {
            return KuvaTestKit.require(get.apply(p), () -> new IllegalStateException("测试玩家没有这项能力"));
        } finally {
            Services.testing().invalidatePlayerData(p);
        }
    }

    private static String capState(EntityPlayerMP p, Function<EntityPlayer, ?> get) {
        return get.apply(p) != null ? "有效" : "已失效";
    }

    private static RequiemCard requiem(EntityPlayerMP p) {
        return cap(p, KuvaPlayerData.get()::card);
    }

    private static WarframeModules warframe(EntityPlayerMP p) {
        return cap(p, KuvaPlayerData.get()::modules);
    }

    private static ItemStack stable(ItemStack s) {
        if (UNSTABLE_KEYS.stream().noneMatch(k -> KuvaItemData.has(s, k))) {
            return s;
        }
        ItemStack copy = s.copy();
        KuvaItemData.remove(copy, UNSTABLE_KEYS.toArray(new String[0]));
        return copy;
    }

    private static String id(ItemStack s) {
        return String.valueOf(Item.REGISTRY.getNameForObject(s.getItem()));
    }

    private static ItemStack card(int id) {
        return new ItemStack(KuvaLichItems.getRequiemCard(id));
    }

    private static ItemStack dirt(int n) {
        return new ItemStack(DIRT, n);
    }

    private static ItemStack kuva(int n) {
        return new ItemStack(KuvaLichItems.KUVA.get(), n);
    }

    private static ItemStack endo(int n) {
        return new ItemStack(KuvaLichItems.ENDO.get(), n);
    }

    /** 固定 NBT 的模组：type 各不相同，互不冲突 */
    private static ItemStack module(Item item, String type, String attribute) {
        ItemStack s = new ItemStack(item);
        AbstractModule.setType(s, type);
        AbstractModule.addAttributes(s, attribute, 1.2D);
        return s;
    }

    /** 带基础属性的武器（军械库只收这种），属性写死，不走会掷骰的 setBaseAttribute */
    private static ItemStack baseWeapon() {
        ItemStack s = new ItemStack(Items.IRON_SWORD);
        NBTTagCompound base = new NBTTagCompound();
        base.setDouble("damage", 1.0D);
        KuvaItemData.update(s, t -> t.setTag(WEAPON_MODULES, base));
        return s;
    }
}
