package pers.roinflam.kuvalich.base.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;

import javax.annotation.Nonnull;

/**
 * 安魂卡片基类
 * Requiem Card Base Class
 */
public abstract class AbstractRequiemCard extends Item {

    public AbstractRequiemCard() {
        setMaxStackSize(1);            // 最大堆叠数1 / Max stack size 1
        setMaxDamage(3);               // 最大耐久度3 / Max durability 3
    }

    @Override
    public @Nonnull String getItemStackDisplayName(@Nonnull ItemStack stack) {
        return TextLanguage.getOrDefault(getUnlocalizedName(stack)).trim();
    }

    /**
     * 获取指定ID的安魂卡片
     * Get requiem card by ID
     */
    public static Item getCard(int id) {
        // 注意：这里需要从KuvaLichItems获取，需要确保KuvaLichItems已正确定义
        // Note: Need to get from KuvaLichItems, ensure KuvaLichItems is properly defined
        return KuvaLichItems.getRequiemCard(id);
    }

    /**
     * 根据耐久度返回稀有度
     * Get rarity based on durability
     */
    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        if (!stack.isItemStackDamageable() || stack.getItemDamage() == 0) {
            return EnumRarity.EPIC;
        } else if (stack.getItemDamage() == 1) {
            return EnumRarity.RARE;
        } else if (stack.getItemDamage() == 2) {
            return EnumRarity.UNCOMMON;
        } else {
            return EnumRarity.COMMON;
        }
    }

    /**
     * 这几张卡暂时不画物品自带的耐久条：界面已经在格子旁边另画了剩余次数时，自带的那条是重复的。
     * 按对象比较，所以同一个界面里背包那几格的卡照常有条
     */
    private static volatile ItemStack[] barHidden = new ItemStack[0];

    /** 画格子前传入要藏条的卡，画完不带参数再调一次还原 */
    public static void hideBarFor(ItemStack... stacks) {
        barHidden = stacks;
    }

    @Override
    public boolean showDurabilityBar(@Nonnull ItemStack stack) {
        for (ItemStack hidden : barHidden) {
            if (hidden == stack) {
                return false;
            }
        }
        return super.showDurabilityBar(stack);
    }

    /**
     * 获取卡片ID（需要在子类中实现）
     * Get card ID (must be implemented in subclass)
     */
    public abstract int getID();
}