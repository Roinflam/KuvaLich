package pers.roinflam.kuvalich.world.inventory;

import net.minecraft.util.math.BlockPos;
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
import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.base.item.AbstractWarframeModule;
import pers.roinflam.kuvalich.capability.WarframeModules;
import pers.roinflam.kuvalich.inventory.KuvaHandlerSlot;
import pers.roinflam.kuvalich.inventory.KuvaItemHandler;
import pers.roinflam.kuvalich.item.module.warframe.WarframeRivenModule;
import pers.roinflam.kuvalich.platform.KuvaPlayerData;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.InventoryUtil;

/**
 * 战甲军械库菜单
 * Warframe Table Menu
 *
 * 非法物品返还优先快捷栏（Inventory.add）
 */
public class RequiemWarframeTableMenu extends Container {

    private final World level;
    private final BlockPos pos;
    private final EntityPlayer player;

    public KuvaItemHandler moduleHandler = null;

    /** 槽位表：0~7 模组格，8~43 背包（先快捷栏后主背包），44 幻纹格 */
    public static final int INV_START = 8;
    public static final int INV_END = 44;
    public static final int EPHEMERA_SLOT = 44;

    /** 单格、不覆写 onContentsChanged：打开时往里装东西不会触发写回，写回只走 {@link EphemeraSlot} */
    public final KuvaItemHandler ephemeraHandler = new KuvaItemHandler(1);

    public RequiemWarframeTableMenu(int windowId, InventoryPlayer playerInventory, World level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
        this.player = playerInventory.player;

        this.moduleHandler = new KuvaItemHandler(8);

        for (int i = 0; i < 4; i++) {
            this.addSlotToContainer(new ModuleSlot(this, i, 18 + 41 * i, 12));
        }
        for (int i = 0; i < 4; i++) {
            this.addSlotToContainer(new ModuleSlot(this, i + 4, 18 + 41 * i, 39));
        }

        if (!level.isRemote) {
            loadModulesFromCapability(playerInventory.player);
        }

        for (int i = 0; i < 9; i++) {
            this.addSlotToContainer(new Slot(playerInventory, i, 8 + 18 * i, 122));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlotToContainer(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 64 + row * 18));
            }
        }

        // 追加在最后，背包那 36 格的序号不动；界面会重新摆位置
        this.addSlotToContainer(new EphemeraSlot(this, 8, 12));
        if (!level.isRemote) {
            loadEphemeraFromCapability(playerInventory.player);
        }
    }

    private void loadEphemeraFromCapability(EntityPlayer player) {
        try {
            WarframeModules wm = KuvaPlayerData.get().modules(player);
            if (wm != null) {
                ephemeraHandler.setStackInSlot(0, wm.getEphemera().copy());
            }
        } catch (Exception e) { LogUtil.error("加载幻纹格时发生错误", e); }
    }

    boolean isClientSide() {
        return level.isRemote;
    }

    /** 玩家数据里这一格（8 是幻纹格）是读不出的东西：格子空着，不让往里放。只在服务端判 */
    boolean slotUnreadable(int index) {
        if (level.isRemote) {
            return false;
        }
        WarframeModules wm = KuvaPlayerData.get().modules(player);
        return wm != null && wm.isUnreadable(index);
    }

    /** 幻纹格写回玩家能力，写的是拷贝；客户端什么都不做 */
    void writeBackEphemera() {
        if (level.isRemote) {
            return;
        }
        try {
            WarframeModules wm = KuvaPlayerData.get().modules(player);
            if (wm != null) {
                wm.setEphemera(ephemeraHandler.getStackInSlot(0).copy());
            }
        } catch (Exception e) { LogUtil.error("幻纹格写回时发生错误", e); }
    }

    /**
     * 调整面板改完的那件换进幻纹格并当场写回。不能等关界面再存：死亡、跨维度那两条路上关界面时能力已经失效，
     * 那次写回什么都不做
     */
    public void replaceEphemera(ItemStack stack) {
        ephemeraHandler.setStackInSlot(0, stack);
        writeBackEphemera();
    }

    void returnToPlayer(ItemStack stack) {
        InventoryUtil.giveOrDrop(player, stack);
    }

    private void loadModulesFromCapability(EntityPlayer player) {
        try {
            WarframeModules warframeModules = KuvaPlayerData.get().modules(player);
            if (warframeModules != null) {
                this.moduleHandler.insertItem(0, warframeModules.getOne(), false);
                this.moduleHandler.insertItem(1, warframeModules.getTwo(), false);
                this.moduleHandler.insertItem(2, warframeModules.getThree(), false);
                this.moduleHandler.insertItem(3, warframeModules.getFour(), false);
                this.moduleHandler.insertItem(4, warframeModules.getFive(), false);
                this.moduleHandler.insertItem(5, warframeModules.getSix(), false);
                this.moduleHandler.insertItem(6, warframeModules.getSeven(), false);
                this.moduleHandler.insertItem(7, warframeModules.getEight(), false);
                LogUtil.debugEvent("战甲军械库菜单创建", player.getName(), "已加载玩家的战甲模组配置");
            }
        } catch (Exception e) { LogUtil.error("加载战甲模组时发生错误", e); }
    }

    @Override
    public @Nonnull ItemStack transferStackInSlot(@Nonnull EntityPlayer player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return itemstack;

        ItemStack slotStack = slot.getStack();
        itemstack = slotStack.copy();

        if (index < INV_START) {
            LogUtil.debug("从战甲模组槽位" + index + "转移到背包: " + slotStack.getDisplayName());
            if (!this.mergeItemStack(slotStack, INV_START, INV_END, true)) {
                LogUtil.debug("背包已满，无法转移");
                return ItemStack.EMPTY;
            }
            LogUtil.debug("战甲模组转移成功，已触发同步");
        } else if (index == EPHEMERA_SLOT) {
            if (!this.mergeItemStack(slotStack, INV_START, INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (EphemeraSlot.accepts(itemstack)) {
                // 幻纹格有东西就不动，不替换
                if (!this.mergeItemStack(slotStack, EPHEMERA_SLOT, EPHEMERA_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (itemstack.getItem() instanceof AbstractWarframeModule) {
                boolean success = false;
                for (int i = 0; i < 8; i++) {
                    if (this.mergeItemStack(slotStack, i, i + 1, false)) {
                        success = true;
                        LogUtil.debug("战甲模组从背包转移到槽位" + i + ": " + slotStack.getDisplayName());
                        break;
                    }
                }
                if (!success) {
                    LogUtil.debug("所有战甲模组槽位已满或不兼容");
                    return ItemStack.EMPTY;
                }
            } else {
                LogUtil.debug("拒绝转移：不是战甲模组 - " + slotStack.getDisplayName());
                return ItemStack.EMPTY;
            }
        }

        if (slotStack.isEmpty()) { slot.putStack(ItemStack.EMPTY); } else { slot.onSlotChanged(); }
        if (slotStack.getCount() == itemstack.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, slotStack);
        return itemstack;
    }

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
            saveModulesToCapability(player);
            writeBackEphemera();
        }
    }

    /**
     * 把一个模组装进第一个可用空槽（供图鉴的创造模式一键装配调用）
     *
     * <p>战甲模组挂在玩家身上而不是某件护甲物品上，所以没穿甲也照样生效；
     * 但入口仍然是军械库 —— 图鉴只能从这里进去。</p>
     *
     * <p>写入走 {@code moduleHandler} 再调既有的 {@code saveModulesToCapability()}，
     * 与关闭菜单时走的是同一条回写路径（包含非法物品返还的防御），不另写一份。</p>
     *
     * @param player 玩家
     * @param module 服务端的权威模组实例
     * @return 是否真的装上了；没空位或冲突返回 false
     */
    public boolean installFirstAvailable(EntityPlayer player, ItemStack module) {
        if (module == null || module.isEmpty()) return false;

        int slot = -1;
        for (int i = 0; i < 8 && slot < 0; i++) {
            if (!slotUnreadable(i) && ModulePlacementValidator.canPlaceWarframe(module, moduleHandler::getStackInSlot, i)) {
                slot = i;
            }
        }
        if (slot < 0) return false;

        moduleHandler.setStackInSlot(slot, module);
        saveModulesToCapability(player);
        detectAndSendChanges();
        LogUtil.debugEvent("图鉴一键装配（战甲）", module.getDisplayName(), "槽位: " + slot);
        return true;
    }

    /**
     * 保存模组到Capability
     * 非法物品返还使用 Inventory.add() 优先快捷栏
     */
    private void saveModulesToCapability(EntityPlayer player) {
        try {
            WarframeModules warframeModules = KuvaPlayerData.get().modules(player);
            if (warframeModules != null) {
                for (int i = 0; i < 8; i++) {
                    ItemStack stack = moduleHandler.getStackInSlot(i);
                    if (!stack.isEmpty() && !(stack.getItem() instanceof AbstractWarframeModule)) {
                        LogUtil.warn("检测到非法物品在战甲军械库槽位" + i + ": " + stack.getDisplayName() + " - 正在返还");
                        // 优先快捷栏
                        InventoryUtil.giveOrDrop(player, stack.copy());
                        moduleHandler.setStackInSlot(i, ItemStack.EMPTY);
                    }
                }

                warframeModules.setOne(moduleHandler.getStackInSlot(0));
                warframeModules.setTwo(moduleHandler.getStackInSlot(1));
                warframeModules.setThree(moduleHandler.getStackInSlot(2));
                warframeModules.setFour(moduleHandler.getStackInSlot(3));
                warframeModules.setFive(moduleHandler.getStackInSlot(4));
                warframeModules.setSix(moduleHandler.getStackInSlot(5));
                warframeModules.setSeven(moduleHandler.getStackInSlot(6));
                warframeModules.setEight(moduleHandler.getStackInSlot(7));
                LogUtil.debugEvent("战甲军械库菜单关闭", player.getName(), "战甲模组配置已保存");
            }
        } catch (Exception e) { LogUtil.error("保存战甲模组时发生错误", e); }
    }

    @Override
    public boolean canInteractWith(@Nonnull EntityPlayer player) {
        return player.world.equals(this.level) && new BlockPos(player).distanceSq(this.pos) <= 64;
    }

    // ============================== 内部槽位类 ==============================

    public static class ModuleSlot extends KuvaHandlerSlot {
        private final RequiemWarframeTableMenu menu;
        private final int slotIndex;

        public ModuleSlot(RequiemWarframeTableMenu menu, int index, int xPosition, int yPosition) {
            super(menu.moduleHandler, index, xPosition, yPosition);
            this.menu = menu;
            this.slotIndex = index;
        }

        @Override
        public ItemStack onTake(@Nonnull EntityPlayer player, @Nonnull ItemStack stack) {
            ItemStack result = super.onTake(player, stack);
            if (!menu.level.isRemote) {
                try {
                    LogUtil.debugEvent("战甲模组取出", stack.getDisplayName(), "槽位: " + slotIndex);
                    syncToCapability();
                } catch (Exception e) { LogUtil.error("战甲模组取出时同步失败", e); }
            }
            return result;
        }

        /**
         * 判定本身已抽到 {@link ModulePlacementValidator}，与武器军械库、
         * 图鉴一键装配共用同一份实现。战甲侧没有「先放武器才解锁槽位」那一层，
         * 也没有 moduleLimit 的概念。
         */
        @Override
        public boolean isItemValid(@Nonnull ItemStack stack) {
            if (menu.slotUnreadable(slotIndex)) {
                return false;
            }
            if (!ModulePlacementValidator.canPlaceWarframe(
                    stack, menu.moduleHandler::getStackInSlot, slotIndex)) {
                return false;
            }
            return super.isItemValid(stack);
        }

        @Override
        public void putStack(@Nonnull ItemStack stack) {
            // 先判再放：super.set 里的 setChanged 会把它同步进能力，之后只清格子的话能力里还留着一份，下次开界面又出来
            if (!menu.level.isRemote && !stack.isEmpty() && !(stack.getItem() instanceof AbstractWarframeModule)) {
                LogUtil.error("警告：非战甲模组被放入槽位" + slotIndex + " - " + stack.getDisplayName() + "，退回背包");
                menu.moduleHandler.setStackInSlot(slotIndex, ItemStack.EMPTY);
                menu.returnToPlayer(stack.copy());
                onSlotChanged();
                return;
            }
            super.putStack(stack);
            if (!menu.level.isRemote) {
                try {
                    if (!stack.isEmpty()) {
                        LogUtil.debugEvent("战甲模组装备", stack.getDisplayName(), "槽位: " + slotIndex);
                    }
                    syncToCapability();
                } catch (Exception e) { LogUtil.error("战甲模组装备时同步失败", e); }
            }
        }

        @Override
        public void onSlotChanged() {
            super.onSlotChanged();
            if (!menu.level.isRemote) {
                try {
                    LogUtil.debug("战甲模组槽位" + slotIndex + "内容变化，触发同步");
                    syncToCapability();
                } catch (Exception e) { LogUtil.error("槽位变化同步失败", e); }
            }
        }

        private void syncToCapability() {
            try {
                WarframeModules warframeModules = KuvaPlayerData.get().modules(menu.player);
                if (warframeModules != null) {
                    warframeModules.setOne(menu.moduleHandler.getStackInSlot(0));
                    warframeModules.setTwo(menu.moduleHandler.getStackInSlot(1));
                    warframeModules.setThree(menu.moduleHandler.getStackInSlot(2));
                    warframeModules.setFour(menu.moduleHandler.getStackInSlot(3));
                    warframeModules.setFive(menu.moduleHandler.getStackInSlot(4));
                    warframeModules.setSix(menu.moduleHandler.getStackInSlot(5));
                    warframeModules.setSeven(menu.moduleHandler.getStackInSlot(6));
                    warframeModules.setEight(menu.moduleHandler.getStackInSlot(7));
                    LogUtil.debug("战甲模组同步到Capability成功");
                }
            } catch (Exception e) { LogUtil.error("同步战甲模组到Capability时发生错误", e); }
        }
    }
}
