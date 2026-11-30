// Adapted from Minecraft Forge's SlotItemHandler (LGPL-2.1).
package pers.roinflam.kuvalich.inventory;

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import javax.annotation.Nonnull;

/**
 * {@link KuvaItemHandler} 的格子，行为照 Forge 1.20.1 的 SlotItemHandler。
 *
 * <p>父类拿到的容器是全类共用的一个 0 格容器，也不覆写 isSameInventory：界面里 Shift + 双击
 * 一起移走同种物品、以及各界面判断「是不是玩家背包的格子」，都是按 container 是不是同一个对象来分的。
 * 每个格子各配一个容器、或者把物品栏包成 Container 传进去，连带移走的格子就变了。</p>
 */
public class KuvaHandlerSlot extends Slot {

    private static final IInventory EMPTY_INVENTORY = new InventoryBasic("", false, 0);

    private final KuvaItemHandler itemHandler;
    // 私有，和 Forge 一样：子类里写 index 指的是 Slot 上那个菜单序号，别改成 protected
    private final int index;

    public KuvaHandlerSlot(KuvaItemHandler itemHandler, int index, int xPosition, int yPosition) {
        super(EMPTY_INVENTORY, index, xPosition, yPosition);
        this.itemHandler = itemHandler;
        this.index = index;
    }

    @Override
    public boolean isItemValid(@Nonnull ItemStack stack) {
        if (stack.isEmpty())
            return false;
        return itemHandler.isItemValid(index, stack);
    }

    @Override
    @Nonnull
    public ItemStack getStack() {
        return this.getItemHandler().getStackInSlot(index);
    }

    @Override
    public void putStack(@Nonnull ItemStack stack) {
        this.getItemHandler().setStackInSlot(index, stack);
        this.onSlotChanged();
    }

    @Override
    public void onSlotChange(@Nonnull ItemStack oldStackIn, @Nonnull ItemStack newStackIn) {
    }

    @Override
    public int getSlotStackLimit() {
        return this.itemHandler.getSlotLimit(this.index);
    }

    /**
     * 真把格子写成空、模拟放一整组、再写回原物：setStackInSlot 走两次，onContentsChanged 回调两次，
     * 中间格子是空的。和 Forge 一致，别改成只算不写。
     */
    @Override
    public int getItemStackLimit(@Nonnull ItemStack stack) {
        ItemStack maxAdd = stack.copy();
        int maxInput = stack.getMaxStackSize();
        maxAdd.setCount(maxInput);

        KuvaItemHandler handler = this.getItemHandler();
        ItemStack currentStack = handler.getStackInSlot(index);

        handler.setStackInSlot(index, ItemStack.EMPTY);

        ItemStack remainder = handler.insertItem(index, maxAdd, true);

        handler.setStackInSlot(index, currentStack);

        return maxInput - remainder.getCount();
    }

    // 模拟取得出一个才算能拿
    @Override
    public boolean canTakeStack(EntityPlayer playerIn) {
        return !this.getItemHandler().extractItem(index, 1, true).isEmpty();
    }

    @Override
    @Nonnull
    public ItemStack decrStackSize(int amount) {
        ItemStack taken = this.getItemHandler().extractItem(index, amount, false);
        // 1.12.2 的 slotClick 拿走、扔出都只调这里，不像 1.20.1 的 tryRemove 拿空后再 set(EMPTY)；
        // 武器格靠 set(EMPTY) 清模组格，不补这一下卡能白拿一份
        if (!taken.isEmpty() && this.getStack().isEmpty()) {
            this.putStack(ItemStack.EMPTY);
        }
        return taken;
    }

    public KuvaItemHandler getItemHandler() {
        return itemHandler;
    }
}
