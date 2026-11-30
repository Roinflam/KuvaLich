package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.stats.StatList;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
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
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import net.minecraft.util.EnumActionResult;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 收割者Prime
 * Reaper Prime
 */
@EventBusSubscriber
public class ReaperPrime extends AbstractKuvaWeapon {

    public ReaperPrime() {
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.35, 2.5, 0.25);
    }

    @SubscribeEvent(order = 1)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().world.isRemote) return;
        if (!(event.getSource().getTrueSource() instanceof EntityLivingBase)) return;

        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getTrueSource();
        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, ReaperPrime.class);

        if (weapon != null) {
            float healAmount = KuvaWeaponUtil.getMagnification(weapon, event.getAmount() * 0.1f);
            attacker.heal(healAmount);
        }
    }

    @Override
    public @Nonnull ActionResult<ItemStack> onItemRightClick(@Nonnull World level, @Nonnull EntityPlayer player, @Nonnull EnumHand hand) {
        ItemStack itemstack = player.getHeldItem(hand);
        player.setActiveHand(hand);
        return ActionResult.newResult(EnumActionResult.SUCCESS, itemstack);
    }

    @Override
    public @Nonnull EnumAction getItemUseAction(@Nonnull ItemStack stack) {
        return EnumAction.BOW;
    }

    @Override
    public int getMaxItemUseDuration(@Nonnull ItemStack stack) {
        return 72000;
    }

    @Override
    public void onPlayerStoppedUsing(@Nonnull ItemStack stack, @Nonnull World level, @Nonnull EntityLivingBase entity, int timeLeft) {
        if (!(entity instanceof EntityPlayer)) return;

        EntityPlayer player = (EntityPlayer) entity;
        int chargeTime = (getMaxItemUseDuration(stack) - timeLeft) * 2;

        if (chargeTime >= 10) {
            double magnification = Mth.clamp(
                    (chargeTime - 10) / 20.0,
                    0.5,
                    1.5
            );

            double speed = KuvaWeaponUtil.getMagnification(
                    stack,
                    player.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue(),
                    3
            );

            Vec3d lookVec = player.getLookVec();
            player.addVelocity(
                    lookVec.x * speed * 4.25 * 5 * magnification,
                    0,
                    lookVec.z * speed * 4.25 * 5 * magnification
            );

            // 冲刺的拖尾和起点地面环（a = 1 收割者·Prime；这一下不带范围伤害，命中数恒为 0）
            KuvaFx.tracking(player, FxId.WEAPON_DASH, 1, 0);

            player.getCooldownTracker().setCooldown(stack.getItem(), (int) (60 * magnification));
            player.addStat(StatList.getObjectUseStats(stack.getItem()));
        }
    }

    /** 用满这么多 tick 时蓄力正好满（放开时 {@code (用时) * 2 >= 40}） */
    private static final int CHARGE_FULL_TICKS = 20;

    /**
     * 蓄满提示：客户端在数到满蓄力的那一 tick 给持有者本人一个小光环和提示音。
     * 这一 tick 的剩余时长要减一以后才算进放开时的用时，所以看的是第 19 个 tick
     */
    @Override
    public void onUsingTick(@Nonnull ItemStack stack, @Nonnull EntityLivingBase entity, int remaining) {
        if (entity.world.isRemote && getMaxItemUseDuration(stack) - remaining == CHARGE_FULL_TICKS - 1) {
            CHARGE_READY_FX.accept(entity);
        }
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageReaperPrime.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedReaperPrime.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.max(0, KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.movementSpeedReaperPrime.get(), 2));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}