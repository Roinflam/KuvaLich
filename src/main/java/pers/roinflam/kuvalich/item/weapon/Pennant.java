package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.potion.PotionEffect;
import net.minecraft.init.MobEffects;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.item.EnumAction;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.module.weapon.WeaponElementSystem;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.mc112.attr.Operation;
import static pers.roinflam.kuvalich.mc112.entity.Entities.isRemoved;

public class Pennant extends ChargedKuvaWeapon {

    public Pennant() {
        super(20, 120);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.32, 2.4, 0.10);
    }

    static boolean strike(MeleeHit hit) {
        PotionEffect haste = hit.player().getActivePotionEffect(MobEffects.HASTE);
        return haste != null && haste.getAmplifier() >= 4;
    }

    @Override
    int heavy(EntityPlayer player, float power) {
        int hits = 0, kills = 0;
        for (EntityLivingBase target : MeleeHit.nearby(player, player, 4, 8, e -> !(e instanceof KuvaLarvlingEntity)
                && Math.abs(e.posY - player.posY) <= 1.8 && MeleeHit.enemy(player, e))) {
            float missing = Math.max(0, target.getMaxHealth() - target.getHealth());
            if (!connect(player, target, power * 1.5F + Math.min(power, missing * .2F))) continue;
            hits++;
            if (target.getHealth() <= 0) kills++;
            else if (MeleeHit.enemy(player, target)) WeaponElementSystem.applySlash(target, player, power, 1, 1);
        }
        if (kills > 0) {
            player.addPotionEffect(new PotionEffect(MobEffects.HASTE, MeleeRules.pennantHasteTicks(kills), 4,
                    false, false));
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
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}
