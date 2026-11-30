package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.event.AttackEntityEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.LivingEntityUtil;
import pers.roinflam.kuvalich.utils.PlayerUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 德斯特拉Prime
 * Destreza Prime
 */
@EventBusSubscriber
public class DestrezaPrime extends AbstractKuvaWeapon {

    public DestrezaPrime(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.32, 3.0, 0.20);
    }

    @SubscribeEvent(order = 3)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity().level().isRemote) return;
        if (!(event.getTarget() instanceof EntityLivingBase)) return;

        EntityLivingBase hurter = (EntityLivingBase) event.getTarget();
        EntityPlayer attacker = event.getEntity();

        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, DestrezaPrime.class, 0.66);

        if (weapon != null) {
            float cooldownProgress = attacker.getCooledAttackStrength(0.5F);
            float mainDamage = PlayerUtil.getAttackDamage(attacker, hurter);
            float extraDamage = mainDamage * 0.333f * cooldownProgress;

            if (hurter.hurt(attacker.level().damageSources().playerAttack(attacker), extraDamage)) {
                hurter.invulnerableTime = hurter.invulnerableDuration / 2;
            }
        }
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageDestrezaPrime.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedDestrezaPrime.get()));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.movementSpeedDestrezaPrime.get()));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}