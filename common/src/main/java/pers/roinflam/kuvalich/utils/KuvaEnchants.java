package pers.roinflam.kuvalich.utils;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * 查附魔等级。1.21.1 的附魔是数据包注册表里的条目，物品上按 Holder 存，查之前先从当前世界的注册表把 key 换成 Holder；
 * 注册表里没有这个附魔（数据包把它删了）时一律当 0 级。
 */
public final class KuvaEnchants {

    private KuvaEnchants() {
    }

    public static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, KuvaIds.of(Reference.MOD_ID, path));
    }

    /** 物品自身的附魔（不含附魔书里存的那份），同 1.20.1 的 {@code EnchantmentHelper.getItemEnchantmentLevel} */
    public static int level(ItemStack stack, ResourceKey<Enchantment> key, HolderLookup.Provider registries) {
        if (stack.isEmpty()) {
            return 0;
        }
        return holder(registries, key).map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, stack)).orElse(0);
    }

    public static int level(ItemStack stack, ResourceKey<Enchantment> key, Level level) {
        return level(stack, key, level.registryAccess());
    }

    /** 实体身上这个附魔适用的各个槽位里最高的等级，同 1.20.1 的 {@code EnchantmentHelper.getEnchantmentLevel} */
    public static int level(LivingEntity entity, ResourceKey<Enchantment> key) {
        return holder(entity.registryAccess(), key).map(h -> EnchantmentHelper.getEnchantmentLevel(h, entity)).orElse(0);
    }

    public static Optional<Holder.Reference<Enchantment>> holder(HolderLookup.Provider registries, ResourceKey<Enchantment> key) {
        return registries.lookup(Registries.ENCHANTMENT).flatMap(lookup -> lookup.get(key));
    }
}
