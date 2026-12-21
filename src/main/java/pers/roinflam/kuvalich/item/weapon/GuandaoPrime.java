package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.mc112.attr.Operation;
import static pers.roinflam.kuvalich.mc112.entity.Entities.isRemoved;

/**
 * 关刀Prime（1.20.1版本，使用动态属性系统）
 * Guandao Prime (1.20.1 version, using dynamic attribute system)
 */
public class GuandaoPrime extends AbstractKuvaWeapon {

    public GuandaoPrime() {
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.32, 2.4, 0.20);
    }

    static boolean strike(MeleeHit hit) {
        int speed = Math.min(40, DynamicAttributeManager.getAmplifier(hit.player(), DynamicAttributes.GUANDAO_PRIME) + 9);
        DynamicAttributeManager.apply(hit.player(), DynamicAttributes.GUANDAO_PRIME.createInstance(100, speed - 1));
        hit.bonus(Math.min(0.5F, hit.target().getMaxHealth() * 0.02F / hit.damage()));
        return speed == 40;
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageGuandaoPrime.get(), 2));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedGuandaoPrime.get()));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.movementSpeedGuandaoPrime.get()));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}
