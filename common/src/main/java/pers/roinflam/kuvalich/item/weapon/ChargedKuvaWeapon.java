package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;

abstract class ChargedKuvaWeapon extends AbstractKuvaWeapon {
    private final int windup;
    private final int cooldown;

    ChargedKuvaWeapon(Properties properties, int windup, int cooldown) {
        super(properties);
        this.windup = windup;
        this.cooldown = cooldown;
    }

    @Override
    public final @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                               @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public final @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public final int getUseDuration(@NotNull ItemStack stack, @NotNull LivingEntity entity) {
        return 72000;
    }

    @Override
    public final void onUseTick(@NotNull Level level, @NotNull LivingEntity entity, @NotNull ItemStack stack, int remaining) {
        if (level.isClientSide && getUseDuration(stack, entity) - remaining == windup - 1) CHARGE_READY_FX.accept(entity);
    }

    @Override
    public final void releaseUsing(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity, int left) {
        if (level.isClientSide || !(entity instanceof Player player) || !player.isAlive() || player.isSpectator()
                || player.getMainHandItem() != stack || stack.getItem() != this || player.getCooldowns().isOnCooldown(this)
                || left < 0 || getUseDuration(stack, entity) - left < windup) return;
        float power = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        WeaponTrait trait = WeaponTrait.of(this);
        if (trait == null || !Float.isFinite(power) || power <= 0) return;
        player.getCooldowns().addCooldown(this, cooldown);
        player.resetAttackStrengthTicker();
        int count = heavy(player, power);
        KuvaFx.tracking(player, FxId.WEAPON_DASH, trait.id + WeaponTrait.HEAVY, count);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    abstract int heavy(Player player, float power);

    static boolean connect(Player player, LivingEntity target, float damage) {
        return !(target instanceof KuvaLarvlingEntity) && MeleeHit.enemy(player, target)
                && WeaponCombatHandler.secondaryHit(player, target, damage);
    }
}
