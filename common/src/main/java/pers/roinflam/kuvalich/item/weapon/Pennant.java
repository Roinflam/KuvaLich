package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.module.weapon.WeaponElementSystem;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;

public class Pennant extends ChargedKuvaWeapon {

    public Pennant(@Nonnull Properties properties) {
        super(properties, 20, 120);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.32, 2.4, 0.10);
    }

    static boolean strike(MeleeHit hit) {
        MobEffectInstance haste = hit.player().getEffect(MobEffects.DIG_SPEED);
        return haste != null && haste.getAmplifier() >= 4;
    }

    @Override
    int heavy(Player player, float power) {
        int hits = 0, kills = 0;
        for (LivingEntity target : MeleeHit.nearby(player, player, 4, 8, e -> !(e instanceof KuvaLarvlingEntity)
                && Math.abs(e.getY() - player.getY()) <= 1.8 && MeleeHit.enemy(player, e))) {
            float missing = Math.max(0, target.getMaxHealth() - target.getHealth());
            if (!connect(player, target, power * 1.5F + Math.min(power, missing * .2F))) continue;
            hits++;
            if (target.isDeadOrDying()) kills++;
            else if (MeleeHit.enemy(player, target)) WeaponElementSystem.applySlash(target, player, power, 1, 1);
        }
        if (kills > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, MeleeRules.pennantHasteTicks(kills), 4,
                    false, false, true));
        }
        return hits;
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamagePennant.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedPennant.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.movementSpeedPennant.get(), 2));
    }

    @Override
    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
}
