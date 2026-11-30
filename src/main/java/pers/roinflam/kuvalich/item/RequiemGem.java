package pers.roinflam.kuvalich.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import javax.annotation.Nonnull;


/**
 * 安魂宝石
 * Requiem Gem
 */
public class RequiemGem extends Item {

    public RequiemGem(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.EPIC;
    }
}