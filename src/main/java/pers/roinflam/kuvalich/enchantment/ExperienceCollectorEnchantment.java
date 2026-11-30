package pers.roinflam.kuvalich.enchantment;

import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Enchantments;
import pers.roinflam.kuvalich.bus.event.BlockEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;

import pers.roinflam.kuvalich.base.enchantment.AbstractEnchantment;
import pers.roinflam.kuvalich.init.KuvaLichEnchantments;

/**
 * 经验之运附魔
 * Experience Collector Enchantment
 *
 * 效果：挖掘方块时额外获得经验
 * Effect: Gain extra experience when mining blocks
 */
@EventBusSubscriber
public class ExperienceCollectorEnchantment extends AbstractEnchantment {

    // 常量定义 / Constants
    private static final int MAX_LEVEL = 5;
    private static final int BASE_ENCHANTABILITY = 15;
    private static final int ENCHANTABILITY_PER_LEVEL = 10;
    private static final int BASE_EXP_BONUS = 1;
    private static final float EXP_BONUS_PER_LEVEL = 1.5f;

    public ExperienceCollectorEnchantment() {
        super(Enchantment.Rarity.RARE,
                EnumEnchantmentType.DIGGER,
                new EntityEquipmentSlot[]{EntityEquipmentSlot.MAINHAND},
                "experience_collector");
    }

    @SubscribeEvent(order = 1)
    public static void onBreak(BlockEvent.BreakEvent evt) {
        if (evt.getExpToDrop() <= 0) {
            return;
        }

        EntityPlayer player = evt.getPlayer();
        if (player == null) {
            return;
        }

        // 1.20.1中使用getMainHandItem()
        ItemStack tool = player.getHeldItemMainhand();
        if (tool.isEmpty()) {
            return;
        }

        int enchantLevel = EnchantmentHelper.getItemEnchantmentLevel(
                KuvaLichEnchantments.EXPERIENCE_COLLECTOR.get(), tool);
        if (enchantLevel <= 0) {
            return;
        }

        // 计算经验加成 / Calculate experience bonus
        int bonusExp = (int) (BASE_EXP_BONUS + enchantLevel * EXP_BONUS_PER_LEVEL);
        evt.setExpToDrop(evt.getExpToDrop() + bonusExp);
    }

    @Override
    public int getMaxLevel() {
        return MAX_LEVEL;
    }

    @Override
    public int getMinEnchantability(int enchantmentLevel) {
        return BASE_ENCHANTABILITY + (enchantmentLevel - 1) * ENCHANTABILITY_PER_LEVEL;
    }

    @Override
    protected boolean canApplyTogether(Enchantment ench) {
        return super.canApplyTogether(ench) && ench != Enchantments.SILK_TOUCH;
    }
}