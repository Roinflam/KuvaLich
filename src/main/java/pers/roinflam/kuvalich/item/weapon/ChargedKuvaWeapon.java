package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.stats.StatList;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumAction;
import net.minecraft.world.World;
import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import net.minecraft.util.EnumActionResult;

abstract class ChargedKuvaWeapon extends AbstractKuvaWeapon {
    private final int windup;
    private final int cooldown;

    ChargedKuvaWeapon(int windup, int cooldown) {
        this.windup = windup;
        this.cooldown = cooldown;
    }

    @Override
    public final @Nonnull ActionResult<ItemStack> onItemRightClick(@Nonnull World level, @Nonnull EntityPlayer player,
                                                                   @Nonnull EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (hand != EnumHand.MAIN_HAND || player.getCooldownTracker().hasCooldown(this)) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public final @Nonnull EnumAction getItemUseAction(@Nonnull ItemStack stack) {
        return EnumAction.NONE;
    }

    @Override
    public final int getMaxItemUseDuration(@Nonnull ItemStack stack) {
        return 72000;
    }

    @Override
    public final void onUsingTick(@Nonnull ItemStack stack, @Nonnull EntityLivingBase entity, int remaining) {
        if (entity.world.isRemote && getMaxItemUseDuration(stack) - remaining == windup - 1) CHARGE_READY_FX.accept(entity);
    }

    @Override
    public final void onPlayerStoppedUsing(@Nonnull ItemStack stack, @Nonnull World level, @Nonnull EntityLivingBase entity, int left) {
        if (level.isRemote || !(entity instanceof EntityPlayer player) || !player.isEntityAlive() || player.isSpectator()
                || player.getHeldItemMainhand() != stack || stack.getItem() != this || player.getCooldownTracker().hasCooldown(this)
                || left < 0 || getMaxItemUseDuration(stack) - left < windup) return;
        float power = (float) player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        WeaponTrait trait = WeaponTrait.of(this);
        if (trait == null || !Float.isFinite(power) || power <= 0) return;
        player.getCooldownTracker().setCooldown(this, cooldown);
        player.resetCooldown();
        int count = heavy(player, power);
        KuvaFx.tracking(player, FxId.WEAPON_DASH, trait.id + WeaponTrait.HEAVY, count);
        player.addStat(StatList.getObjectUseStats(this));
    }

    abstract int heavy(EntityPlayer player, float power);

    static boolean connect(EntityPlayer player, EntityLivingBase target, float damage) {
        return !(target instanceof KuvaLarvlingEntity) && MeleeHit.enemy(player, target)
                && WeaponCombatHandler.secondaryHit(player, target, damage);
    }
}
