package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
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

    public Machete(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.10, 1.5, 0.15);
    }

    @SubscribeEvent(order = 1)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getSource().getEntity() instanceof Player)) return;
        if (!(event.getEntity() instanceof Animal || event.getEntity() instanceof Monster)) return;
        if (!couldChangeDimensions(event.getEntity())) return;

        Player player = (Player) event.getSource().getEntity();
        ItemStack weapon = WeaponEventUtil.getActiveWeapon(player);

        if (weapon != null && weapon.getItem() instanceof Machete) {
            Collection<ItemEntity> drops = event.getDrops();
            for (ItemEntity drop : drops) {
                ItemStack dropStack = drop.getItem();
                if (!(dropStack.getItem() instanceof ArmorItem) &&
                        !(dropStack.getItem() instanceof SwordItem) &&
                        !(dropStack.getItem() instanceof TieredItem)) {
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

    // 1.20.1 的 canChangeDimensions()：骑乘中、被骑、睡着的不算，凋灵也不算。1.21.1 换成了 canUsePortal，
    // 那个要求活着，掉落时已经死了，所以照旧规则自己判，再问一遍新的 canChangeDimensions 给别的模组留口子
    private static boolean couldChangeDimensions(LivingEntity entity) {
        return !entity.isPassenger() && !entity.isVehicle() && !entity.isSleeping()
                && !(entity instanceof WitherBoss)
                && entity.canChangeDimensions(entity.level(), entity.level());
    }
}
