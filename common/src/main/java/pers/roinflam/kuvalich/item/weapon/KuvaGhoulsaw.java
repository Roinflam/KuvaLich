package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.module.weapon.WeaponElementSystem;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;

public final class KuvaGhoulsaw extends AbstractKuvaWeapon {
    public KuvaGhoulsaw(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack stack) {
        return setBaseWeaponAttribute(stack, 1, 0.25, 2.1, 0.32);
    }

    static boolean strike(MeleeHit hit) {
        if (!MeleeHit.enemy(hit.player(), hit.target())) return false;
        WeaponElementSystem.applySlash(hit.target(), hit.player(), hit.effectiveDamage(), 1, 1);
        return true;
    }

    @Override
    public double getAttackDamageAmount(ItemStack stack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(stack,
                ModConfig.KUVA_WEAPON.attackDamageKuvaGhoulsaw.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack stack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(stack,
                ModConfig.KUVA_WEAPON.attackSpeedKuvaGhoulsaw.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack stack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(stack,
                ModConfig.KUVA_WEAPON.movementSpeedKuvaGhoulsaw.get(), 2));
    }
}
