package pers.roinflam.kuvalich.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import javax.annotation.Nonnull;

/**
 * 玄骸之遗
 * Lich Reliquary
 */
public class LichReliquary extends Item {

    public LichReliquary(@Nonnull Item.Properties properties) {
        super(properties.rarity(Rarity.EPIC));
    }
}