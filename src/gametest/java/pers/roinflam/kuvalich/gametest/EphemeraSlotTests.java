package pers.roinflam.kuvalich.gametest;

import io.netty.buffer.Unpooled;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.mc112.command.CommandBuildContext;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import pers.roinflam.kuvalich.mc112test.AfterBatch;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import net.minecraft.nbt.NBTTagCompound;
import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.init.Blocks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.ephemera.EphemeraItem;
import pers.roinflam.kuvalich.ephemera.EphemeraType;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.network.packet.WarframeModuleSyncPacket;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.world.inventory.RequiemMenuLogoutGuard;
import pers.roinflam.kuvalich.world.inventory.RequiemWarframeTableMenu;

import java.util.Arrays;
import java.util.List;

/**
 * 战甲军械库的幻纹格：放进、取出、shift 进出、换款、关界面、掉线、重登、重生，幻纹总件数一件不多一件不少
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EphemeraSlotTests {

    private static final String BATCH = "kl_ephemera_slot";
    private static final int SLOT_OFFHAND = 40;
    private static final int EPH = RequiemWarframeTableMenu.EPHEMERA_SLOT;
    /** 菜单里快捷栏第 0 格的序号 */
    private static final int HOTBAR0 = RequiemWarframeTableMenu.INV_START;

    private EphemeraSlotTests() {
    }

    private static int count(EntityPlayer p, Item item) {
        int n = 0;
        for (List<ItemStack> part : Arrays.asList(p.inventory.mainInventory, p.inventory.armorInventory,
                p.inventory.offHandInventory)) {
            for (ItemStack s : part) {
                if (s.getItem() == item) {
                    n += s.getCount();
                }
            }
        }
        return n;
    }

    private static WarframeModules wm(EntityPlayerMP p) {
        return KuvaTestKit.require(KuvaPlayerData.get().modules(p), IllegalStateException::new);
    }

    private static RequiemWarframeTableMenu open(EntityPlayerMP p) {
        RequiemWarframeTableMenu menu = new RequiemWarframeTableMenu(0, p.inventory, p.world, new BlockPos(p));
        p.openContainer = menu;
        return menu;
    }

    private static void close(EntityPlayerMP p) {
        p.closeContainer();
    }

    private static ItemStack eph(EphemeraType type, String element) {
        return EphemeraItem.create(type, element, "Vesk Arru");
    }

    /** 背包 + 能力里 + 光标上 + 开着的菜单幻纹格里一共几件幻纹（菜单格和能力是同一件的两份，开着时只数能力） */
    private static int total(EntityPlayerMP p) {
        int n = count(p, KuvaLichItems.EPHEMERA.get());
        if (!wm(p).getEphemera().isEmpty()) {
            n++;
        }
        ItemStack carried = p.inventory.getItemStack();
        if (carried.getItem() == KuvaLichItems.EPHEMERA.get()) {
            n += carried.getCount();
        }
        return n;
    }

    /** 开着的菜单里幻纹格和能力对得上，而且不是同一个对象 */
    private static void inSync(GameTestHelper h, RequiemWarframeTableMenu menu, EntityPlayerMP p, String when) {
        ItemStack inSlot = menu.getSlot(EPH).getStack();
        ItemStack inCap = wm(p).getEphemera();
        h.assertTrue(ItemStack.areItemStacksEqual(inSlot, inCap), when + "：幻纹格和能力应当一致：" + inSlot + " / " + inCap);
        h.assertTrue(inSlot.isEmpty() || inSlot != inCap, when + "：幻纹格和能力不能是同一个对象");
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void placeAndTakeWriteBack(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.SURGE, "fire");
        p.inventory.setInventorySlotContents(0, e1.copy());
        RequiemWarframeTableMenu menu = open(p);

        menu.slotClick(HOTBAR0, 0, ClickType.PICKUP, p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(p.inventory.getItemStack().isEmpty() && ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1), "放进去当场写回能力");
        inSync(h, menu, p, "放进去");
        h.assertTrue(total(p) == 1, "放进去后一共 1 件：" + total(p));

        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(p.inventory.getItemStack(), e1) && wm(p).getEphemera().isEmpty(), "拿起来当场清掉能力");
        h.assertTrue(total(p) == 1, "拿在手上一共 1 件");
        menu.slotClick(HOTBAR0 + 5, 0, ClickType.PICKUP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(p.inventory.getStackInSlot(5), e1) && total(p) == 1, "放回背包");

        // 再放进去，关界面后还在
        menu.slotClick(HOTBAR0 + 5, 0, ClickType.PICKUP, p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        close(p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1) && count(p, KuvaLichItems.EPHEMERA.get()) == 0,
                "关界面后幻纹留在格里");
        RequiemWarframeTableMenu again = open(p);
        h.assertTrue(ItemStack.areItemStacksEqual(again.getSlot(EPH).getStack(), e1), "再打开格里还是它");
        inSync(h, again, p, "再打开");
        close(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void shiftInAndOutNeverDeletes(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.ORBIT, "ice");
        ItemStack e2 = eph(EphemeraType.COIL, "poison");
        p.inventory.setInventorySlotContents(13, e1.copy());
        p.inventory.setInventorySlotContents(2, e2.copy());
        RequiemWarframeTableMenu menu = open(p);
        int e1Slot = menuIndexOf(menu, p, 13);
        int e2Slot = menuIndexOf(menu, p, 2);

        menu.slotClick(e1Slot, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1) && p.inventory.getStackInSlot(13).isEmpty(),
                "shift 点进幻纹格");
        inSync(h, menu, p, "shift 点进");

        menu.slotClick(e2Slot, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1) && ItemStack.areItemStacksEqual(p.inventory.getStackInSlot(2), e2),
                "幻纹格有东西时 shift 不替换、背包那件不动");
        h.assertTrue(total(p) == 2, "两件都在：" + total(p));

        menu.slotClick(EPH, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(wm(p).getEphemera().isEmpty() && menu.getSlot(EPH).getStack().isEmpty()
                && count(p, KuvaLichItems.EPHEMERA.get()) == 2, "shift 点回背包");

        // 背包塞满时 shift 点出去：留在格里，不丢
        menu.slotClick(e2Slot, 0, ClickType.QUICK_MOVE, p);
        for (int i = 0; i < 36; i++) {
            if (p.inventory.getStackInSlot(i).isEmpty()) {
                p.inventory.setInventorySlotContents(i, new ItemStack(Blocks.COBBLESTONE, 64));
            }
        }
        int before = count(p, KuvaLichItems.EPHEMERA.get());
        menu.slotClick(EPH, 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e2) && ItemStack.areItemStacksEqual(menu.getSlot(EPH).getStack(), e2)
                && count(p, KuvaLichItems.EPHEMERA.get()) == before, "背包满了 shift 点不出去，留在格里");

        // 圆石 shift 点不进幻纹格（也不是战甲模组，哪都不去）
        menu.slotClick(menuIndexOf(menu, p, 0), 0, ClickType.QUICK_MOVE, p);
        h.assertTrue(ItemStack.areItemStacksEqual(menu.getSlot(EPH).getStack(), e2), "圆石没挤进幻纹格");
        close(p);
        h.assertTrue(total(p) == 2, "最后还是两件：" + total(p));
        h.succeed();
    }

    /** 背包第 invIndex 格在菜单里的序号 */
    private static int menuIndexOf(RequiemWarframeTableMenu menu, EntityPlayerMP p, int invIndex) {
        for (int i = RequiemWarframeTableMenu.INV_START; i < RequiemWarframeTableMenu.INV_END; i++) {
            if (menu.getSlot(i).inventory == p.inventory && menu.getSlot(i).getSlotIndex() == invIndex) {
                return i;
            }
        }
        throw new IllegalStateException("背包格 " + invIndex + " 不在菜单里");
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void swapStylesAndHotbarKeys(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.PLUME, "fire");
        ItemStack e2 = eph(EphemeraType.WING, "electricity");
        ItemStack e3 = eph(EphemeraType.VORTEX, "magnetic");
        p.inventory.setInventorySlotContents(0, e1.copy());
        p.inventory.setInventorySlotContents(1, e2.copy());
        p.inventory.setInventorySlotContents(3, e3.copy());
        p.inventory.setInventorySlotContents(4, new ItemStack(Items.DIAMOND, 5));
        RequiemWarframeTableMenu menu = open(p);

        menu.slotClick(HOTBAR0, 0, ClickType.PICKUP, p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        // 拿着另一款点有东西的格子：换款
        menu.slotClick(HOTBAR0 + 1, 0, ClickType.PICKUP, p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e2) && ItemStack.areItemStacksEqual(p.inventory.getItemStack(), e1), "点击换款");
        inSync(h, menu, p, "点击换款");
        menu.slotClick(HOTBAR0 + 1, 0, ClickType.PICKUP, p);
        h.assertTrue(total(p) == 3, "换款后三件都在：" + total(p));

        // 数字键和快捷栏第 3 格对调
        menu.slotClick(EPH, 3, ClickType.SWAP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e3) && ItemStack.areItemStacksEqual(p.inventory.getStackInSlot(3), e2),
                "数字键换款");
        inSync(h, menu, p, "数字键换款");
        // 快捷栏第 4 格是钻石：换不进来
        menu.slotClick(EPH, 4, ClickType.SWAP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e3) && p.inventory.getStackInSlot(4).getCount() == 5,
                "数字键换不进别的东西");
        h.assertTrue(total(p) == 3, "三件都在：" + total(p));

        // Q 扔出去：能力清掉，地上多一件
        menu.slotClick(EPH, 0, ClickType.THROW, p);
        List<EntityItem> dropped = p.world.getEntitiesWithinAABB(EntityItem.class, p.getEntityBoundingBox().grow(4.0D),
                e -> e.getItem().getItem() == KuvaLichItems.EPHEMERA.get());
        h.assertTrue(wm(p).getEphemera().isEmpty() && dropped.size() == 1 && ItemStack.areItemStacksEqual(dropped.get(0).getItem(), e3),
                "扔出去的就是格里那件：" + dropped.size());
        dropped.forEach(EntityItem::setDead);
        close(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void rejectsOtherItems(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        p.inventory.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 3));
        p.inventory.setInventorySlotContents(1, new ItemStack(KuvaLichItems.WARFRAME_COMMON_MODULE.get()));
        RequiemWarframeTableMenu menu = open(p);

        menu.slotClick(HOTBAR0, 0, ClickType.PICKUP, p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(menu.getSlot(EPH).getStack().isEmpty() && p.inventory.getItemStack().getCount() == 3,
                "钻石放不进幻纹格，还在光标上");
        menu.slotClick(HOTBAR0, 0, ClickType.PICKUP, p);
        menu.slotClick(HOTBAR0 + 1, 0, ClickType.PICKUP, p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(menu.getSlot(EPH).getStack().isEmpty() && p.inventory.getItemStack().getItem() == KuvaLichItems.WARFRAME_COMMON_MODULE.get(),
                "战甲模组也放不进幻纹格");
        menu.slotClick(HOTBAR0 + 1, 0, ClickType.PICKUP, p);
        h.assertTrue(menu.getSlot(EPH).isItemValid(eph(EphemeraType.SURGE, "fire")), "幻纹放得进");

        // 绕过 mayPlace 直接塞进来（别的模组整理背包这类写法）：退回背包，不吞
        menu.getSlot(EPH).putStack(new ItemStack(Items.EMERALD, 7));
        h.assertTrue(menu.getSlot(EPH).getStack().isEmpty() && wm(p).getEphemera().isEmpty()
                && count(p, Items.EMERALD) == 7, "直接塞进来的绿宝石退回背包");
        close(p);
        h.assertTrue(count(p, Items.DIAMOND) == 3
                && count(p, KuvaLichItems.WARFRAME_COMMON_MODULE.get()) == 1
                && count(p, Items.EMERALD) == 7, "关界面后背包里的东西都在");

        // 能力里存着不是幻纹的东西（坏档）：照样装进格里、拿得出来，不在关界面时清掉
        wm(p).setEphemera(new ItemStack(Items.GOLD_INGOT, 2));
        RequiemWarframeTableMenu menu2 = open(p);
        h.assertTrue(menu2.getSlot(EPH).getStack().getItem() == Items.GOLD_INGOT, "坏档里的东西装进格里");
        close(p);
        h.assertTrue(wm(p).getEphemera().getItem() == Items.GOLD_INGOT && wm(p).getEphemera().getCount() == 2, "关界面不清掉");
        RequiemWarframeTableMenu menu3 = open(p);
        menu3.slotClick(EPH, 0, ClickType.QUICK_MOVE, p);
        close(p);
        h.assertTrue(wm(p).getEphemera().isEmpty() && count(p, Items.GOLD_INGOT) == 2, "拿得出来");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void openCloseFiftyTimesConserves(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        WarframeModules m = wm(p);
        ItemStack[] mods = new ItemStack[8];
        for (int i = 0; i < 8; i++) {
            mods[i] = new ItemStack(KuvaLichItems.WARFRAME_COMMON_MODULE.get());
            int mark = i;
            KuvaItemData.update(mods[i], t -> t.setInteger("kl_test_mark", mark));
        }
        m.setOne(mods[0].copy());
        m.setTwo(mods[1].copy());
        m.setThree(mods[2].copy());
        m.setFour(mods[3].copy());
        m.setFive(mods[4].copy());
        m.setSix(mods[5].copy());
        m.setSeven(mods[6].copy());
        m.setEight(mods[7].copy());
        ItemStack e1 = eph(EphemeraType.SURGE, "radiation");
        EphemeraItem.setColors(e1, 0x22CCFF, 0xAA3300);
        m.setEphemera(e1.copy());

        // 只开不动：打开时装格不触发写回，关界面写回的是相同内容，版本号不变
        int version = m.getVersion();
        open(p);
        close(p);
        h.assertTrue(m.getVersion() == version, "只开关一次不该改动能力：" + version + " → " + m.getVersion());

        for (int round = 0; round < 50; round++) {
            RequiemWarframeTableMenu menu = open(p);
            inSync(h, menu, p, "第 " + round + " 次打开");
            switch (round % 4) {
                case 1 -> {
                    // 拿到光标上就关界面：原版把光标上的还进背包
                    menu.slotClick(EPH, 0, ClickType.PICKUP, p);
                    close(p);
                    h.assertTrue(m.getEphemera().isEmpty() && count(p, KuvaLichItems.EPHEMERA.get()) == 1,
                            "光标上拿着关界面，进了背包");
                    RequiemWarframeTableMenu back = open(p);
                    back.slotClick(menuIndexOf(back, p, slotOfEphemera(p)), 0, ClickType.QUICK_MOVE, p);
                }
                case 2 -> {
                    menu.slotClick(EPH, 0, ClickType.QUICK_MOVE, p);
                    menu.slotClick(menuIndexOf(menu, p, slotOfEphemera(p)), 0, ClickType.QUICK_MOVE, p);
                }
                case 3 -> {
                    // 光标拿着幻纹双击空出来的幻纹格：一件堆叠上限 1，什么都收不到，放回去
                    menu.slotClick(EPH, 0, ClickType.PICKUP, p);
                    menu.slotClick(EPH, 0, ClickType.PICKUP_ALL, p);
                    h.assertTrue(p.inventory.getItemStack().getCount() == 1 && ItemStack.areItemStacksEqual(p.inventory.getItemStack(), e1),
                            "双击后光标上还是那一件");
                    menu.slotClick(EPH, 0, ClickType.PICKUP, p);
                }
                default -> {
                }
            }
            close(p);
            h.assertTrue(total(p) == 1 && ItemStack.areItemStacksEqual(m.getEphemera(), e1), "第 " + round + " 次关上后幻纹还在格里、只有一件");
        }
        ItemStack[] now = {m.getOne(), m.getTwo(), m.getThree(), m.getFour(), m.getFive(), m.getSix(), m.getSeven(), m.getEight()};
        for (int i = 0; i < 8; i++) {
            h.assertTrue(ItemStack.areItemStacksEqual(now[i], mods[i]), "第 " + i + " 格模组还在：" + now[i]);
        }
        h.assertTrue(EphemeraItem.getColor1(m.getEphemera()) == 0x22CCFF, "调过的颜色没丢");
        h.assertTrue(count(p, KuvaLichItems.WARFRAME_COMMON_MODULE.get()) == 0, "背包里没多出模组");
        h.succeed();
    }

    /** 1.12.2：数字键换格的前半段，照原用例拆出来必过；副手那一半见下一条 */
    @GameTest(template = "empty", batch = BATCH)
    public static void swapToEmptyHotbarKey(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.VORTEX, "electricity");
        wm(p).setEphemera(e1.copy());
        p.inventory.setInventorySlotContents(5, ItemStack.EMPTY);
        p.inventory.offHandInventory.set(0, ItemStack.EMPTY);
        RequiemWarframeTableMenu menu = open(p);

        menu.slotClick(EPH, 5, ClickType.SWAP, p);
        h.assertTrue(wm(p).getEphemera().isEmpty() && ItemStack.areItemStacksEqual(p.inventory.getStackInSlot(5), e1),
                "数字键换到空快捷栏格");
        inSync(h, menu, p, "数字键换出");
        menu.slotClick(EPH, 5, ClickType.SWAP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1) && p.inventory.getStackInSlot(5).isEmpty(), "数字键换回来");
        close(p);
        h.succeed();
    }

    // 1.12.2 的 Container.slotClick 只认 0～8 的数字键，没有按钮 40 的副手交换（客户端也发不出来），这条不适用
    @GameTest(template = "empty", batch = BATCH, required = false)
    public static void swapToEmptyHotbarAndOffhand(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.VORTEX, "electricity");
        wm(p).setEphemera(e1.copy());
        p.inventory.setInventorySlotContents(5, ItemStack.EMPTY);
        p.inventory.offHandInventory.set(0, ItemStack.EMPTY);
        RequiemWarframeTableMenu menu = open(p);

        menu.slotClick(EPH, 5, ClickType.SWAP, p);
        h.assertTrue(wm(p).getEphemera().isEmpty() && ItemStack.areItemStacksEqual(p.inventory.getStackInSlot(5), e1),
                "数字键换到空快捷栏格");
        inSync(h, menu, p, "数字键换出");
        menu.slotClick(EPH, 5, ClickType.SWAP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1) && p.inventory.getStackInSlot(5).isEmpty(), "数字键换回来");

        // F：副手（按钮 40）
        menu.slotClick(EPH, SLOT_OFFHAND, ClickType.SWAP, p);
        h.assertTrue(wm(p).getEphemera().isEmpty() && ItemStack.areItemStacksEqual(p.getHeldItemOffhand(), e1), "F 换到副手");
        inSync(h, menu, p, "F 换出");
        menu.slotClick(EPH, SLOT_OFFHAND, ClickType.SWAP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1) && p.getHeldItemOffhand().isEmpty(), "F 换回来");

        p.inventory.offHandInventory.set(0, new ItemStack(Items.DIAMOND, 3));
        menu.slotClick(EPH, SLOT_OFFHAND, ClickType.SWAP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1) && p.getHeldItemOffhand().getCount() == 3,
                "副手拿着别的东西换不进来");
        h.assertTrue(total(p) == 1, "一件不多一件不少：" + total(p));
        close(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void carriedFullInventoryOnClose(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.SURGE, "poison");
        wm(p).setEphemera(e1.copy());
        for (int i = 0; i < 36; i++) {
            p.inventory.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
        }
        p.inventory.offHandInventory.set(0, new ItemStack(Blocks.DIRT, 64));
        RequiemWarframeTableMenu menu = open(p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        close(p);
        List<EntityItem> dropped = p.world.getEntitiesWithinAABB(EntityItem.class, p.getEntityBoundingBox().grow(4.0D),
                e -> e.getItem().getItem() == KuvaLichItems.EPHEMERA.get());
        h.assertTrue(wm(p).getEphemera().isEmpty() && dropped.size() == 1 && ItemStack.areItemStacksEqual(dropped.get(0).getItem(), e1),
                "背包满时光标上那件掉在脚下（原版），只有一件：" + dropped.size());
        dropped.forEach(EntityItem::setDead);
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void carriedSurvivesDeathAndTravel(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.WING, "ice");
        wm(p).setEphemera(e1.copy());
        RequiemWarframeTableMenu menu = open(p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(p.inventory.getItemStack(), e1) && wm(p).getEphemera().isEmpty(), "拿到光标上");

        LivingDeathEvent cancelled = new LivingDeathEvent(p, DamageSource.GENERIC);
        cancelled.setCanceled(true);
        RequiemMenuLogoutGuard.closeArmoryBeforeDeath(cancelled);
        h.assertTrue(p.openContainer == menu && ItemStack.areItemStacksEqual(p.inventory.getItemStack(), e1), "死亡被别的模组取消就不动");

        // 真死一次（死亡不掉落，看光标上那件是不是进了背包而不是掉在地上）
        GameRules rules = h.getLevel().getGameRules();
        boolean wasKeep = rules.getBoolean("keepInventory");
        rules.setOrCreateGameRule("keepInventory", "true");
        try {
            p.setHealth(0.0F);
            p.onDeath(DamageSource.GENERIC);
        } finally {
            rules.setOrCreateGameRule("keepInventory", String.valueOf(wasKeep));
        }
        List<EntityItem> onGround = p.world.getEntitiesWithinAABB(EntityItem.class, p.getEntityBoundingBox().grow(4.0D),
                e -> e.getItem().getItem() == KuvaLichItems.EPHEMERA.get());
        h.assertTrue(onGround.isEmpty(), "死亡时光标上那件不掉地上：" + onGround.size());
        h.assertTrue(p.openContainer == p.inventoryContainer && count(p, KuvaLichItems.EPHEMERA.get()) == 1,
                "死亡前先关界面、放回背包");

        EntityPlayerMP q = KuvaTestKit.player(h);
        ItemStack e2 = eph(EphemeraType.COIL, "fire");
        wm(q).setEphemera(e2.copy());
        RequiemWarframeTableMenu qm = open(q);
        qm.slotClick(EPH, 0, ClickType.PICKUP, q);
        pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent stay = new pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent(q, -1);
        stay.setCanceled(true);
        RequiemMenuLogoutGuard.closeArmoryBeforeTravel(stay);
        h.assertTrue(q.openContainer == qm, "传送被取消就不动");
        Services.testing().fireTravelToDimension(q, -1);
        h.assertTrue(q.openContainer == q.inventoryContainer && count(q, KuvaLichItems.EPHEMERA.get()) == 1
                && wm(q).getEphemera().isEmpty(), "跨维度前先关界面、放回背包");
        h.succeed();
    }

    private static int slotOfEphemera(EntityPlayerMP p) {
        for (int i = 0; i < 36; i++) {
            if (p.inventory.getStackInSlot(i).getItem() == KuvaLichItems.EPHEMERA.get()) {
                return i;
            }
        }
        throw new IllegalStateException("背包里没有幻纹");
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void logoutWithMenuOpen(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.COIL, "impact");
        ItemStack e2 = eph(EphemeraType.ORBIT, "fire");
        p.inventory.setInventorySlotContents(0, e1.copy());
        p.inventory.setInventorySlotContents(1, e2.copy());
        RequiemWarframeTableMenu menu = open(p);
        menu.slotClick(HOTBAR0, 0, ClickType.PICKUP, p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        // 第二件拿在光标上时掉线
        menu.slotClick(HOTBAR0 + 1, 0, ClickType.PICKUP, p);
        pers.roinflam.kuvalich.world.inventory.RequiemMenuLogoutGuard.closeRequiemMenuBeforeSave(
                new PlayerEvent.PlayerLoggedOutEvent(p));
        h.assertTrue(p.openContainer == p.inventoryContainer, "掉线时先关了界面");
        h.assertTrue(ItemStack.areItemStacksEqual(wm(p).getEphemera(), e1) && count(p, KuvaLichItems.EPHEMERA.get()) == 1,
                "掉线：格里那件留在能力里，光标上那件回背包");

        EntityPlayerMP again = relog(h, p);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(again).getEphemera(), e1)
                && count(again, KuvaLichItems.EPHEMERA.get()) == 1, "重进后两件都在");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void logoutFullInventoryCarriedToInbox(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.SURGE, "fire");
        wm(p).setEphemera(e1.copy());
        for (int i = 0; i < 36; i++) {
            p.inventory.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
        }
        p.inventory.offHandInventory.set(0, new ItemStack(Blocks.DIRT, 64));
        RequiemWarframeTableMenu menu = open(p);
        menu.slotClick(EPH, 0, ClickType.PICKUP, p);
        h.assertTrue(ItemStack.areItemStacksEqual(p.inventory.getItemStack(), e1), "拿到光标上");
        RequiemMenuLogoutGuard.closeRequiemMenuBeforeSave(new PlayerEvent.PlayerLoggedOutEvent(p));

        List<EntityItem> dropped = p.world.getEntitiesWithinAABB(EntityItem.class, p.getEntityBoundingBox().grow(4.0D),
                e -> e.getItem().getItem() == KuvaLichItems.EPHEMERA.get());
        dropped.forEach(EntityItem::setDead);
        h.assertTrue(dropped.isEmpty(), "背包满时掉线不扔地上：" + dropped.size());
        h.assertTrue(p.inventory.getItemStack().isEmpty() && p.openContainer == p.inventoryContainer, "光标清空、界面关了");
        List<ItemStack> inbox = PlayerLedger.getInbox(p);
        h.assertTrue(inbox.size() == 1 && ItemStack.areItemStacksEqual(inbox.get(0), e1), "进了待领取，只有一件：" + inbox);
        h.assertTrue(wm(p).getEphemera().isEmpty() && count(p, KuvaLichItems.EPHEMERA.get()) == 0,
                "格里和背包里都没有，不会多出一件");

        EntityPlayerMP again = relog(h, p);
        List<ItemStack> after = PlayerLedger.getInbox(again);
        h.assertTrue(after.size() == 1 && ItemStack.areItemStacksEqual(after.get(0), e1), "存盘读回后待领取里还在");
        h.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void logoutPartlyFitsSplitsToInbox(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        for (int i = 0; i < 36; i++) {
            p.inventory.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
        }
        p.inventory.offHandInventory.set(0, new ItemStack(Blocks.DIRT, 64));
        p.inventory.setInventorySlotContents(5, new ItemStack(Items.DIAMOND, 50));
        RequiemWarframeTableMenu menu = open(p);
        // 光标上不是幻纹也一样处理
        p.inventory.setItemStack(new ItemStack(Items.DIAMOND, 40));
        // 走 PlayerList.remove 开头那个入口
        RequiemMenuLogoutGuard.beforeRemove(p);

        List<EntityItem> dropped = p.world.getEntitiesWithinAABB(EntityItem.class, p.getEntityBoundingBox().grow(4.0D),
                e -> e.getItem().getItem() == Items.DIAMOND);
        dropped.forEach(EntityItem::setDead);
        int inInv = count(p, Items.DIAMOND);
        int inInbox = PlayerLedger.inboxCount(p);
        h.assertTrue(dropped.isEmpty(), "地上没有：" + dropped.size());
        h.assertTrue(p.inventory.getItemStack().isEmpty() && p.openContainer == p.inventoryContainer, "光标清空、界面关了");
        h.assertTrue(inInv == 64 && inInbox == 26, "补满那一格 14 颗、其余 26 颗进待领取：背包 " + inInv + "，待领取 " + inInbox);

        // 背包有空位：照旧全回背包，待领取不变
        EntityPlayerMP q = KuvaTestKit.player(h);
        RequiemWarframeTableMenu qm = open(q);
        q.inventory.setItemStack(new ItemStack(Items.DIAMOND, 40));
        RequiemMenuLogoutGuard.closeRequiemMenuBeforeSave(new PlayerEvent.PlayerLoggedOutEvent(q));
        h.assertTrue(count(q, Items.DIAMOND) == 40 && !PlayerLedger.hasInbox(q)
                && q.inventory.getItemStack().isEmpty(), "有空位时全回背包，待领取不变");
        h.succeed();
    }

    /** 整份玩家数据存盘再读进一个新玩家对象（不进玩家列表） */
    private static EntityPlayerMP relog(GameTestHelper h, EntityPlayerMP p) {
        NBTTagCompound saved = p.writeToNBT(new NBTTagCompound());
        EntityPlayerMP again = new EntityPlayerMP(h.getLevel().getMinecraftServer(), h.getLevel(), p.getGameProfile(),
                new PlayerInteractionManager(h.getLevel()));
        again.readFromNBT(saved);
        return again;
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void survivesSaveRespawnAndSync(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        ItemStack e1 = eph(EphemeraType.WING, "poison");
        EphemeraItem.setColors(e1, 0x123456, 0x654321);
        EphemeraItem.setGradient(e1, EphemeraItem.GRADIENT_RADIAL);
        EphemeraItem.setScale(e1, 1.5F);
        EphemeraItem.setYOffset(e1, -0.25F);
        wm(p).setEphemera(e1.copy());
        wm(p).setThree(new ItemStack(KuvaLichItems.WARFRAME_COMMON_MODULE.get()));

        EntityPlayerMP loaded = relog(h, p);
        ItemStack back = wm(loaded).getEphemera();
        h.assertTrue(ItemStack.areItemStacksEqual(back, e1), "存盘读回：幻纹一模一样");
        h.assertTrue(EphemeraItem.getGradient(back) == EphemeraItem.GRADIENT_RADIAL && EphemeraItem.getScale(back) == 1.5F
                && EphemeraItem.getYOffset(back) == -0.25F && EphemeraItem.getColor2(back) == 0x654321
                && "poison".equals(EphemeraItem.getElement(back)), "外观参数和元素都在");

        // 老档没有幻纹键：读出来是空，模组不受影响
        NBTTagCompound old = wm(p).serializeNBT();
        old.removeTag("ephemera");
        WarframeModules fresh = new WarframeModules();
        fresh.deserializeNBT(old);
        h.assertTrue(fresh.getEphemera().isEmpty() && fresh.getThree().getItem() == KuvaLichItems.WARFRAME_COMMON_MODULE.get(),
                "老档缺键 = 空");

        // 死亡重生、从末地回来
        EntityPlayerMP respawned = cloneOf(h, p, true);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(respawned).getEphemera(), e1), "死亡重生后还在");
        h.assertTrue(wm(respawned).getEphemera() != wm(p).getEphemera(), "重生后新旧玩家不共用同一个对象");
        EntityPlayerMP fromEnd = cloneOf(h, respawned, false);
        h.assertTrue(ItemStack.areItemStacksEqual(wm(fromEnd).getEphemera(), e1), "从末地回来后还在");

        // 本人的同步包：第 9 项往返
        ItemStack[] mods = new ItemStack[8];
        java.util.Arrays.fill(mods, ItemStack.EMPTY);
        mods[2] = new ItemStack(KuvaLichItems.WARFRAME_COMMON_MODULE.get());
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        WarframeModuleSyncPacket.encode(new WarframeModuleSyncPacket(mods, new int[0], new int[0], e1), buf);
        WarframeModuleSyncPacket read = WarframeModuleSyncPacket.decode(buf);
        h.assertTrue(ItemStack.areItemStacksEqual(read.ephemera(), e1) && buf.readableBytes() == 0, "同步包带着幻纹、读完不剩字节");
        h.succeed();
    }

    private static EntityPlayerMP cloneOf(GameTestHelper h, EntityPlayerMP old, boolean wasDeath) {
        WorldServer level = h.getLevel();
        EntityPlayerMP fresh = new EntityPlayerMP(level.getMinecraftServer(), level, old.getGameProfile(), new PlayerInteractionManager(level));
        fresh.connection = old.connection;
        fresh.copyFrom(old, wasDeath);
        return fresh;
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void giveCommandTakesElement(GameTestHelper h) {
        EntityPlayerMP p = KuvaTestKit.player(h);
        String name = p.getGameProfile().getName();
        h.assertTrue(run(h, "kuvalich ephemera give " + name + " orbit") == 1, "不写元素能给");
        h.assertTrue(run(h, "kuvalich ephemera give " + name + " coil ice Vesk Arru") == 1, "写元素和来历能给");
        h.assertTrue(run(h, "kuvalich ephemera give " + name + " coil slash") == 0, "不是赤毒武器的元素不给");
        h.assertTrue(run(h, "kuvalich ephemera give " + name + " fire") == 0, "旧的元素名款式不给");

        ItemStack orbit = ItemStack.EMPTY;
        ItemStack coil = ItemStack.EMPTY;
        int count = 0;
        for (ItemStack s : p.inventory.mainInventory) {
            if (s.getItem() != KuvaLichItems.EPHEMERA.get()) {
                continue;
            }
            count++;
            if (EphemeraItem.getType(s) == EphemeraType.ORBIT) {
                orbit = s;
            } else if (EphemeraItem.getType(s) == EphemeraType.COIL) {
                coil = s;
            }
        }
        h.assertTrue(count == 2, "一共给了两件：" + count);
        h.assertTrue(EphemeraType.DEFAULT_ELEMENT.equals(EphemeraItem.getElement(orbit)) && EphemeraItem.getOrigin(orbit).isEmpty(),
                "不写元素按默认元素、没有来历");
        h.assertTrue("ice".equals(EphemeraItem.getElement(coil)) && "Vesk Arru".equals(EphemeraItem.getOrigin(coil)),
                "元素和来历照写");
        h.succeed();
    }

    /** 1.12.2：没有 performPrefixedCommand，自己建一份分发器整句执行（发令的是控制台），失败返回 0 */
    private static int run(GameTestHelper h, String command) {
        MinecraftServer server = h.getLevel().getMinecraftServer();
        Commands commands = new Commands(Commands.CommandSelection.of(server.isDedicatedServer()));
        KuvaBus.post(new RegisterCommandsEvent(commands.getDispatcher(), commands.getSelection(),
                CommandBuildContext.INSTANCE));
        try {
            return commands.getDispatcher().execute(command, new CommandSourceStack(server, server, command.split(" ")[0]));
        } catch (CommandSyntaxException | RuntimeException e) {
            return 0;
        }
    }

    @AfterBatch(batch = BATCH)
    public static void afterBatch(WorldServer level) {
        KuvaTestKit.afterBatch(level);
    }
}
