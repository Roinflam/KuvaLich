package pers.roinflam.kuvalich.module.warframe;

import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;

/**
 * 战甲 / 枪械战利品倍率的订阅，全模组只挂这一处。
 * forge 壳的 {@code WarframeEffectHandler#onLivingDrops} 留给 外部服务端模组 反射调，那边再挂上订阅就会乘两次。
 */
@EventBusSubscriber
public final class WarframeDropsListener {

    private WarframeDropsListener() {
    }

    /**
     * 必须是 LOWEST：要在所有改掉落数量的模组之后跑。别的模组的倍率多是 NORMAL、开服时才登记，
     * 同档里本模组构造期登记的转发排在它们前面，先钳好总量也会被后乘的那家放大（10 腐肉 → 钳到 64 → 别家 ×5 → 320）。
     * 外部服务端模组的掉落归属监听也挂在 LOWEST、加载完成才登记，靠的是这里排在它前面。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void onLivingDrops(LivingDropsEvent evt) {
        WarframeEffects.applyDrops(evt.getEntity(), evt.getSource(), evt.getDrops());
    }
}
