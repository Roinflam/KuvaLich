package pers.roinflam.kuvalich.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import javax.annotation.Nonnull;


/**
 * 玄骸之遗
 * Lich Reliquary
 */
public class LichReliquary extends Item {

    public LichReliquary(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.EPIC;
    }
}