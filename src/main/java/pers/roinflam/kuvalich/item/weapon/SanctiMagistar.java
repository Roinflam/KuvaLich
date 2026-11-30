package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.util.DamageSource;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.SynchronizationTask;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.EntityUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import javax.annotation.Nonnull;
import java.util.List;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 圣教权杖
 * Sancti Magistar
 */
@EventBusSubscriber
public class SanctiMagistar extends AbstractKuvaWeapon {

    public SanctiMagistar(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.30, 2.0, 0.20);
    }

    @SubscribeEvent(order = 2)
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isRemote) return;

        DamageSource damageSource = event.getSource();
        EntityLivingBase hurter = event.getEntity();

        if (damageSource.getTrueSource() instanceof EntityLivingBase) {
            EntityLivingBase attacker = (EntityLivingBase) damageSource.getTrueSource();
            ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, SanctiMagistar.class);

            if (weapon != null) {
                float healAmount = KuvaWeaponUtil.getMagnification(weapon, event.getAmount() * 0.05f, 0.5f) / 50;

                new SynchronizationTask(5, 1) {
                    private int ticks = 0;

                    @Override
                    public void run() {
                        if (++ticks > 50) {
                            this.cancel();
                            return;
                        }

                        @Nonnull List<EntityLivingBase> entities = EntityUtil.getNearbyEntities(
                                EntityLivingBase.class, attacker, 15,
                                e -> e.getClass() == attacker.getClass() && !e.equals(hurter)
                        );

                        for (@Nonnull EntityLivingBase ally : entities) {
                            ally.heal(healAmount);
                        }
                    }
                }.start();
            }
        } else if (damageSource.getImmediateSource() == null) {
            ItemStack weapon = WeaponEventUtil.getActiveWeapon(hurter);

            if (weapon != null && weapon.getItem() instanceof SanctiMagistar) {
                event.setAmount(event.getAmount() - KuvaWeaponUtil.getMagnification(weapon, event.getAmount() * 0.5f, 2));
            }
        }
    }

    // Forge 加在 Item 上的方法，故意不写 @Override：Forge 上照样是覆写，别的加载器上由平台那边转调
    public boolean canDisableShield(ItemStack stack, ItemStack shield, EntityLivingBase entity, EntityLivingBase attacker) {
        return true;
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageSanctiMagistar.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedSanctiMagistar.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.min(0, -1 + KuvaWeaponUtil.getMagnification(itemStack,
                1 + ModConfig.KUVA_WEAPON.movementSpeedSanctiMagistar.get(), 2));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}