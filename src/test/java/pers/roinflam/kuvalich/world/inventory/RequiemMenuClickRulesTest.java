package pers.roinflam.kuvalich.world.inventory;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.inventory.KuvaHandlerSlot;
import pers.roinflam.kuvalich.inventory.KuvaItemHandler;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 1.12.2 的 Container 点击和 1.20.1 不一样的三处：拿空格子不回调 putStack、点击对不上时不同步、
 * 关界面时光标上的东西扔地上。每条都用一个照安魂界面写法搭的小菜单走原版 slotClick，
 * 断言东西总数不变；另各配一个不补的对照，证明这条测试抓得住。
 */
public class RequiemMenuClickRulesTest {

    private static final String MODS = "mods";

    @BeforeAll
    static void boot() {
        Bootstrap.register();
    }

    // ---------- 拿空格子：武器格清模组格 ----------

    @Test
    void takingWeaponOutClearsModuleSlotsOnEveryPath() {
        int[][] clicks = {
                {0, ClickType.PICKUP.ordinal()},   // 左键拿
                {1, ClickType.PICKUP.ordinal()},   // 右键拿（一件，拿一半也是整件）
                {0, ClickType.THROW.ordinal()},    // Q
                {1, ClickType.THROW.ordinal()},    // Ctrl+Q
                {3, ClickType.SWAP.ordinal()},     // 数字键 4 换到空的快捷栏格
        };
        for (int[] click : clicks) {
            FakePlayer player = FakePlayer.create();
            WeaponBench bench = new WeaponBench(player.inventory, true);
            bench.loadWeapon(weaponWithModules(8));
            assertEquals(8, bench.totalModules(player), "放武器之后");

            bench.slotClick(WeaponBench.WEAPON_SLOT, click[0], ClickType.values()[click[1]], player);

            assertTrue(bench.weapon.getStackInSlot(0).isEmpty(), "武器应已拿走：" + describe(click));
            assertEquals(0, bench.moduleSlotsFilled(), "模组格没清：" + describe(click));
            assertEquals(8, bench.totalModules(player), "模组总数变了：" + describe(click));
        }
    }

    @Test
    void withoutTheFixLeftClickDuplicatesModules() {
        FakePlayer player = FakePlayer.create();
        WeaponBench bench = new WeaponBench(player.inventory, false);
        bench.loadWeapon(weaponWithModules(8));
        bench.slotClick(WeaponBench.WEAPON_SLOT, 0, ClickType.PICKUP, player);
        assertEquals(16, bench.totalModules(player));
    }

    // ---------- 点击之后补同步：旧预览不能拿 ----------

    @Test
    void staleUpgradePreviewIsGoneAfterInputTakenWithoutSync() {
        assertEquals(1, runPreviewExploit(true));
    }

    @Test
    void withoutSyncAfterClickStalePreviewDuplicates() {
        assertEquals(2, runPreviewExploit(false));
    }

    /**
     * 改过的客户端在两次同步之间连发：拿走输入、放进背包、拿结果格。服务端只调 slotClick，
     * 不调 detectAndSendChanges（1.12.2 点击结果对不上时就是这样）。返回最后玩家手里的「件数」：
     * 输入算 1 件，升级后的产物也算 1 件
     */
    private static int runPreviewExploit(boolean syncAfterClick) {
        FakePlayer player = FakePlayer.create();
        PreviewBench bench = new PreviewBench(player.inventory, syncAfterClick);
        bench.input.setStackInSlot(0, new ItemStack(Items.DIAMOND_SWORD));
        bench.detectAndSendChanges();
        assertTrue(bench.previewMode, "放进去以后应出预览");

        bench.slotClick(PreviewBench.INPUT_SLOT, 0, ClickType.PICKUP, player);
        bench.slotClick(PreviewBench.INV_START, 0, ClickType.PICKUP, player);
        bench.slotClick(PreviewBench.RESULT_SLOT, 0, ClickType.PICKUP, player);
        bench.onContainerClosed(player);

        int swords = 0;
        for (ItemStack s : player.everything()) {
            if (s.getItem() == Items.DIAMOND_SWORD) {
                swords += s.getCount();
            }
        }
        return swords + countSword(bench.input.getStackInSlot(0));
    }

    private static int countSword(ItemStack s) {
        return s.getItem() == Items.DIAMOND_SWORD ? s.getCount() : 0;
    }

    // ---------- 关界面：光标上的东西回背包 ----------

    @Test
    void carriedStackGoesBackToInventoryOnClose() {
        FakePlayer player = FakePlayer.create();
        PreviewBench bench = new PreviewBench(player.inventory, true);
        player.inventory.setItemStack(new ItemStack(Items.PAPER, 16));

        bench.onContainerClosed(player);

        assertTrue(player.inventory.getItemStack().isEmpty());
        assertEquals(0, player.dropped.size(), "有空位时不该扔地上");
        assertEquals(16, countPaper(player.everything()));
    }

    @Test
    void carriedStackWithFullInventoryIsConserved() {
        FakePlayer player = FakePlayer.create();
        for (int i = 0; i < 36; i++) {
            player.inventory.setInventorySlotContents(i, new ItemStack(Items.STICK, 64));
        }
        player.inventory.setInventorySlotContents(5, new ItemStack(Items.PAPER, 60));
        PreviewBench bench = new PreviewBench(player.inventory, true);
        player.inventory.setItemStack(new ItemStack(Items.PAPER, 16));

        bench.onContainerClosed(player);

        assertTrue(player.inventory.getItemStack().isEmpty());
        assertEquals(76, countPaper(player.everything()));
        assertEquals(64, player.inventory.getStackInSlot(5).getCount());
    }

    @Test
    void vanillaCloseDropsCarriedEvenWithRoom() {
        FakePlayer player = FakePlayer.create();
        Container plain = new Container() {
            @Override
            public boolean canInteractWith(EntityPlayer p) {
                return true;
            }
        };
        player.inventory.setItemStack(new ItemStack(Items.PAPER, 16));
        plain.onContainerClosed(player);
        assertEquals(1, player.dropped.size());
    }

    private static int countPaper(List<ItemStack> stacks) {
        int n = 0;
        for (ItemStack s : stacks) {
            if (s.getItem() == Items.PAPER) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static String describe(int[] click) {
        return ClickType.values()[click[1]] + " " + click[0];
    }

    private static ItemStack weaponWithModules(int n) {
        ItemStack weapon = new ItemStack(Items.DIAMOND_SWORD);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(MODS, n);
        weapon.setTagCompound(tag);
        return weapon;
    }

    private static int modulesOn(ItemStack s) {
        if (s.getItem() == Items.DIAMOND_SWORD && s.hasTagCompound()) {
            return s.getTagCompound().getInteger(MODS) * s.getCount();
        }
        return s.getItem() == Items.PAPER ? s.getCount() : 0;
    }

    // ---------- 照武器军械库搭的小菜单 ----------

    /** 0~7 模组格，8 武器格，9~44 背包。武器格放武器时按武器上的数摆模组卡、清空时清模组格，同武器军械库 */
    static final class WeaponBench extends Container {
        static final int WEAPON_SLOT = 8;
        final KuvaItemHandler modules = new KuvaItemHandler(8);
        final KuvaItemHandler weapon = new KuvaItemHandler(1);

        WeaponBench(InventoryPlayer inv, boolean fixed) {
            for (int i = 0; i < 8; i++) {
                addSlotToContainer(new KuvaHandlerSlot(modules, i, 0, 0));
            }
            addSlotToContainer(fixed ? new BenchWeaponSlot(this) : new UnfixedWeaponSlot(this));
            for (int i = 0; i < 36; i++) {
                addSlotToContainer(new Slot(inv, i, 0, 0));
            }
        }

        void loadWeapon(ItemStack stack) {
            getSlot(WEAPON_SLOT).putStack(stack);
        }

        int moduleSlotsFilled() {
            int n = 0;
            for (int i = 0; i < 8; i++) {
                if (!modules.getStackInSlot(i).isEmpty()) {
                    n++;
                }
            }
            return n;
        }

        /** 台上的模组格 + 台外每把武器带的 + 散的模组卡；武器在台上时它带的那份就是模组格，不重复算 */
        int totalModules(FakePlayer player) {
            int n = moduleSlotsFilled();
            for (ItemStack s : player.everything()) {
                n += modulesOn(s);
            }
            return n;
        }

        @Override
        public boolean canInteractWith(EntityPlayer p) {
            return true;
        }

        @Override
        public ItemStack transferStackInSlot(EntityPlayer p, int index) {
            return ItemStack.EMPTY;
        }
    }

    static class BenchWeaponSlot extends KuvaHandlerSlot {
        private final WeaponBench bench;

        BenchWeaponSlot(WeaponBench bench) {
            super(bench.weapon, 0, 0, 0);
            this.bench = bench;
        }

        @Override
        public int getSlotStackLimit() {
            return 1;
        }

        @Override
        public int getItemStackLimit(ItemStack stack) {
            return 1;
        }

        @Override
        public void putStack(ItemStack stack) {
            int n = stack.isEmpty() ? 0 : modulesOn(stack);
            for (int i = 0; i < 8; i++) {
                bench.modules.setStackInSlot(i, i < n ? new ItemStack(Items.PAPER) : ItemStack.EMPTY);
            }
            super.putStack(stack);
        }
    }

    /** 修之前的写法：拿走只取物品，不回调 putStack */
    static final class UnfixedWeaponSlot extends BenchWeaponSlot {
        UnfixedWeaponSlot(WeaponBench bench) {
            super(bench);
        }

        @Override
        public ItemStack decrStackSize(int amount) {
            return getItemHandler().extractItem(0, amount, false);
        }
    }

    // ---------- 照安魂之融的升级预览搭的小菜单 ----------

    /** 0 输入格，1 结果格，2~37 背包。同步时按输入出预览；拿结果时消耗输入，同安魂之融的模组升级 */
    static final class PreviewBench extends Container {
        static final int INPUT_SLOT = 0;
        static final int RESULT_SLOT = 1;
        static final int INV_START = 2;
        final KuvaItemHandler input = new KuvaItemHandler(1);
        final KuvaItemHandler result = new KuvaItemHandler(1);
        final boolean syncAfterClick;
        boolean previewMode;
        private ItemStack lastInput = ItemStack.EMPTY;

        PreviewBench(InventoryPlayer inv, boolean syncAfterClick) {
            this.syncAfterClick = syncAfterClick;
            addSlotToContainer(new KuvaHandlerSlot(input, 0, 0, 0));
            addSlotToContainer(new KuvaHandlerSlot(result, 0, 0, 0) {
                @Override
                public boolean isItemValid(ItemStack stack) {
                    return false;
                }

                @Override
                public ItemStack onTake(EntityPlayer p, ItemStack stack) {
                    if (previewMode) {
                        input.setStackInSlot(0, ItemStack.EMPTY);
                        previewMode = false;
                    }
                    return super.onTake(p, stack);
                }
            });
            for (int i = 0; i < 36; i++) {
                addSlotToContainer(new Slot(inv, i, 0, 0));
            }
        }

        @Override
        public void detectAndSendChanges() {
            ItemStack in = input.getStackInSlot(0);
            if (!ItemStack.areItemStacksEqual(in, lastInput)) {
                if (previewMode) {
                    result.setStackInSlot(0, ItemStack.EMPTY);
                    previewMode = false;
                }
                if (!in.isEmpty() && result.getStackInSlot(0).isEmpty()) {
                    ItemStack upgraded = in.copy();
                    upgraded.setStackDisplayName("upgraded");
                    result.setStackInSlot(0, upgraded);
                    previewMode = true;
                }
                lastInput = in.copy();
            }
            super.detectAndSendChanges();
        }

        @Override
        public ItemStack slotClick(int slotId, int dragType, ClickType clickType, EntityPlayer player) {
            if (RequiemMenuClicks.refuse(this, player)) {
                return ItemStack.EMPTY;
            }
            ItemStack r = super.slotClick(slotId, dragType, clickType, player);
            if (syncAfterClick) {
                RequiemMenuClicks.afterClick(this, player);
            }
            return r;
        }

        @Override
        public void onContainerClosed(EntityPlayer player) {
            RequiemMenuClicks.returnCarried(player);
            super.onContainerClosed(player);
            InventoryUtilBridge.give(player, input);
            if (previewMode) {
                result.setStackInSlot(0, ItemStack.EMPTY);
            } else {
                InventoryUtilBridge.give(player, result);
            }
        }

        @Override
        public boolean canInteractWith(EntityPlayer p) {
            return true;
        }

        @Override
        public ItemStack transferStackInSlot(EntityPlayer p, int index) {
            return ItemStack.EMPTY;
        }
    }

    static final class InventoryUtilBridge {
        static void give(EntityPlayer player, KuvaItemHandler handler) {
            ItemStack s = handler.getStackInSlot(0);
            if (!s.isEmpty()) {
                pers.roinflam.kuvalich.utils.InventoryUtil.giveOrDrop(player, s);
                handler.setStackInSlot(0, ItemStack.EMPTY);
            }
        }
    }

    // ---------- 不建世界的玩家 ----------

    /** 跳过构造（EntityPlayer 的构造要真世界），只填点击要用的字段；扔出去的东西记下来 */
    static final class FakePlayer extends EntityPlayer {
        List<ItemStack> dropped;

        @SuppressWarnings("ConstantConditions")
        private FakePlayer() {
            super(null, null);
        }

        static FakePlayer create() {
            try {
                Field f = Unsafe.class.getDeclaredField("theUnsafe");
                f.setAccessible(true);
                Unsafe unsafe = (Unsafe) f.get(null);
                FakePlayer p = (FakePlayer) unsafe.allocateInstance(FakePlayer.class);
                p.dropped = new ArrayList<>();
                Field inv = EntityPlayer.class.getDeclaredField("inventory");
                inv.setAccessible(true);
                inv.set(p, new InventoryPlayer(p));
                p.world = (World) unsafe.allocateInstance(WorldServer.class);
                return p;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        List<ItemStack> everything() {
            List<ItemStack> out = new ArrayList<>(dropped);
            out.add(inventory.getItemStack());
            out.addAll(inventory.mainInventory);
            return out;
        }

        @Override
        public EntityItem dropItem(ItemStack stack, boolean unused) {
            dropped.add(stack.copy());
            return null;
        }

        // 跳过了构造，dataManager 是空的，血量读不出来
        @Override
        public boolean isEntityAlive() {
            return true;
        }

        @Override
        public String getName() {
            return "fake";
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }
    }
}
