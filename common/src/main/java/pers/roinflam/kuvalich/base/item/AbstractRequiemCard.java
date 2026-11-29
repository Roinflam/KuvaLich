package pers.roinflam.kuvalich.base.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import pers.roinflam.kuvalich.init.KuvaLichItems;

import javax.annotation.Nonnull;

/**
 * 安魂卡片基类
 * Requiem Card Base Class
 */
public abstract class AbstractRequiemCard extends Item {

    public AbstractRequiemCard(@Nonnull Item.Properties properties) {
        super(properties
                .rarity(Rarity.EPIC)   // 没用过的卡；用过的由 rarityFor 按耐久算
                .stacksTo(1)           // 最大堆叠数1 / Max stack size 1
                .durability(3)         // 最大耐久度3 / Max durability 3
        );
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
     * 根据耐久度返回稀有度。物品的稀有度组件是固定的，按耐久变的这部分由 ItemStack.getRarity 的注入转到这里
     * Get rarity based on durability
     */
    public @Nonnull Rarity rarityFor(@Nonnull ItemStack stack) {
        if (!stack.isDamageableItem() || stack.getDamageValue() == 0) {
            return Rarity.EPIC;
        } else if (stack.getDamageValue() == 1) {
            return Rarity.RARE;
        } else if (stack.getDamageValue() == 2) {
            return Rarity.UNCOMMON;
        } else {
            return Rarity.COMMON;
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
    public boolean isBarVisible(@Nonnull ItemStack stack) {
        for (ItemStack hidden : barHidden) {
            if (hidden == stack) {
                return false;
            }
        }
        return super.isBarVisible(stack);
    }

    /**
     * 获取卡片ID（需要在子类中实现）
     * Get card ID (must be implemented in subclass)
     */
    public abstract int getID();
}