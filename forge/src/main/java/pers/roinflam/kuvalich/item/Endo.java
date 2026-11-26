package pers.roinflam.kuvalich.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nonnull;

/**
 * 内融核心（Endo）
 * 用于在安魂之融中升级模组等级。
 * 获取途径：使用开光武器击杀Monster时有概率掉落（受战利品倍率模组影响）。
 * 堆叠上限64，稀有品质。
 *
 * @author RoinFlam
 */
public class Endo extends Item {

    public Endo(@Nonnull Properties properties) {
        super(properties.stacksTo(64));
    }

    @Override
    public @NotNull Rarity getRarity(@NotNull ItemStack stack) {
        return Rarity.RARE;
    }
}
