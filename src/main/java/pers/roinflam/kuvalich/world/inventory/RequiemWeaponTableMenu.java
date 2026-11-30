package pers.roinflam.kuvalich.world.inventory;

import net.minecraft.util.math.BlockPos;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.module.ModulePlacementValidator;
import pers.roinflam.kuvalich.base.item.AbstractWeaponModule;
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.inventory.KuvaHandlerSlot;
import pers.roinflam.kuvalich.inventory.KuvaItemHandler;
import pers.roinflam.kuvalich.item.module.weapon.WeaponRivenModule;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;
import pers.roinflam.kuvalich.nemesis.PlayerLedger;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.KuvaStackIO;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.utils.InventoryUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 武器军械库菜单（1.20.1版本，已修复无限刷模组bug）
 * Weapon Table Menu (1.20.1 version, duplication bug fixed)
 *
 * 关闭时返还武器优先快捷栏（Inventory.add）
 */
public class RequiemWeaponTableMenu extends Container {

    private final World level;
    private final BlockPos pos;
    private final EntityPlayer player;

    public KuvaItemHandler moduleHandler = null;
    public KuvaItemHandler weaponHandler = null;

    private boolean synchronize = false;

    private static final String WEAPON_MODULES = Reference.MOD_ID + "_weaponModules";
    private static final String MODULES = "modules";

    // 武器上读不出的卡（所属模组没装）：格子空着、锁住，写回武器时这一格写原样的数据
    private final NBTTagCompound[] unreadable = new NBTTagCompound[8];

    public RequiemWeaponTableMenu(int windowId, InventoryPlayer playerInventory, World level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
        this.player = playerInventory.player;

        this.moduleHandler = new KuvaItemHandler(8);
        this.weaponHandler = new KuvaItemHandler(1);

        for (int i = 0; i < 4; i++) {
            this.addSlotToContainer(new ModuleSlot(this, i, 18 + 41 * i, 12));
        }
        for (int i = 0; i < 4; i++) {
            this.addSlotToContainer(new ModuleSlot(this, i + 4, 18 + 41 * i, 39));
        }

        this.addSlotToContainer(new WeaponSlot(this, 0, 80, 67));

        for (int i = 0; i < 9; i++) {
            this.addSlotToContainer(new Slot(playerInventory, i, 8 + 18 * i, 151));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlotToContainer(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 93 + row * 18));
            }
        }

        LogUtil.debugEvent("武器军械库菜单创建", player.getName(), "位置: " + pos.toString());
    }

    /**
     * 可用槽位上限：放了武器就是 8，没放武器是 0
     *
     * <p>实现委托给 {@link ModulePlacementValidator#readModuleLimit(ItemStack)} ——
     * 图鉴一键装配也要按同一个上限找空槽，这段逻辑只该有一份。</p>
     *
     * @return 可用槽位数；军械库里没放武器时为 0
     */
    public int getModuleLimit() {
        return ModulePlacementValidator.readModuleLimit(weaponHandler.getStackInSlot(0));
    }

    public boolean isSlotUnlocked(int slotIndex) {
        return slotIndex < getModuleLimit();
    }

    /** 这一格是武器上一张读不出的卡，不能放也不能取 */
    public boolean isSlotUnreadable(int slotIndex) {
        return slotIndex >= 0 && slotIndex < unreadable.length && unreadable[slotIndex] != null;
    }

    /**
     * 把一个模组装进第一个可用空槽（供图鉴的创造模式一键装配调用）
     *
     * <p><b>目标是军械库里放着的那把武器</b>，不是玩家主手拿的东西 ——
     * 图鉴本来就只能从军械库界面进去，玩家的操作语境就是「给台面上这把武器插卡」。</p>
     *
     * <p>写入走 {@code moduleHandler} 再调既有的 {@code syncAllModulesToWeapon()}，
     * 而不是自己拼武器 NBT：那段回写逻辑（包括非武器模组会被写成空槽的防御）
     * 已经在菜单里了，绕过它等于再维护一份序列化代码。</p>
     *
     * @param module 服务端的权威模组实例
     * @return 是否真的装上了；没空位、冲突、军械库里没放武器都返回 false
     */
    public boolean installFirstAvailable(ItemStack module) {
        if (module == null || module.isEmpty()) return false;
        if (weaponHandler.getStackInSlot(0).isEmpty()) return false;

        int slot = -1;
        for (int i = 0; i < 8 && slot < 0; i++) {
            if (!isSlotUnreadable(i) && ModulePlacementValidator.canPlaceWeapon(
                    module, moduleHandler::getStackInSlot, i, getModuleLimit())) {
                slot = i;
            }
        }
        if (slot < 0) return false;

        moduleHandler.setStackInSlot(slot, module);
        syncAllModulesToWeapon();
        detectAndSendChanges();
        LogUtil.debugEvent("图鉴一键装配（武器）", module.getDisplayName(), "槽位: " + slot);
        return true;
    }

    @Override
    public @Nonnull ItemStack transferStackInSlot(@Nonnull EntityPlayer player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);

        if (slot == null || !slot.getHasStack()) return itemstack;

        ItemStack slotStack = slot.getStack();
        itemstack = slotStack.copy();

        if (index < 9) {
            if (index == 8) {
                LogUtil.debug("Shift取出武器: " + slotStack.getDisplayName());
                if (!level.isRemote) { syncAllModulesToWeapon(); }
                if (!this.mergeItemStack(slotStack, 9, 45, true)) {
                    LogUtil.debug("背包已满，无法转移武器");
                    return ItemStack.EMPTY;
                }
                if (!level.isRemote) {
                    LogUtil.debug("武器被取出，清空所有模组槽");
                    for (int i = 0; i < 8; i++) {
                        this.getSlot(i).putStack(ItemStack.EMPTY);
                        this.moduleHandler.setStackInSlot(i, ItemStack.EMPTY);
                    }
                    this.detectAndSendChanges();
                }
            } else {
                LogUtil.debug("从模组槽位" + index + "转移到背包: " + slotStack.getDisplayName());
                if (!this.mergeItemStack(slotStack, 9, 45, true)) {
                    LogUtil.debug("背包已满，无法转移");
                    return ItemStack.EMPTY;
                }
            }
        } else {
            boolean transferred = false;
            if (itemstack.getItem() instanceof AbstractWeaponModule) {
                int limit = getModuleLimit();
                for (int i = 0; i < limit; i++) {
                    if (this.mergeItemStack(slotStack, i, i + 1, false)) {
                        transferred = true; break;
                    }
                }
                if (!transferred) return ItemStack.EMPTY;
            } else if (WeaponModuleHandler.hasBase(itemstack)) {
                if (!this.mergeItemStack(slotStack, 8, 9, false)) return ItemStack.EMPTY;
                transferred = true;
            } else {
                return ItemStack.EMPTY;
            }
        }

        if (slotStack.isEmpty()) { slot.putStack(ItemStack.EMPTY); } else { slot.onSlotChanged(); }
        if (slotStack.getCount() == itemstack.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, slotStack);
        return itemstack;
    }

    private void syncAllModulesToWeapon() {
        ItemStack weaponItemStack = weaponHandler.getStackInSlot(0);
        if (weaponItemStack == null || weaponItemStack.isEmpty()) return;
        try {
            weaponItemStack = weaponItemStack.copy();
            NBTTagCompound[] displaced = new NBTTagCompound[8];
            KuvaItemData.writeStacks(weaponItemStack, WEAPON_MODULES, MODULES, slotsForWrite(displaced));
            weaponHandler.setStackInSlot(0, weaponItemStack);
            displacedToInbox(displaced);
            this.inventorySlots.get(8).putStack(weaponItemStack);
            LogUtil.debug("武器模组数据同步完成（Shift转移前）");
        } catch (Exception e) { LogUtil.error("同步武器模组数据时发生错误", e); }
    }

    // 固定 8 格：不是武器模组的写成空格，读不出的写原样
    private List<KuvaStackIO.Loaded> slotsForWrite(NBTTagCompound[] displaced) {
        List<KuvaStackIO.Loaded> out = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) {
            ItemStack moduleStack = moduleHandler.getStackInSlot(i);
            boolean module = moduleStack != null && !moduleStack.isEmpty()
                    && moduleStack.getItem() instanceof AbstractWeaponModule;
            if (unreadable[i] != null) {
                if (!module) {
                    out.add(KuvaStackIO.Loaded.unreadable(unreadable[i]));
                    continue;
                }
                // 格子锁着放不进来，走到这里是绕过了 mayPlace；两样只能存一样，留实打实的这张，原来的等写进武器以后挪进收件箱
                displaced[i] = unreadable[i];
            }
            out.add(KuvaStackIO.Loaded.of(module ? moduleStack : ItemStack.EMPTY));
        }
        return out;
    }

    // 新的模组表已经换进武器格以后才调：写一半抛出时原数据还在武器上，不会两边各一份
    private void displacedToInbox(NBTTagCompound[] displaced) {
        for (int i = 0; i < 8; i++) {
            if (displaced[i] == null) {
                continue;
            }
            unreadable[i] = null;
            PlayerLedger.displacedToInbox(player, displaced[i], "武器军械库第 " + i + " 格是读不出的卡，却放进了 "
                    + moduleHandler.getStackInSlot(i).getDisplayName());
        }
    }

    /**
     * 关闭时返还武器：使用 Inventory.add() 优先快捷栏
     */
    @Override
    public ItemStack slotClick(int slotId, int dragType, ClickType clickType, EntityPlayer player) {
        if (RequiemMenuClicks.refuse(this, player)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = super.slotClick(slotId, dragType, clickType, player);
        RequiemMenuClicks.afterClick(this, player);
        return result;
    }

    @Override
    public void onContainerClosed(@Nonnull EntityPlayer player) {
        RequiemMenuClicks.returnCarried(player);
        super.onContainerClosed(player);

        if (!level.isRemote) {
            ItemStack weaponStack = weaponHandler.getStackInSlot(0);
            if (!weaponStack.isEmpty()) {
                // 注意：这里返还的是军械库里那把武器本体。用 add 的返回值判断的话，
                //    背包满的创造模式玩家关一次菜单就丢一把武器（add 抹掉物品还返回 true，
                //    drop 进不去，下面照样把槽位清空）。
                InventoryUtil.giveOrDrop(player, weaponStack);
                weaponHandler.setStackInSlot(0, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public boolean canInteractWith(@Nonnull EntityPlayer player) {
        return player.world.equals(this.level) && new BlockPos(player).distanceSq(this.pos) <= 64;
    }

    // ============================== 内部槽位类 ==============================

    public static class WeaponSlot extends KuvaHandlerSlot {
        private final RequiemWeaponTableMenu menu;

        public WeaponSlot(RequiemWeaponTableMenu menu, int index, int xPosition, int yPosition) {
            super(menu.weaponHandler, index, xPosition, yPosition);
            this.menu = menu;
        }

        @Override
        public boolean isItemValid(@Nonnull ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            if (!menu.weaponHandler.getStackInSlot(0).isEmpty()) return false;
            if (!WeaponModuleHandler.hasBase(stack)) return false;
            return super.isItemValid(stack);
        }

        // 只放一件：可叠的物品整组放进来再拿走一半，拿走的和留下的会各带一份模组。
        // 点击、拖放、数字键走带参数的那个，Shift 移入（moveItemStackTo）走不带参数的，两个都要压
        @Override
        public int getSlotStackLimit() {
            return 1;
        }

        @Override
        public int getItemStackLimit(@Nonnull ItemStack stack) {
            return 1;
        }

        @Override
        public void putStack(@Nonnull ItemStack weaponItemStack) {
            try {
                if (weaponItemStack == null || weaponItemStack.isEmpty()) {
                    if (!menu.level.isRemote && !menu.synchronize) {
                        LogUtil.debugEvent("武器从军械库移除", "清空模组", "清空所有8个模组槽位");
                        for (int i = 0; i < 8; i++) {
                            menu.getSlot(i).putStack(ItemStack.EMPTY);
                            menu.moduleHandler.setStackInSlot(i, ItemStack.EMPTY);
                        }
                    }
                    // 上面清格子时武器可能还在格子里、会被写回一次，锁着的那几格要等写完再放掉
                    Arrays.fill(menu.unreadable, null);
                    super.putStack(weaponItemStack);
                    return;
                }
                // 日志用的上限也走同一套判定（NBT 显式值优先，否则按武器等级算），
                // 只读 NBT 的话等级门槛生效时这条日志会报一个不对的数字
                int limit = ModulePlacementValidator.readModuleLimit(weaponItemStack);

                LogUtil.debugEvent("武器放入军械库", "武器",
                        weaponItemStack.getDisplayName() + " (槽位限制: " + limit + ")");

                List<KuvaStackIO.Loaded> loaded = KuvaItemData.readStacks(weaponItemStack, WEAPON_MODULES, MODULES);
                if (loaded.isEmpty()) { Arrays.fill(menu.unreadable, null); super.putStack(weaponItemStack); return; }

                int loadedCount = 0;
                // 同步写回后也会走到这里，按换上去的这件重新认一遍；先读进局部的，读完再换，中途抛了不会把锁格清掉
                NBTTagCompound[] found = new NBTTagCompound[8];
                menu.synchronize = true;
                // 加载时**不能**按 limit 截断，必须把 8 格全读出来。
                //
                //    这里原先是 Math.min(limit, ...)。槽位数恒为 8 的时候没事，
                //    但只要上限一旦小于武器上已装的模组数，超出的那些就不会被读进 handler；
                //    而关闭菜单时 syncAllModulesToWeapon() 会把**全部 8 格**写回武器 NBT，
                //    没读进来的那几格是空的 —— 玩家的模组就这么被静默销毁了。
                //
                //    槽位现在固定 8、这条路径走不到，但这个写法本身就是错的：
                //    「上限」管的是能不能**放新的**，不该决定「已经装着的能不能读出来」。
                //    留着截断等于给将来任何槽位限制埋一颗静默毁档的雷。
                for (int i = 0; i < Math.min(8, loaded.size()); i++) {
                    KuvaStackIO.Loaded slot = loaded.get(i);
                    if (slot.unreadable()) {
                        found[i] = slot.raw();
                        continue;
                    }
                    ItemStack stack = slot.stack();
                    if (!stack.isEmpty()) {
                        menu.getSlot(i).putStack(stack);
                        menu.moduleHandler.setStackInSlot(i, stack);
                        loadedCount++;
                    }
                }
                System.arraycopy(found, 0, menu.unreadable, 0, found.length);
                menu.synchronize = false;
                LogUtil.debugEvent("模组加载完成", weaponItemStack.getDisplayName(),
                        "成功加载 " + loadedCount + " 个模组（限制: " + limit + "）");
            } catch (Exception e) {
                LogUtil.error("武器放入军械库时发生错误", e);
                // 清格子时别写回武器：写回的是清空以后的 8 格，武器上的卡会跟着没了
                menu.synchronize = true;
                for (int i = 0; i < 8; i++) {
                    menu.getSlot(i).putStack(ItemStack.EMPTY);
                    menu.moduleHandler.setStackInSlot(i, ItemStack.EMPTY);
                }
            } finally {
                menu.synchronize = false;
            }
            super.putStack(weaponItemStack);
        }
    }

    public static class ModuleSlot extends KuvaHandlerSlot {
        private final RequiemWeaponTableMenu menu;
        private final int slotIndex;

        public ModuleSlot(RequiemWeaponTableMenu menu, int index, int xPosition, int yPosition) {
            super(menu.moduleHandler, index, xPosition, yPosition);
            this.menu = menu;
            this.slotIndex = index;
        }

        @Override
        public ItemStack onTake(@Nonnull EntityPlayer player, @Nonnull ItemStack stack) {
            ItemStack result = super.onTake(player, stack);
            if (!menu.level.isRemote) {
                try {
                    LogUtil.debugEvent("模组从军械库取出", stack.getDisplayName(), "槽位: " + slotIndex);
                    syncWeaponNBT();
                } catch (Exception e) { LogUtil.error("模组取出时同步失败", e); }
            }
            return result;
        }

        /**
         * 判定本身已抽到 {@link ModulePlacementValidator}，与战甲军械库、
         * 图鉴一键装配共用同一份实现 —— 三处各写一份的话，改一条规则要同步改三处。
         *
         * <p>留在这里的只有两条属于「军械库菜单」而不属于「放置规则」的前置条件：
         * 物品非空，以及军械库里得先放了武器。槽位未解锁时的那条 debug 日志也留着。</p>
         */
        @Override
        public boolean isItemValid(@Nonnull ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            if (menu.weaponHandler.getStackInSlot(0).isEmpty()) return false;
            if (menu.isSlotUnreadable(slotIndex)) return false;
            if (!menu.isSlotUnlocked(slotIndex)) {
                LogUtil.debug("槽位 " + slotIndex + " 未解锁，当前限制: " + menu.getModuleLimit());
                return false;
            }
            if (!ModulePlacementValidator.canPlaceWeapon(
                    stack, menu.moduleHandler::getStackInSlot, slotIndex, menu.getModuleLimit())) {
                return false;
            }
            return super.isItemValid(stack);
        }

        @Override
        public void putStack(@Nonnull ItemStack stack) {
            super.putStack(stack);
            if (!menu.synchronize && !menu.level.isRemote) {
                try {
                    if (stack != null && !stack.isEmpty()) {
                        LogUtil.debugEvent("模组装备到军械库", stack.getDisplayName(), "槽位: " + slotIndex);
                    }
                    syncWeaponNBT();
                } catch (Exception e) { LogUtil.error("模组装备时同步失败", e); }
            }
        }

        @Override
        public void onSlotChanged() {
            super.onSlotChanged();
            if (!menu.level.isRemote && !menu.synchronize) {
                try {
                    LogUtil.debug("模组槽位" + slotIndex + "内容变化，触发同步");
                    syncWeaponNBT();
                } catch (Exception e) { LogUtil.error("槽位变化同步失败", e); }
            }
        }

        private void syncWeaponNBT() {
            ItemStack weaponItemStack = menu.weaponHandler.getStackInSlot(0);
            if (weaponItemStack == null || weaponItemStack.isEmpty() || !WeaponModuleHandler.hasBase(weaponItemStack)) return;
            try {
                weaponItemStack = weaponItemStack.copy();
                NBTTagCompound[] displaced = new NBTTagCompound[8];
                KuvaItemData.writeStacks(weaponItemStack, WEAPON_MODULES, MODULES, menu.slotsForWrite(displaced));
                menu.weaponHandler.setStackInSlot(0, weaponItemStack);
                menu.displacedToInbox(displaced);
                menu.inventorySlots.get(8).putStack(weaponItemStack);
                if (menu.player instanceof EntityPlayerMP serverPlayer) { serverPlayer.openContainer.detectAndSendChanges(); }
                LogUtil.debug("武器NBT同步成功");
            } catch (Exception e) { LogUtil.error("同步武器NBT时发生错误", e); }
        }
    }
}
