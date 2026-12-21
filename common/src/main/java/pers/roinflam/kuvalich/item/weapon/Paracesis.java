package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;

/**
 * 帕拉西斯
 * Paracesis
 */
public class Paracesis extends AbstractKuvaWeapon {

    public Paracesis(@Nonnull Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.31, 2.6, 0.22);
    }

    // 原作满级后能重置 Sentient 的伤害适应，这里对应玄骸的适应抗性。
    static boolean strike(MeleeHit hit) {
        boolean kuva = hit.target() instanceof AbstractKuva;
        boolean stripped = hit.target() instanceof Enemy && hit.target().removeEffect(MobEffects.DAMAGE_RESISTANCE);
        boolean adapted = hit.target() instanceof KuvaMasterEntity lich && lich.resetAdaptation();
        hit.bonus((kuva ? 0.5F : 0) + (stripped ? 0.5F : 0));
        return kuva || stripped || adapted;
    }

    // 玄骸护盾会把这一刀吃成 0 伤害，命中事件不触发，所以挥中时先清一次
    public static void onSwing(Player player, Entity target) {
        if (target instanceof KuvaMasterEntity lich && !MeleeHit.friendly(player, lich)
                && WeaponTrait.of(player.getMainHandItem().getItem()) == WeaponTrait.PARACESIS
                && WeaponTrait.PARACESIS.ready(player.getAttackStrengthScale(0.5F))) {
            lich.resetAdaptation();
        }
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
    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
}
