package pers.roinflam.kuvalich.enchantment;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.BlockExperienceEvent;
import pers.roinflam.kuvalich.init.KuvaLichEnchantments;
import pers.roinflam.kuvalich.utils.KuvaEnchants;

/**
 * 经验之运附魔
 * Experience Collector Enchantment
 *
 * 效果：挖掘方块时额外获得经验
 * Effect: Gain extra experience when mining blocks
 *
 * 定义（等级、花费、和精准采集互斥）在 data/kuvalich/enchantment/experience_collector.json。
 */
@EventBusSubscriber
public final class ExperienceCollectorEnchantment {

    private static final int BASE_EXP_BONUS = 1;
    private static final float EXP_BONUS_PER_LEVEL = 1.5f;

    private ExperienceCollectorEnchantment() {
    }

    @SubscribeEvent(order = 1)
    public static void onDropExperience(BlockExperienceEvent evt) {
        if (evt.getDroppedExperience() <= 0) {
            return;
        }

        // 1.20.1 只在玩家挖的时候发，这里非玩家拆的也会来
        if (!(evt.getBreaker() instanceof Player)) {
            return;
        }

        ItemStack tool = evt.getTool();
        if (tool.isEmpty()) {
            return;
        }

        int enchantLevel = KuvaEnchants.level(tool, KuvaLichEnchantments.EXPERIENCE_COLLECTOR, evt.getLevel());
        if (enchantLevel <= 0) {
            return;
        }

        int bonusExp = (int) (BASE_EXP_BONUS + enchantLevel * EXP_BONUS_PER_LEVEL);
        evt.setDroppedExperience(evt.getDroppedExperience() + bonusExp);
    }
}
