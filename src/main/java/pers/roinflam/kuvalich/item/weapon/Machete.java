package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import javax.annotation.Nonnull;
import java.util.Collection;

/**
 * 砍刀
 * Machete
 */
@EventBusSubscriber
public class Machete extends AbstractKuvaWeapon {

    public Machete() {
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.10, 1.5, 0.15);
    }

    @SubscribeEvent(order = 1)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity().world.isRemote) return;
        if (!(event.getSource().getTrueSource() instanceof EntityPlayer)) return;
        if (!(event.getEntity() instanceof EntityAnimal || event.getEntity() instanceof EntityMob)) return;
        // 1.12.2 没有 canChangeDimensions，Boss 不能换维度那层意思由 isNonBoss 表达
        if (!event.getEntity().isNonBoss()) return;

        EntityPlayer player = (EntityPlayer) event.getSource().getTrueSource();
        ItemStack weapon = WeaponEventUtil.getActiveWeapon(player);

        if (weapon != null && weapon.getItem() instanceof Machete) {
            Collection<EntityItem> drops = event.getDrops();
            for (EntityItem drop : drops) {
                ItemStack dropStack = drop.getItem();
                if (!(dropStack.getItem() instanceof ItemArmor) &&
                        !(dropStack.getItem() instanceof ItemSword) &&
                        !(dropStack.getItem() instanceof ItemTool) &&
                        !(dropStack.getItem() instanceof ItemHoe)) {
                    dropStack.setCount(dropStack.getCount() * RandomUtil.getInt(1, 3));
                }
            }
        }
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        // 注意：配置值必须加.get()
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageMachete.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedMachete.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.movementSpeedMachete.get(), 2));
    }
}