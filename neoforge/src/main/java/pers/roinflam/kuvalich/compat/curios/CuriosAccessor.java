package pers.roinflam.kuvalich.compat.curios;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 直接引用 Curios API 的那段。主类只在 Curios 装了的时候才引用这个类，没装时不会被加载。
 */
public final class CuriosAccessor {

    public static List<ItemStack> getEquippedCurios(LivingEntity entity, int maxSlots) {
        List<ItemStack> result = new ArrayList<>();

        top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(entity).ifPresent(handler -> {
            var equipped = handler.getEquippedCurios();
            int limit = Math.min(equipped.getSlots(), maxSlots);
            for (int i = 0; i < limit; i++) {
                ItemStack stack = equipped.getStackInSlot(i);
                if (!stack.isEmpty()) {
                    result.add(stack);
                }
            }
        });

        return result;
    }

    private CuriosAccessor() {
    }
}
