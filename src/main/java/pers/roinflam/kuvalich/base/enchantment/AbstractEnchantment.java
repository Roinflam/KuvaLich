package pers.roinflam.kuvalich.base.enchantment;

import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnumEnchantmentType;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 附魔基类
 * Enchantment base class
 */
public abstract class AbstractEnchantment extends Enchantment {

    /**
     * 构造附魔
     * Construct enchantment
     *
     * @param rarityIn 稀有度 / rarity
     * @param typeIn 附魔类型 / enchantment type
     * @param slots 适用装备槽位 / applicable equipment slots
     * @param name 注册名 / registry name
     */
    protected AbstractEnchantment(Rarity rarityIn, EnumEnchantmentType typeIn, EntityEquipmentSlot[] slots, String name) {
        super(rarityIn, typeIn, slots);

        LogUtil.debug("附魔注册成功: " + name + " (稀有度: " + rarityIn + ")");
    }

    /**
     * 获取最大附魔等级的可附魔性
     * Get max enchantability for enchantment level
     *
     * @param enchantmentLevel 附魔等级 / enchantment level
     * @return 最大可附魔性 / max enchantability
     */
    @Override
    public int getMaxEnchantability(int enchantmentLevel) {
        return getMinEnchantability(enchantmentLevel) * 2;
    }

    // 1.12.2：原先的 String getRegistryName() 和注册表条目自带的 getRegistryName() 撞名，删掉了；注册名用后者取
}
