package pers.roinflam.kuvalich.gametest;

import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.item.Kuva;
import pers.roinflam.kuvalich.item.module.warframe.WarframeRivenModule;
import pers.roinflam.kuvalich.item.module.weapon.WeaponRivenModule;
import pers.roinflam.kuvalich.network.packet.RivenCyclePacket;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemEvolveMenu;

import java.util.ArrayList;
import java.util.List;

/**
 * 安魂之融的裂罅循环：放进去不自动洗；单张洗、再循环、换上；多张洗挑一张、都不要、关界面；
 * 价格是连洗 N 次的总价、赤毒扣完从背包补满；挑的时候两格锁住；序号对不上的请求作废。
 * 每一步都核对：裂罅总数不多不少、赤毒只少了该扣的那些
 *
 * <p>请求直接调 {@link RequiemEvolveMenu#handleRivenRequest}（和服务端收到请求包后走的是同一段），
 * 点击一律走 {@link RequiemEvolveMenu#clicked}。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RivenCycleTests {

    private static final String RIVEN = "kl_riven_cycle";

    private static final int IN = 0;
    private static final int MAT = 1;
    private static final int RES = 2;
    /** 菜单里三格之后的第一格是快捷栏第 1 格 */
    private static final int HOTBAR_0 = 3;

    private RivenCycleTests() {
    }

    // ==================== 放进去不自动洗 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenNoAutoRoll(GameTestHelper h) {
        EntityPlayerMP p = fresh(h);
        RequiemEvolveMenu menu = open(p, 1);
        ItemStack riven = weaponRiven(3, 6);
        place(menu, p, IN, riven.copy());
        place(menu, p, MAT, kuva(64));
        menu.detectAndSendChanges();
        menu.detectAndSendChanges();
        h.assertTrue(menu.getSlot(RES).getStack().isEmpty(), "放进去不该自动出预览");
        h.assertTrue(menu.getSlot(MAT).getStack().getCount() == 64, "放进去不该扣赤毒");
        h.assertTrue(WeaponRivenModule.getCycle(menu.getSlot(IN).getStack()) == 6, "放进去循环次数不该变");
        menu.onContainerClosed(p);
        h.assertTrue(countRivens(p, null) == 1 && countKuva(p, null) == 64, "关了以后卡和赤毒都回背包");
        h.succeed();
    }

    // ==================== 单张：循环 → 再循环 → 换上；材料格从背包补满；旧序号作废 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenSingleRollAndSwap(GameTestHelper h) {
        EntityPlayerMP p = fresh(h);
        p.inventory.setInventorySlotContents(20, kuva(64));
        p.inventory.setInventorySlotContents(21, kuva(40));
        RequiemEvolveMenu menu = open(p, 1);
        place(menu, p, IN, weaponRiven(3, 6));
        place(menu, p, MAT, kuva(10));
        int kuva0 = countKuva(p, menu);

        int cost = RequiemEvolveMenu.rivenCycleCost(menu.getSlot(IN).getStack(), 6);
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 1);
        h.assertTrue(menu.hasRivenPreview(), "按循环应当出预览");
        h.assertTrue(WeaponRivenModule.getCycle(menu.getSlot(IN).getStack()) == 7, "原卡循环次数 +1");
        h.assertTrue(WeaponRivenModule.getCycle(menu.getSlot(RES).getStack()) == 7, "预览记成洗完以后的次数");
        h.assertTrue(countKuva(p, menu) == kuva0 - cost, "只扣一次的钱：" + countKuva(p, menu) + " / " + (kuva0 - cost));
        h.assertTrue(menu.getSlot(MAT).getStack().getCount() == 64, "材料格应当从背包补满：" + menu.getSlot(MAT).getStack().getCount());

        // 旧序号：作废，不扣钱
        int stale = menu.rivenSerial() - 1;
        int before = countKuva(p, menu);
        ItemStack preview = menu.getSlot(RES).getStack().copy();
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, stale, 1);
        h.assertTrue(countKuva(p, menu) == before && ItemStack.areItemStacksEqual(preview, menu.getSlot(RES).getStack()),
                "旧序号的循环不该生效");

        // 预览中往材料格再添赤毒：预览留着
        p.inventory.setInventorySlotContents(22, kuva(5));
        menu.slotClick(HOTBAR_0 + 22, 0, ClickType.QUICK_MOVE, p);
        menu.detectAndSendChanges();
        h.assertTrue(menu.hasRivenPreview(), "预览中动材料格不该把预览清掉");

        // 再循环：这张作废，再扣一次
        int cost2 = RequiemEvolveMenu.rivenCycleCost(menu.getSlot(IN).getStack(), 7);
        int k1 = countKuva(p, menu);
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 1);
        h.assertTrue(countKuva(p, menu) == k1 - cost2, "再循环扣第二次的钱");
        h.assertTrue(WeaponRivenModule.getCycle(menu.getSlot(RES).getStack()) == 8, "再循环的预览是 8 次");

        // 换上：预览进物品格，原卡没了
        ItemStack want = menu.getSlot(RES).getStack().copy();
        menu.handleRivenRequest(p, RivenCyclePacket.SWAP, menu.rivenSerial(), 0);
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), want), "换上以后物品格是预览那张");
        h.assertTrue(menu.getSlot(RES).getStack().isEmpty(), "换上以后结果格空");
        h.assertTrue(countRivens(p, menu) == 1, "换上前后只有一张裂罅：" + countRivens(p, menu));
        // 再换一次：没有预览，作废
        menu.handleRivenRequest(p, RivenCyclePacket.SWAP, menu.rivenSerial(), 0);
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), want) && countRivens(p, menu) == 1, "没有预览时换上不该生效");
        menu.onContainerClosed(p);
        h.assertTrue(countRivens(p, null) == 1, "关界面后背包里一张裂罅");
        h.succeed();
    }

    // ==================== 拿走结果格也算换上 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenTakeResultReplaces(GameTestHelper h) {
        EntityPlayerMP p = fresh(h);
        RequiemEvolveMenu menu = open(p, 1);
        place(menu, p, IN, warframeRiven(2, 0));
        place(menu, p, MAT, kuva(64));
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 1);
        h.assertTrue(menu.hasRivenPreview(), "战甲裂罅也能洗");
        menu.slotClick(RES, 0, ClickType.QUICK_MOVE, p);
        menu.detectAndSendChanges();
        h.assertTrue(menu.getSlot(IN).getStack().isEmpty(), "拿走预览后原卡消耗");
        h.assertTrue(countRivens(p, menu) == 1, "拿走后一共一张：" + countRivens(p, menu));
        menu.onContainerClosed(p);
        h.succeed();
    }

    // ==================== 多张：总价、锁格、挑一张、同一序号第二次挑作废 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenMultiPick(GameTestHelper h) {
        EntityPlayerMP p = fresh(h);
        p.inventory.setInventorySlotContents(30, kuva(64));
        p.inventory.setInventorySlotContents(31, kuva(64));
        RequiemEvolveMenu menu = open(p, 1);
        place(menu, p, IN, weaponRiven(4, 2));
        place(menu, p, MAT, kuva(64));
        int kuva0 = countKuva(p, menu);
        int price = RequiemEvolveMenu.rivenCyclePrice(menu.getSlot(IN).getStack(), 10);
        int expect = 0;
        for (int i = 0; i < 10; i++) {
            expect += Math.min(2 + i, 8) + 2 * 4 - 1;
        }
        h.assertTrue(price == expect, "10 连的总价按每次当时的次数算：" + price + " / " + expect);

        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 10);
        h.assertTrue(menu.isPickingRiven() && menu.rivenCandidates().size() == 10, "应当有 10 张候选");
        h.assertTrue(countKuva(p, menu) == kuva0 - price, "扣总价：" + (kuva0 - countKuva(p, menu)) + " / " + price);
        h.assertTrue(WeaponRivenModule.getCycle(menu.getSlot(IN).getStack()) == 12, "原卡循环次数 +10");
        for (ItemStack c : menu.rivenCandidates()) {
            h.assertTrue(WeaponRivenModule.getCycle(c) == 12, "候选都记成洗完以后的 12 次");
        }
        h.assertTrue(menu.getSlot(RES).getStack().isEmpty(), "多张洗不出预览");
        h.assertTrue(countRivens(p, menu) == 1, "候选不算进背包：" + countRivens(p, menu));

        // 锁格：拿、Shift、往里放、数字键换都不行
        ItemStack orig = menu.getSlot(IN).getStack().copy();
        menu.slotClick(IN, 0, ClickType.PICKUP, p);
        h.assertTrue(p.inventory.getItemStack().isEmpty() && ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), orig), "挑选中拿不走原卡");
        menu.slotClick(IN, 0, ClickType.QUICK_MOVE, p);
        menu.slotClick(MAT, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), orig) && !menu.getSlot(MAT).getStack().isEmpty(),
                "挑选中 Shift 拿不走");
        menu.slotClick(IN, 0, ClickType.SWAP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), orig), "挑选中数字键换不走");
        p.inventory.setInventorySlotContents(0, kuva(7));
        menu.slotClick(HOTBAR_0, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(p.inventory.getStackInSlot(0).getCount() == 7, "挑选中 Shift 放不进材料格");
        h.assertTrue(menu.transferStackInSlot(p, HOTBAR_0).isEmpty(), "quickMoveStack 整个拦掉");
        menu.detectAndSendChanges();
        h.assertTrue(menu.isPickingRiven(), "挑选中 broadcastChanges 不该清候选");

        // 旧序号挑：作废
        int serial = menu.rivenSerial();
        menu.handleRivenRequest(p, RivenCyclePacket.PICK, serial - 1, 3);
        h.assertTrue(menu.isPickingRiven() && ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), orig), "旧序号挑不生效");
        // 下标越界：作废
        menu.handleRivenRequest(p, RivenCyclePacket.PICK, serial, 10);
        menu.handleRivenRequest(p, RivenCyclePacket.PICK, serial, -1);
        h.assertTrue(menu.isPickingRiven(), "越界下标不生效");
        // 挑第 4 张
        ItemStack want = menu.rivenCandidates().get(3).copy();
        menu.handleRivenRequest(p, RivenCyclePacket.PICK, serial, 3);
        h.assertTrue(!menu.isPickingRiven() && ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), want), "挑完物品格是第 4 张");
        // 同一 tick 第二个挑选（同一个序号）：作废
        menu.handleRivenRequest(p, RivenCyclePacket.PICK, serial, 5);
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), want), "同一序号第二次挑不生效");
        h.assertTrue(countRivens(p, menu) == 1, "挑完一共一张：" + countRivens(p, menu));
        // 挑完解锁
        menu.slotClick(IN, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(menu.getSlot(IN).getStack().isEmpty(), "挑完可以拿走");
        menu.onContainerClosed(p);
        h.assertTrue(countRivens(p, null) == 1, "关界面后一张");
        h.succeed();
    }

    // ==================== 都不要、关界面：原卡留着，候选作废，赤毒不退 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenDismissAndClose(GameTestHelper h) {
        EntityPlayerMP p = fresh(h);
        p.inventory.setInventorySlotContents(30, kuva(64));
        RequiemEvolveMenu menu = open(p, 1);
        place(menu, p, IN, weaponRiven(2, 0));
        place(menu, p, MAT, kuva(64));
        int kuva0 = countKuva(p, menu);
        int price3 = RequiemEvolveMenu.rivenCyclePrice(menu.getSlot(IN).getStack(), 3);
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 3);
        menu.handleRivenRequest(p, RivenCyclePacket.DISMISS, menu.rivenSerial(), 0);
        h.assertTrue(!menu.isPickingRiven() && WeaponRivenModule.getCycle(menu.getSlot(IN).getStack()) == 3,
                "都不要：原卡留着、次数照加");
        h.assertTrue(countKuva(p, menu) == kuva0 - price3, "都不要不退赤毒");
        // 挑选中不能再洗
        int price2 = RequiemEvolveMenu.rivenCyclePrice(menu.getSlot(IN).getStack(), 2);
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 2);
        int k2 = countKuva(p, menu);
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 2);
        h.assertTrue(countKuva(p, menu) == k2 && menu.rivenCandidates().size() == 2, "挑选中再按循环不生效");
        h.assertTrue(k2 == kuva0 - price3 - price2, "第二轮扣两张的钱");
        ItemStack orig = menu.getSlot(IN).getStack().copy();
        menu.onContainerClosed(p);
        h.assertTrue(countRivens(p, null) == 1, "关界面：只退回原卡一张：" + countRivens(p, null));
        h.assertTrue(findRiven(p) != null && ItemStack.areItemStacksEqual(findRiven(p), orig), "退回的是原卡");
        h.assertTrue(countKuva(p, null) == k2, "关界面不退赤毒");
        // 关了以后挑：作废（菜单不是当前菜单）
        menu.handleRivenRequest(p, RivenCyclePacket.PICK, menu.rivenSerial(), 0);
        h.assertTrue(countRivens(p, null) == 1, "关了以后挑不出东西");
        h.succeed();
    }

    // ==================== 赤毒不够、结果格里有别的东西：不洗、不扣 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenRefusesBadStates(GameTestHelper h) {
        EntityPlayerMP p = fresh(h);
        RequiemEvolveMenu menu = open(p, 1);
        place(menu, p, IN, weaponRiven(5, 8));
        place(menu, p, MAT, kuva(20));
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 3);
        h.assertTrue(!menu.isPickingRiven() && menu.getSlot(MAT).getStack().getCount() == 20
                && WeaponRivenModule.getCycle(menu.getSlot(IN).getStack()) == 8, "赤毒不够不洗不扣");
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 11);
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 0);
        h.assertTrue(menu.getSlot(MAT).getStack().getCount() == 20 && menu.getSlot(RES).getStack().isEmpty(), "张数越界不生效");
        menu.onContainerClosed(p);

        // 开光做好了还没拿走：结果格里那把剑不能被裂罅预览顶掉
        p.inventory.clear();
        RequiemEvolveMenu m2 = open(p, 2);
        place(m2, p, IN, new ItemStack(Items.IRON_SWORD));
        place(m2, p, MAT, new ItemStack(KuvaLichItems.RIVEN_SLIVER.get(), 2));
        m2.detectAndSendChanges();
        h.assertTrue(m2.getSlot(RES).getStack().getItem() == Items.IRON_SWORD, "开光应当出结果");
        m2.slotClick(MAT, 0, ClickType.QUICK_MOVE, p);
        m2.detectAndSendChanges();
        place(m2, p, IN, weaponRiven(1, 0));
        place(m2, p, MAT, kuva(64));
        m2.detectAndSendChanges();
        m2.handleRivenRequest(p, RivenCyclePacket.ROLL, m2.rivenSerial(), 1);
        h.assertTrue(m2.getSlot(RES).getStack().getItem() == Items.IRON_SWORD, "结果格里的剑不能被顶掉");
        h.assertTrue(m2.getSlot(MAT).getStack().getCount() == 64, "没洗就不扣");
        m2.onContainerClosed(p);
        h.assertTrue(countItem(p, Items.IRON_SWORD) == 1, "剑退回背包");
        h.succeed();
    }

    // ==================== 单张预览时物品格锁住；换上以后按新卡 + 现在的材料重新判断 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenPreviewLocksInput(GameTestHelper h) {
        EntityPlayerMP p = fresh(h);
        RequiemEvolveMenu menu = open(p, 1);
        place(menu, p, IN, weaponRiven(3, 6));
        place(menu, p, MAT, kuva(64));
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 1);
        h.assertTrue(menu.hasRivenPreview() && menu.isRivenInputLocked(), "有预览时物品格应当锁住");
        ItemStack orig = menu.getSlot(IN).getStack().copy();
        ItemStack preview = menu.getSlot(RES).getStack().copy();

        // 左键拿、Shift、数字键换、丢出、拿着别的卡往里放：都不动
        menu.slotClick(IN, 0, ClickType.PICKUP, p);
        menu.detectAndSendChanges();
        h.assertTrue(p.inventory.getItemStack().isEmpty(), "预览时原卡拿不起来");
        menu.slotClick(IN, 0, ClickType.QUICK_MOVE, p);
        p.inventory.setInventorySlotContents(0, new ItemStack(Blocks.STONE));
        menu.slotClick(IN, 0, ClickType.SWAP, p);
        menu.slotClick(IN, 0, ClickType.THROW, p);
        menu.detectAndSendChanges();
        ItemStack other = weaponRiven(2, 1);
        p.inventory.setItemStack(other.copy());
        menu.slotClick(IN, 0, ClickType.PICKUP, p);
        menu.detectAndSendChanges();
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), orig), "预览时原卡格不该被动到");
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(RES).getStack(), preview), "预览还在");
        h.assertTrue(ItemStack.areItemStacksEqual(p.inventory.getItemStack(), other), "拿着的那张没放进去");
        p.inventory.addItemStackToInventory(p.inventory.getItemStack());
        p.inventory.setItemStack(ItemStack.EMPTY);

        // 材料格不锁：拿出赤毒、换成内融核心，预览照留
        menu.slotClick(MAT, 0, ClickType.QUICK_MOVE, p);
        place(menu, p, MAT, new ItemStack(KuvaLichItems.ENDO.get(), 64));
        menu.detectAndSendChanges();
        h.assertTrue(menu.getSlot(MAT).getStack().getItem() == KuvaLichItems.ENDO.get(), "预览时材料格还能换");
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(RES).getStack(), preview), "换材料不动预览");

        // 换上：物品格解锁，按新卡 + 内融核心重新判断，出升级预览
        menu.handleRivenRequest(p, RivenCyclePacket.SWAP, menu.rivenSerial(), 0);
        menu.detectAndSendChanges();
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(IN).getStack(), preview), "换上以后物品格是新卡");
        h.assertTrue(!menu.isRivenInputLocked(), "换上以后物品格解锁");
        h.assertTrue(!menu.getSlot(RES).getStack().isEmpty(), "换上以后应当按内融核心出升级预览");
        menu.onContainerClosed(p);
        h.assertTrue(countRivens(p, null) == 2, "关界面后两张裂罅都在（新卡 + 拿着的那张）：" + countRivens(p, null));
        h.succeed();
    }

    // ==================== 背包快满时关界面：材料格那组放不全的部分掉在脚下，不能凭空没了 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenCloseFullInventoryKeepsKuva(GameTestHelper h) {
        EntityPlayerMP p = fresh(h);
        InventoryPlayer inv = p.inventory;
        for (int i = 0; i < 33; i++) {
            inv.setInventorySlotContents(i, new ItemStack(Blocks.STONE, 64));
        }
        for (int i = 33; i < 36; i++) {
            inv.setInventorySlotContents(i, kuva(64));
        }
        RequiemEvolveMenu menu = open(p, 1);
        menu.getSlot(IN).putStack(weaponRiven(3, 8));
        menu.getSlot(MAT).putStack(kuva(64));
        menu.detectAndSendChanges();
        int total0 = countKuva(p, menu);
        int cost = RequiemEvolveMenu.rivenCycleCost(menu.getSlot(IN).getStack(), 8);
        menu.handleRivenRequest(p, RivenCyclePacket.ROLL, menu.rivenSerial(), 1);
        h.assertTrue(menu.hasRivenPreview() && countKuva(p, menu) == total0 - cost, "应当洗一次、扣 " + cost);
        h.assertTrue(menu.getSlot(MAT).getStack().getCount() == 64, "材料格从背包补满");
        menu.onContainerClosed(p);

        AxisAlignedBB box = p.getEntityBoundingBox().grow(6.0D);
        List<EntityItem> drops = h.getLevel().getEntitiesWithinAABB(EntityItem.class, box);
        int kuvaDropped = 0;
        int rivenDropped = 0;
        for (EntityItem e : drops) {
            ItemStack s = e.getItem();
            if (s.getItem() instanceof Kuva) {
                kuvaDropped += s.getCount();
            } else if (s.getItem() instanceof WeaponRivenModule) {
                rivenDropped += s.getCount();
            }
            e.setDead();
        }
        int kept = countKuva(p, null) + kuvaDropped;
        h.assertTrue(kept == total0 - cost, "赤毒一个都不能丢：背包 " + countKuva(p, null) + " + 脚下 " + kuvaDropped
                + "，应当 " + (total0 - cost));
        h.assertTrue(countRivens(p, null) + rivenDropped == 1, "原卡退回（背包满就掉在脚下）");
        h.succeed();
    }

    // ==================== 指令给的白板卡（倾向 0）、改坏的数据：价格夹在正数 ====================

    @GameTest(template = "empty", batch = RIVEN)
    public static void rivenPriceNeverBelowOne(GameTestHelper h) {
        ItemStack blank = new ItemStack(KuvaLichItems.ITEM_RIVEN_MODULE.get());
        h.assertTrue(RequiemEvolveMenu.rivenCycleCost(blank, 0) >= 1, "白板卡单次价格至少 1："
                + RequiemEvolveMenu.rivenCycleCost(blank, 0));
        h.assertTrue(RequiemEvolveMenu.rivenCycleCost(blank, -50) >= 1, "负的循环次数也至少 1");
        ItemStack big = warframeRiven(3, 0);
        KuvaItemData.updateSub(big, Reference.MOD_ID + "_modules", t -> t.setInteger("Trend", Integer.MAX_VALUE));
        int c = RequiemEvolveMenu.rivenCycleCost(big, 0);
        h.assertTrue(c >= 1 && RequiemEvolveMenu.rivenCyclePrice(big, RequiemEvolveMenu.RIVEN_MAX_ROLL) > 0,
                "倾向改成极大值不能算溢出成负价：" + c);
        h.succeed();
    }

    @AfterBatch(batch = RIVEN)
    public static void afterRiven(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }

    // ==================== 工具 ====================

    private static EntityPlayerMP fresh(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.clear();
        return p;
    }

    private static RequiemEvolveMenu open(EntityPlayerMP p, int windowId) {
        RequiemEvolveMenu menu = new RequiemEvolveMenu(windowId, p.inventory, p.world, new BlockPos(p));
        p.openContainer = menu;
        return menu;
    }

    private static ItemStack weaponRiven(int trend, int cycle) {
        // cycleModule 写进去的次数是传入值 + 1
        ItemStack s = WeaponRivenModule.cycleModule(trend, cycle - 1, WeaponRivenModule.MODE_MELEE);
        WeaponRivenModule.setCycle(s, cycle);
        return s;
    }

    private static ItemStack warframeRiven(int trend, int cycle) {
        ItemStack s = WarframeRivenModule.cycleModule(trend, cycle - 1);
        WarframeRivenModule.setCycle(s, cycle);
        return s;
    }

    private static ItemStack kuva(int n) {
        return new ItemStack(KuvaLichItems.KUVA.get(), n);
    }

    /** 光标拿着这件东西左键点第 slot 格 */
    private static void place(RequiemEvolveMenu menu, EntityPlayerMP p, int slot, ItemStack stack) {
        p.inventory.setItemStack(stack);
        menu.slotClick(slot, 0, ClickType.PICKUP, p);
        if (!p.inventory.getItemStack().isEmpty()) {
            p.inventory.addItemStackToInventory(p.inventory.getItemStack());
            p.inventory.setItemStack(ItemStack.EMPTY);
        }
    }

    private static List<ItemStack> all(EntityPlayerMP p, RequiemEvolveMenu menu) {
        List<ItemStack> out = new ArrayList<>();
        InventoryPlayer inv = p.inventory;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            out.add(inv.getStackInSlot(i));
        }
        if (menu != null) {
            out.add(menu.getSlot(IN).getStack());
            out.add(menu.getSlot(MAT).getStack());
            out.add(menu.getSlot(RES).getStack());
            out.add(p.inventory.getItemStack());
        }
        return out;
    }

    private static int countRivens(EntityPlayerMP p, RequiemEvolveMenu menu) {
        int n = 0;
        for (ItemStack s : all(p, menu)) {
            if (s.getItem() instanceof WeaponRivenModule || s.getItem() instanceof WarframeRivenModule) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static int countKuva(EntityPlayerMP p, RequiemEvolveMenu menu) {
        int n = 0;
        for (ItemStack s : all(p, menu)) {
            if (s.getItem() instanceof Kuva) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static int countItem(EntityPlayerMP p, net.minecraft.item.Item item) {
        int n = 0;
        for (ItemStack s : all(p, null)) {
            if (s.getItem() == item) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static ItemStack findRiven(EntityPlayerMP p) {
        for (ItemStack s : all(p, null)) {
            if (s.getItem() instanceof WeaponRivenModule || s.getItem() instanceof WarframeRivenModule) {
                return s;
            }
        }
        return null;
    }
}
