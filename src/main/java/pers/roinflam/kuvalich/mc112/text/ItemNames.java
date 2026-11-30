package pers.roinflam.kuvalich.mc112.text;

import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;

/** 物品名的取法。 */
public final class ItemNames {

    private ItemNames() {
    }

    /**
     * 1.20.1 {@code getHoverName().getString()}：不带样式。1.12.2 带颜色的自定义名（裂罅的名字这类）存成 § 码，要去掉，
     * 不然逐字打出、截断、着色都会被 § 码带偏。
     */
    public static String plainName(ItemStack stack) {
        String name = stack.getDisplayName();
        String plain = TextFormatting.getTextWithoutFormattingCodes(name);
        return plain == null ? name : plain;
    }
}
