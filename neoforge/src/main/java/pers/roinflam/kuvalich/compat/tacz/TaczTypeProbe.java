package pers.roinflam.kuvalich.compat.tacz;

import net.minecraft.world.item.ItemStack;

/**
 * 「是不是 TACZ 枪」的判断，全模组唯一直接碰 TACZ 类型的地方（mixin 和兼容事件处理器除外）。
 * 单独成类是为了让 {@code IGun} 只出现在这个类的常量池里：主类只在 TACZ 装了的时候才引用它，
 * 没装 TACZ 时这个类根本不会被加载。
 */
public final class TaczTypeProbe {

    public static boolean isGun(ItemStack stack) {
        return com.tacz.guns.api.item.IGun.getIGunOrNull(stack) != null;
    }

    private TaczTypeProbe() {
    }
}
