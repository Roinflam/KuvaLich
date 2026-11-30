package pers.roinflam.kuvalich.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;
import javax.annotation.Nonnull;


/**
 * 安魂宝石
 * Requiem Gem
 */
public class RequiemGem extends Item {

    public RequiemGem() {
        super();
    }

    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public @Nonnull String getItemStackDisplayName(@Nonnull ItemStack stack) {
        return TextLanguage.getOrDefault(getUnlocalizedName(stack)).trim();
    }
}
