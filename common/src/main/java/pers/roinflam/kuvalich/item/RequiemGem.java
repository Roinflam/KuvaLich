package pers.roinflam.kuvalich.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import javax.annotation.Nonnull;

/**
 * 安魂宝石
 * Requiem Gem
 */
public class RequiemGem extends Item {

    public RequiemGem(@Nonnull Item.Properties properties) {
        super(properties.rarity(Rarity.EPIC));
    }
}