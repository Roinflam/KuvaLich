// Forma.java
// forge/src/main/java/pers/roinflam/kuvalich/item/Forma.java
package pers.roinflam.kuvalich.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;
import javax.annotation.Nonnull;


/**
 * 塑形块（Forma）
 * 用于在安魂之融中重新随机已开光武器的基础面板属性
 * 堆叠上限16，史诗品质
 *
 * Forma - Used in Requiem Forge to re-roll base attributes
 * of opened (光-enchanted) weapons. Stack size 16, EPIC rarity.
 */
public class Forma extends Item {

    /**
     * 构造函数
     */
    public Forma() {
        setMaxStackSize(16);
    }

    /**
     * 返回物品稀有度为史诗（紫色）
     *
     * @param stack 物品堆
     * @return 史诗稀有度
     */
    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public @Nonnull String getItemStackDisplayName(@Nonnull ItemStack stack) {
        return TextLanguage.getOrDefault(getUnlocalizedName(stack)).trim();
    }
}
