// Adapted from Minecraft Forge's ItemStackHandler and ItemHandlerHelper (LGPL-2.1).
package pers.roinflam.kuvalich.inventory;

import net.minecraft.util.NonNullList;
import net.minecraft.item.ItemStack;
import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.utils.KuvaItemData;

import java.util.function.BiPredicate;

/**
 * 界面里的临时格子，两个加载器共用。行为逐条照 Forge 1.20.1 的 ItemStackHandler：
 * 回调时机、返回的是不是原对象、越界报错的先后都一样，看着多余的地方也别改，
 * 菜单的写回和退还靠的就是这些细节（类一级的对照测试在 forge 侧的 ItemHandlerDiffTests）。
 */
public class KuvaItemHandler {

    protected NonNullList<ItemStack> stacks;

    public KuvaItemHandler() {
        this(1);
    }

    public KuvaItemHandler(int size) {
        stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public KuvaItemHandler(NonNullList<ItemStack> stacks) {
        this.stacks = stacks;
    }

    public void setSize(int size) {
        stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    // 不比对内容，每次都回调
    public void setStackInSlot(int slot, @Nonnull ItemStack stack) {
        validateSlotIndex(slot);
        this.stacks.set(slot, stack);
        onContentsChanged(slot);
    }

    public int getSlots() {
        return stacks.size();
    }

    @Nonnull
    public ItemStack getStackInSlot(int slot) {
        validateSlotIndex(slot);
        return this.stacks.get(slot);
    }

    /**
     * 往空格放时存进去的就是传进来的那个对象，不拷贝；先问 isItemValid 再查格子号。
     */
    @Nonnull
    public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
        if (stack.isEmpty())
            return ItemStack.EMPTY;

        if (!isItemValid(slot, stack))
            return stack;

        validateSlotIndex(slot);

        ItemStack existing = this.stacks.get(slot);

        int limit = getStackLimit(slot, stack);

        if (!existing.isEmpty()) {
            if (!canItemStacksStack(stack, existing))
                return stack;

            limit -= existing.getCount();
        }

        if (limit <= 0)
            return stack;

        boolean reachedLimit = stack.getCount() > limit;

        if (!simulate) {
            if (existing.isEmpty()) {
                this.stacks.set(slot, reachedLimit ? copyStackWithSize(stack, limit) : stack);
            } else {
                existing.grow(reachedLimit ? limit : stack.getCount());
            }
            onContentsChanged(slot);
        }

        return reachedLimit ? copyStackWithSize(stack, stack.getCount() - limit) : ItemStack.EMPTY;
    }

    /**
     * 整格取走时返回的是格子里原来那个对象；一次最多取一组（按物品的最大堆叠，不按格子上限）。
     */
    @Nonnull
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount == 0)
            return ItemStack.EMPTY;

        validateSlotIndex(slot);

        ItemStack existing = this.stacks.get(slot);

        if (existing.isEmpty())
            return ItemStack.EMPTY;

        int toExtract = Math.min(amount, existing.getMaxStackSize());

        if (existing.getCount() <= toExtract) {
            if (!simulate) {
                this.stacks.set(slot, ItemStack.EMPTY);
                onContentsChanged(slot);
                return existing;
            } else {
                return existing.copy();
            }
        } else {
            if (!simulate) {
                this.stacks.set(slot, copyStackWithSize(existing, existing.getCount() - toExtract));
                onContentsChanged(slot);
            }

            return copyStackWithSize(existing, toExtract);
        }
    }

    public int getSlotLimit(int slot) {
        return 64;
    }

    protected int getStackLimit(int slot, @Nonnull ItemStack stack) {
        return Math.min(getSlotLimit(slot), stack.getMaxStackSize());
    }

    public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
        return true;
    }

    protected void validateSlotIndex(int slot) {
        if (slot < 0 || slot >= stacks.size())
            throw new RuntimeException("Slot " + slot + " not in valid range - [0," + stacks.size() + ")");
    }

    protected void onContentsChanged(int slot) {
    }

    // Forge ItemHandlerHelper.copyStackWithSize：0 个时给 EMPTY 单例；原版 copyWithCount 给的是新的空物品，不能换
    static ItemStack copyStackWithSize(@Nonnull ItemStack itemStack, int size) {
        if (size == 0)
            return ItemStack.EMPTY;
        ItemStack copy = itemStack.copy();
        copy.setCount(size);
        return copy;
    }

    /**
     * Forge ItemHandlerHelper.canItemStacksStack。没有标签和空标签 {} 算同一种，
     * 这点和原版 isSameItemSameTags 不一样，所以不能拿它代替。
     */
    public static boolean canItemStacksStack(@Nonnull ItemStack a, @Nonnull ItemStack b) {
        // 1.12.2：metadata 和耐久不在 tag 里，同一种要连它一起比（Forge 1.12.2 这里用的也是 isItemEqual）
        if (a.isEmpty() || !a.isItemEqual(b))
            return false;

        return KuvaItemData.sameData(a, b);
    }

    // 规则本身放在 KuvaItemData，入口照旧从这里注入
    public static void setCapsCompatibility(@Nonnull BiPredicate<ItemStack, ItemStack> rule) {
        KuvaItemData.setCapsCompatibility(rule);
    }
}
