package pers.roinflam.kuvalich.enchantment;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;

import pers.roinflam.kuvalich.init.KuvaLichEnchantments;
import pers.roinflam.kuvalich.utils.KuvaEnchants;

/**
 * 斩杀附魔
 * Lethal Enchantment
 *
 * 效果：对生命值越低的敌人造成越高的额外伤害
 * Effect: Deal more damage to enemies with lower health
 */
@EventBusSubscriber
public final class LethalEnchantment {

    // 常量定义 / Constants
    private static final float DAMAGE_BONUS_PER_LEVEL = 0.15f;

    private LethalEnchantment() {
    }

    @SubscribeEvent(order = 7)
    public static void onLivingHurt(LivingHurtEvent evt) {
        if (evt.getEntity().level().isClientSide) {
            return;
        }

        if (!(evt.getSource().getDirectEntity() instanceof LivingEntity)) {
            return;
        }

        LivingEntity attacker = (LivingEntity) evt.getSource().getDirectEntity();
        ItemStack weapon = attacker.getMainHandItem();

        if (weapon.isEmpty()) {
            return;
        }

        int enchantLevel = KuvaEnchants.level(weapon, KuvaLichEnchantments.LETHAL, attacker.level());
        if (enchantLevel <= 0) {
            return;
        }

        LivingEntity target = evt.getEntity();
        if (target == null) {
            return;
        }

        // 计算基于目标生命值的额外伤害
        // Calculate bonus damage based on target health
        float healthPercent = 1.0f - (target.getHealth() / target.getMaxHealth());
        float bonusDamage = evt.getAmount() * healthPercent * DAMAGE_BONUS_PER_LEVEL * enchantLevel;

        evt.setAmount(evt.getAmount() + bonusDamage);
    }
}