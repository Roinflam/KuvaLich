package pers.roinflam.kuvalich.mixin.logic.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Shift 点击往已有物品的格子里叠时，Forge 按 {@code min(格子上限, 物品上限)} 截，原版只按物品上限。
 * 本模组的格子（幻纹格上限 1 等）要和 Forge 一样截，只对本模组的菜单生效，别的模组的菜单保持原版行为。
 * 原版这个方法里四处 {@code stack.getMaxStackSize()} 都在叠加那一支里，换成同一个较小值就是 Forge 的写法。
 */
@Mixin(AbstractContainerMenu.class)
public abstract class MenuSlotLimitMixin {

    @WrapOperation(method = "moveItemStackTo",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int kuvalich$clampToSlot(ItemStack stack, Operation<Integer> original, @Local Slot slot) {
        int max = original.call(stack);
        if (!getClass().getName().startsWith("pers.roinflam.kuvalich.")) {
            return max;
        }
        return Math.min(slot.getMaxStackSize(), max);
    }
}
