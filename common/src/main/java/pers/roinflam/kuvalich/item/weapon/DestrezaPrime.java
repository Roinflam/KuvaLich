package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;

/**
 * 德斯特拉Prime
 * Destreza Prime
 */
public class DestrezaPrime extends ChargedKuvaWeapon {
    /** 右键直刺要按住的刻数，第一人称的预备动作按同一个数排。 */
    public static final int WINDUP = 10;

    public DestrezaPrime(@Nonnull Item.Properties properties) {
        super(properties, WINDUP, 32);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.32, 3.0, 0.20);
    }

    static boolean strike(MeleeHit hit) {
        Vec3 facing = Vec3.directionFromRotation(0, hit.target().getYRot());
        Vec3 from = hit.player().position().subtract(hit.target().position());
        boolean behind = from.dot(facing) < 0;
        hit.bonus(behind ? 0.75F : 0.25F);
        return behind;
    }

    @Override
    int heavy(Player player, float power) {
        int hits = 0;
        for (LivingEntity target : MeleeHit.ahead(player, null, 5, .72, 3)) {
            if (connect(player, target, power * (hits == 0 ? 2.2F : 1.35F))) hits++;
        }
        return hits;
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
    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
}