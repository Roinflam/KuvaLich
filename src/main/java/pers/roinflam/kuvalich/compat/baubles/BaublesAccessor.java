package pers.roinflam.kuvalich.compat.baubles;

import baubles.api.BaublesApi;
import baubles.api.cap.IBaublesItemHandler;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 直接引用 Baubles API 的那段，顶 1.20.1 的 {@code CuriosAccessor}。主类只在 Baubles 装了的时候才引用这个类，没装时不会被加载。
 * Baubles 只给玩家挂饰品栏，别的实体一律是空的。
 */
public final class BaublesAccessor {

    public static List<ItemStack> getEquippedCurios(EntityLivingBase entity, int maxSlots) {
        if (!(entity instanceof EntityPlayer)) {
            return Collections.emptyList();
        }
        IBaublesItemHandler handler = BaublesApi.getBaublesHandler((EntityPlayer) entity);
        if (handler == null) {
            return Collections.emptyList();
        }
        List<ItemStack> result = new ArrayList<>();
        int limit = Math.min(handler.getSlots(), maxSlots);
        for (int i = 0; i < limit; i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                result.add(stack);
            }
        }
        return result;
    }

    private BaublesAccessor() {
    }
}
