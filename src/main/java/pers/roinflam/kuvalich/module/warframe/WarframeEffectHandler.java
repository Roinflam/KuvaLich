package pers.roinflam.kuvalich.module.warframe;

import net.minecraftforge.event.entity.living.LivingDropsEvent;

/**
 * 外部服务端模组 按全名反射这个类（世界 BOSS 自己收走掉落后补乘倍率），类名、方法名、签名和下面的常量都别改。
 * 战甲效果本身在 {@link WarframeEffects}。
 * <p>
 * 这个类不许挂订阅：掉落倍率只在 {@link WarframeEffects#onLivingDrops} 挂一处，两边都挂普通怪的战利品就乘两次。
 * </p>
 */
public final class WarframeEffectHandler {

    // 那边靠这个字段在不在认「认得归属标记」的版本，值和 WarframeEffects 里的一致
    private static final String LOOT_OWNER_KEY = "LootOwner";

    private WarframeEffectHandler() {
    }

    public static void onLivingDrops(LivingDropsEvent evt) {
        WarframeEffects.applyDrops(evt.getEntityLiving(), evt.getSource(), evt.getDrops());
    }
}
