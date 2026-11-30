package pers.roinflam.kuvalich.compat.curios;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.platform.Services;

import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Curios 饰品栏兼容工具类
 * Curios trinket slot compatibility utility
 * <p>
 * 本类不引用任何 Curios API 类，真正读饰品栏的那段由平台壳在 Curios 装了时注入，
 * 所以 Curios 不存在时不会触发 NoClassDefFoundError。
 *
 * @author RoinFlam
 */
public final class CuriosCompat {

    /** Curios 是否已加载（延迟初始化）/ Whether Curios is loaded (lazy init) */
    private static Boolean curiosLoaded = null;

    /** 没装 Curios、或平台不带 Curios 联动时是 null */
    private static volatile BiFunction<EntityLivingBase, Integer, List<ItemStack>> accessor;

    /**
     * 检查 Curios 是否已加载（仅首次调用时查询，之后缓存结果）
     * Check if Curios is loaded (queried only on first call, result cached)
     *
     * @return true 表示 Curios 已加载 / true if Curios is loaded
     */
    public static boolean isCuriosLoaded() {
        if (curiosLoaded == null) {
            // 1.12.2 没有 Curios，饰品栏由 Baubles 提供
            curiosLoaded = Services.platform().isModLoaded("baubles");
        }
        return curiosLoaded;
    }

    /**
     * 获取实体身上装备的饰品栏物品列表
     * Get equipped curios items from entity
     * <p>
     * 安全封装：Curios 不存在时返回空列表，不会报错。
     * Safe wrapper: returns empty list when Curios is absent, no errors.
     *
     * @param entity   目标实体 / target entity
     * @param maxSlots 最大检查槽位数（超过此数的槽位不会被检查）/ max slots to check
     * @return 已装备饰品的物品栈列表（不含空栈）/ list of equipped curios ItemStacks (no empty stacks)
     */
    public static List<ItemStack> getEquippedCurios(EntityLivingBase entity, int maxSlots) {
        if (!isCuriosLoaded()) {
            return Collections.emptyList();
        }
        try {
            BiFunction<EntityLivingBase, Integer, List<ItemStack>> a = accessor;
            return a == null ? Collections.emptyList() : a.apply(entity, maxSlots);
        } catch (Throwable e) {
            // 兜底：任何 Curios API 调用失败都安全降级为空列表
            // Fallback: any Curios API failure gracefully degrades to empty list
            return Collections.emptyList();
        }
    }

    /**
     * 引用饰品栏类型的那段放在平台壳里（1.12.2 是 {@code BaublesAccessor}），装了才注入。
     */
    public static void setAccessor(BiFunction<EntityLivingBase, Integer, List<ItemStack>> accessor) {
        CuriosCompat.accessor = accessor;
    }

    /** 工具类禁止实例化 / Utility class, no instantiation */
    private CuriosCompat() {
    }
}
