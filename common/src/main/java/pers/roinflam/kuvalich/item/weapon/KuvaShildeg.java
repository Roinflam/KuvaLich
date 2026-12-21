package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;

/**
 * 赤毒重锤
 * Kuva Shildeg
 */
public class KuvaShildeg extends ChargedKuvaWeapon {

    public KuvaShildeg(@Nonnull Item.Properties properties) {
        super(properties, 18, 60);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.31, 2.7, 0.27);
    }

    static boolean strike(MeleeHit hit) {
        boolean slam = hit.descending();
        LivingEntity target = hit.target();
        DynamicAttributeManager.apply(target, DynamicAttributes.PUNCTURE.createInstance(80, 0));
        if (slam) {
            for (LivingEntity nearby : hit.around(3.5, 5)) {
                if (hit.secondary(nearby, 0.5F) && nearby.isAlive()) {
                    nearby.knockback(0.8, target.getX() - nearby.getX(), target.getZ() - nearby.getZ());
                }
            }
        }
        hit.bonus(Math.min(0.5F, target.getArmorValue() * 0.02F) + (slam ? 0.4F : 0));
        return slam;
    }

    // Forge 加在 Item 上的方法，故意不写 @Override：Forge 上照样是覆写，别的加载器上由平台那边转调
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        return true;
    }

    @Override
    int heavy(Player player, float power) {
        int hits = 0;
        for (LivingEntity target : MeleeHit.ahead(player, null, 4, 2, 6)) {
            if (!connect(player, target, power * (1.45F + Math.min(.75F, target.getArmorValue() * .03F)))) continue;
            hits++;
            if (!target.isAlive() || !MeleeHit.enemy(player, target)) continue;
            DynamicAttributeManager.apply(target, DynamicAttributes.PUNCTURE.createInstance(100, 0));
            target.knockback(.9, player.getX() - target.getX(), player.getZ() - target.getZ());
        }
        return hits;
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageKuvaShildeg.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedKuvaShildeg.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.min(0, -1 + KuvaWeaponUtil.getMagnification(itemStack,
                1 + ModConfig.KUVA_WEAPON.movementSpeedKuvaShildeg.get(), 2));
    }

    @Override
    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
}