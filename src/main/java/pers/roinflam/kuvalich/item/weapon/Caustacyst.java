package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 腐蚀镰刀（1.20.1版本，使用动态属性系统）
 * Caustacyst (1.20.1 version, using dynamic attribute system)
 */
@EventBusSubscriber
public class Caustacyst extends AbstractKuvaWeapon {

    public Caustacyst(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.09, 2.0, 0.37);
    }

    @SubscribeEvent(order = 6)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isRemote) return;
        if (!(event.getSource().getEntity() instanceof EntityLivingBase)) return;

        EntityLivingBase hurter = event.getEntity();
        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getEntity();

        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, Caustacyst.class);

        if (weapon != null) {
            String weaponType = KuvaWeaponUtil.getType(weapon);

            if (weaponType.equalsIgnoreCase("poison")) {
                // 替换为动态属性系统
                DynamicAttributeManager.apply(
                        hurter,
                        DynamicAttributes.VIRUS.createInstance(
                                (int) KuvaWeaponUtil.getMagnification(weapon, 150),
                                9
                        )
                );
            } else {
                event.setAmount(KuvaWeaponUtil.getMagnification(weapon, event.getAmount() * 0.75f));
                // 替换为动态属性系统
                DynamicAttributeManager.apply(
                        hurter,
                        DynamicAttributes.VIRUS.createInstance(
                                (int) KuvaWeaponUtil.getMagnification(weapon, 150),
                                0
                        )
                );
            }
        }
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageCaustacyst.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedCaustacyst.get()));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.movementSpeedCaustacyst.get()));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}