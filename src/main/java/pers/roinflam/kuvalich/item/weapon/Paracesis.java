package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.SynchronizationTask;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.LivingEntityUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 帕拉西斯
 * Paracesis
 */
@EventBusSubscriber
public class Paracesis extends AbstractKuvaWeapon {

    public Paracesis() {
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.31, 2.6, 0.22);
    }

    @SubscribeEvent(order = 4)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().world.isRemote) return;
        if (!(event.getSource().getTrueSource() instanceof EntityLivingBase)) return;

        EntityLivingBase hurter = event.getEntity();
        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getTrueSource();

        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, Paracesis.class);

        if (weapon != null) {
            if (hurter instanceof EntityPlayer) {
                event.setAmount(event.getAmount() * 2);
            }

            if (RandomUtil.percentageChance(31)) {
                event.setAmount(event.getAmount() * 2.6f);
            }
        }
    }

    @SubscribeEvent(order = 3)
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity().world.isRemote) return;
        if (!(event.getSource().getTrueSource() instanceof EntityLivingBase)) return;

        EntityLivingBase hurter = event.getEntity();
        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getTrueSource();

        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, Paracesis.class);

        if (weapon != null) {
            float totalDamage = event.getAmount();
            float dotDamage = KuvaWeaponUtil.getMagnification(weapon, totalDamage * 0.7f / 100);
            event.setAmount(totalDamage * 0.3f);

            new SynchronizationTask(5, 1) {
                private int tick = 0;

                @Override
                public void run() {
                    // 实体被移除（卸载 / 消失 / 传送走）时也停止，不再对脱离世界的实体扣血（与其他 DoT 一致）
                    if (++tick > 100 || hurter.getHealth() <= 0.0F || removedFromWorld(hurter)) {
                        this.cancel();
                        return;
                    }

                    if (hurter.getHealth() - dotDamage > 0.01f) {
                        LivingEntityUtil.damageHealthDirectly(hurter, dotDamage);
                    } else {
                        LivingEntityUtil.kill(hurter, DamageSource.causeIndirectMagicDamage(attacker, attacker));
                        this.cancel();
                    }
                }
            }.start();
        }
    }

    // 1.12.2：卸区块、换维度不置 isDead，要连同 isAddedToWorld 一起看
    private static boolean removedFromWorld(EntityLivingBase entity) {
        return entity.isDead || !entity.isAddedToWorld();
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageParacesis.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedParacesis.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.min(0, -1 + KuvaWeaponUtil.getMagnification(itemStack,
                1 + ModConfig.KUVA_WEAPON.movementSpeedParacesis.get(), 2));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}
