package pers.roinflam.kuvalich.init;

import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import pers.roinflam.kuvalich.forge.forward.Forwarders;
import pers.roinflam.kuvalich.loot.OreDropMultiplierModifier;

/**
 * 挖矿倍率的挂接。
 *
 * <p>1.20.1 在这里登记全局战利品修饰器的序列化器，再由数据包启用；1.12.2 没有战利品修饰器，
 * 改在方块掉落事件上结算，掉落列表里已经算过时运，和修饰器拿到的是同一份。</p>
 *
 * @author RoinFlam
 */
public final class KuvaLichLootModifiers {

    private static boolean registered;

    private KuvaLichLootModifiers() {
    }

    // 最高优先级：1.20.1 的修饰器作用在战利品表的原始结果上，别的模组改掉落要排在它后面
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        Forwarders.listen(BlockEvent.HarvestDropsEvent.class, EventPriority.HIGHEST,
                OreDropMultiplierModifier::onHarvestDrops);
    }
}
