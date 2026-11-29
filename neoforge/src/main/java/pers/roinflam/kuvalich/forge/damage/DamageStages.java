// 改写自卡利亚式附魔（CarianStyle）1.21.1 NeoForge 版的伤害三段，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.forge.damage;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.event.LivingIncomingDamageEvent;

import javax.annotation.Nonnull;
import java.util.Stack;

/**
 * 在 1.20.1 Forge 发 LivingAttackEvent / LivingHurtEvent / LivingDamageEvent 的原位置发本模组的三段伤害事件。
 * <p>
 * NeoForge 21.1 没有时点一样的事件：LivingIncomingDamageEvent 晚于无敌、已死、抗火判断，
 * LivingDamageEvent.Pre 在扣吸收之前、不能取消，受伤段（护甲之前、改的值会被护甲减）根本没有。
 * 三个位置在 1.21.1 的代码里都还在，所以由 mixin 原位发，监听不用改。
 * 这三类事件不经平台总线，{@link KuvaBus#post} 一次跑完五档。
 * </p>
 * <p>
 * 数值从 NeoForge 给每一下压的 {@link DamageContainer} 读写：hurt 之后整条流程以栈顶容器的 newDamage 为准，
 * 受伤段、伤害段写回去的值原版紧接着就用。
 * </p>
 * <p>
 * 溅射之类在受伤段里又 hurt 一下，那一下要是被别的模组在 LivingIncomingDamageEvent 里取消，
 * NeoForge 直接返回、不弹它压的容器（LivingEntity.hurt 1124～1125 行），回到这一下之后护甲、吸收、扣血读的都是那个容器。
 * 所以发事件前记栈深，发完把多出来的弹掉；嵌套那一下正常结束时本来就弹干净了，什么也不做。
 * </p>
 */
public final class DamageStages {

    private DamageStages() {
    }

    /** 攻击段：hurt 开头、任何检查之前。返回 true 表示取消，hurt 直接返回 false。 */
    public static boolean attack(@Nonnull LivingEntity entity, @Nonnull DamageSource source, float amount) {
        return KuvaBus.post(new LivingIncomingDamageEvent(entity, source, amount)).isCanceled();
    }

    /**
     * 受伤段：actuallyHurt 开头，无敌帧和盾都已经算过、护甲还没算。
     * 取消或结果 ≤ 0 时容器写 0、返回 true，调用方跳过整个 actuallyHurt（1.20.1 是直接 return），之后的伤害段、最终伤害都不发。
     * isInvulnerableTo 为真时不发，1.20.1 的事件也在这个判断里面；栈是空的（别的模组绕过 hurt 直接调 actuallyHurt）也不发。
     */
    public static boolean hurt(@Nonnull LivingEntity entity, @Nonnull DamageSource source,
                               @Nonnull Stack<DamageContainer> containers) {
        if (containers.isEmpty() || entity.isInvulnerableTo(source)) {
            return false;
        }
        DamageContainer container = containers.peek();
        int depth = containers.size();
        LivingHurtEvent event = KuvaBus.post(new LivingHurtEvent(entity, source, container.getNewDamage()));
        dropLeaked(containers, depth);
        if (event.isCanceled() || event.getAmount() <= 0) {
            container.setNewDamage(0);
            return true;
        }
        container.setNewDamage(event.getAmount());
        return false;
    }

    /** 伤害段：actuallyHurt 里扣完吸收之后、扣血之前，这时容器里的就是扣血量。为 0 也发；取消算 0。 */
    public static void damage(@Nonnull LivingEntity entity, @Nonnull DamageSource source,
                              @Nonnull Stack<DamageContainer> containers) {
        if (containers.isEmpty()) {
            return;
        }
        DamageContainer container = containers.peek();
        int depth = containers.size();
        LivingDamageEvent.Pre event = KuvaBus.post(new LivingDamageEvent.Pre(entity, source, container.getNewDamage()));
        dropLeaked(containers, depth);
        container.setNewDamage(event.isCanceled() ? 0 : event.getAmount());
    }

    private static void dropLeaked(@Nonnull Stack<DamageContainer> containers, int depth) {
        while (containers.size() > depth) {
            containers.pop();
        }
    }
}
