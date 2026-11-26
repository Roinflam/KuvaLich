package pers.roinflam.kuvalich.inventory;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;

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
    public void setStackInSlot(int slot, @NotNull ItemStack stack) {
        validateSlotIndex(slot);
        this.stacks.set(slot, stack);
        onContentsChanged(slot);
    }

    public int getSlots() {
        return stacks.size();
    }

    @NotNull
    public ItemStack getStackInSlot(int slot) {
        validateSlotIndex(slot);
        return this.stacks.get(slot);
    }

    /**
     * 往空格放时存进去的就是传进来的那个对象，不拷贝；先问 isItemValid 再查格子号。
     */
    @NotNull
    public ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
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
    @NotNull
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

    protected int getStackLimit(int slot, @NotNull ItemStack stack) {
        return Math.min(getSlotLimit(slot), stack.getMaxStackSize());
    }

    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return true;
    }

    protected void validateSlotIndex(int slot) {
        if (slot < 0 || slot >= stacks.size())
            throw new RuntimeException("Slot " + slot + " not in valid range - [0," + stacks.size() + ")");
    }

    protected void onContentsChanged(int slot) {
    }

    // Forge ItemHandlerHelper.copyStackWithSize：0 个时给 EMPTY 单例；原版 copyWithCount 给的是新的空物品，不能换
    static ItemStack copyStackWithSize(@NotNull ItemStack itemStack, int size) {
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
    public static boolean canItemStacksStack(@NotNull ItemStack a, @NotNull ItemStack b) {
        if (a.isEmpty() || !ItemStack.isSameItem(a, b) || a.hasTag() != b.hasTag())
            return false;

        return (!a.hasTag() || a.getTag().equals(b.getTag())) && capsCompatible(a, b);
    }

    // Forge 给 ItemStack 补的 areCapsCompatible（能力数据不同的不叠）。common 对纯原版编译、点不到它，
    // 按名字找一次；Fabric 上没有这个方法，物品也没有能力，一律算兼容
    private static final MethodHandle CAPS_COMPATIBLE = findCapsCompatible();

    private static MethodHandle findCapsCompatible() {
        for (Method m : ItemStack.class.getMethods()) {
            if (m.getName().equals("areCapsCompatible") && m.getParameterCount() == 1
                    && m.getParameterTypes()[0].isAssignableFrom(ItemStack.class)
                    && m.getReturnType() == boolean.class) {
                try {
                    return MethodHandles.publicLookup().unreflect(m)
                            .asType(MethodType.methodType(boolean.class, ItemStack.class, ItemStack.class));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("ItemStack.areCapsCompatible 存在但调不到", e);
                }
            }
        }
        return null;
    }

    private static boolean capsCompatible(ItemStack a, ItemStack b) {
        if (CAPS_COMPATIBLE == null)
            return true;
        try {
            return (boolean) CAPS_COMPATIBLE.invokeExact(a, b);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }
}
