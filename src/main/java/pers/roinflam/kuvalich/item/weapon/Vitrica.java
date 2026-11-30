package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.event.LivingIncomingDamageEvent;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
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
 * 维特利卡（1.20.1版本，使用动态属性系统）
 * Vitrica (1.20.1 version, using dynamic attribute system)
 */
@EventBusSubscriber
public class Vitrica extends AbstractKuvaWeapon {

    /** 削弱叠层上限（amplifier 从 0 起算，7 即第 8 段） */
    private static final int MAX_AMPLIFIER = 7;

    public Vitrica(@Nonnull Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.23, 2.3, 0.33);
    }

    @SubscribeEvent(order = 1)
    public static void onLivingAttack(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isRemote) return;
        if (!(event.getSource().getEntity() instanceof EntityLivingBase)) return;

        EntityLivingBase hurter = event.getEntity();
        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getEntity();

        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, Vitrica.class);

        if (weapon != null) {
            // 修复叠层：原来写成 Math.min(7, 1)，第二下起永远停在 1 层（-15%），到不了上限。
            //    现在每命中一次 +1 层，最高 7（对应 8 段 -7.5% = -60%）；到顶后只刷新持续时间
            int current = DynamicAttributeManager.getAmplifier(hurter, DynamicAttributes.VITRICA);
            int newAmplifier = current < 0 ? 0 : Math.min(MAX_AMPLIFIER, current + 1);

            DynamicAttributeManager.apply(
                    hurter,
                    DynamicAttributes.VITRICA.createInstance(
                            (int) KuvaWeaponUtil.getMagnification(weapon, 200),
                            newAmplifier
                    )
            );
        }
    }

    @SubscribeEvent(order = 1)
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isRemote) return;
        if (!(event.getSource().getEntity() instanceof EntityLivingBase)) return;

        EntityLivingBase hurter = event.getEntity();
        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getEntity();

        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, Vitrica.class);

        if (weapon != null) {
            // 使用动态属性检测
            float multiplier = DynamicAttributeManager.has(hurter, DynamicAttributes.VITRICA)
                    ? 1.25f
                    : 0.75f;

            event.setAmount(KuvaWeaponUtil.getMagnification(weapon, event.getAmount() * multiplier, 2));
        }
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageVitrica.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedVitrica.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.min(0, -1 + KuvaWeaponUtil.getMagnification(itemStack,
                1 + ModConfig.KUVA_WEAPON.movementSpeedVitrica.get(), 2));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}
