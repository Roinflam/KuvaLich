package pers.roinflam.kuvalich.compat.tacz;

import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.item.LichReliquary;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaItemData;

import java.util.List;

/**
 * TACZ 没有 1.12.2 版：只留业务代码要调的几个入口，行为和 1.20.1 没装 TACZ 时一样（认不出枪、不加提示行），
 * 免得调用处和 1.20.1 分叉。强化次数的读写是纯 NBT，照原样。
 */
public final class TaczGunEnhanceUtil {

    public static final String TAG_ENHANCE_COUNT = "kuvalich_gun_enhance_count";

    private TaczGunEnhanceUtil() {
    }

    public static int getEnhanceCount(ItemStack gunStack) {
        if (gunStack.isEmpty()) {
            return 0;
        }
        return KuvaItemData.getInt(gunStack, TAG_ENHANCE_COUNT, 0);
    }

    public static void setEnhanceCount(ItemStack gunStack, int count) {
        KuvaItemData.update(gunStack, tag -> tag.setInteger(TAG_ENHANCE_COUNT, Math.max(0, count)));
    }

    public static boolean isTaczGun(ItemStack stack) {
        return false;
    }

    public static boolean isTaczLoaded() {
        return Services.platform().isModLoaded("tacz");
    }

    public static boolean isEnhanceableTaczGun(ItemStack stack) {
        return false;
    }

    public static boolean isLichReliquary(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof LichReliquary;
    }

    public static void appendEnhanceLine(List<Component> lines, ItemStack stack) {
    }
}
