package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.stats.StatList;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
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
import pers.roinflam.kuvalich.module.weapon.DamageDisplayTracker;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.network.packet.DamagePacket;
import pers.roinflam.kuvalich.network.packet.DamageInfo;
import pers.roinflam.kuvalich.utils.SynchronizationTask;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.LivingEntityUtil;
import pers.roinflam.kuvalich.utils.EntityUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import java.util.List;
import net.minecraft.util.EnumActionResult;
import pers.roinflam.kuvalich.mc112.attr.Operation;

@EventBusSubscriber
public class Pennant extends AbstractKuvaWeapon {

    public Pennant() {
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.32, 2.4, 0.10);
    }

    @SubscribeEvent(order = 3)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().world.isRemote) return;
        if (!(event.getSource().getTrueSource() instanceof EntityLivingBase)) return;

        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getTrueSource();
        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, Pennant.class);

        if (weapon != null && RandomUtil.percentageChance(32)) {
            event.setAmount(event.getAmount() * 2.4f);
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

        if (chargeTime >= 40) {
            double speed = player.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
            Vec3d lookVec = player.getLookVec();
            player.addVelocity(
                    lookVec.x * speed * 4.25 * 10,
                    0,
                    lookVec.z * speed * 4.25 * 10
            );

            @Nonnull List<EntityLivingBase> entities = EntityUtil.getNearbyEntities(
                    EntityLivingBase.class, player,
                    KuvaWeaponUtil.getMagnification(stack, 12, 4),
                    e -> !e.equals(player)
            );

            int hits = 0;
            for (@Nonnull EntityLivingBase hurter : entities) {
                // 使用indirectMagic（原版自带无视护甲效果）
                if (hurter.attackEntityFrom(
                        DamageSource.causeIndirectMagicDamage(player, player),
                        hurter.getHealth() * 0.2f)) {
                    hits++;

                    new SynchronizationTask(5, 5) {
                        private int tick = 0;

                        @Override
                        public void run() {
                            // 修复 3：实体被移除（卸载 / 消失 / 传送走）时也停止，不再对脱离世界的实体扣血
                            if (++tick > 20 || hurter.getHealth() <= 0.0F || removedFromWorld(hurter)) {
                                this.cancel();
                                return;
                            }

                            float damage = KuvaWeaponUtil.getMagnification(stack,
                                    (hurter.getMaxHealth() - hurter.getHealth()) * 0.25f / 20);
                            damage = damage * 0.3f + damage * tick / 10 * 0.7f;

                            // 先扣血、再显示「扣之前 − 扣之后」的实际掉血：
                            //    Boss 锁血、伤害上限等拦截直接扣血时，数字如实变小或不显示
                            float healthBefore = hurter.getHealth();
                            if (healthBefore - damage > 0.01f) {
                                LivingEntityUtil.damageHealthDirectly(hurter, damage);
                            } else {
                                // 使用indirectMagic
                                LivingEntityUtil.kill(hurter, DamageSource.causeIndirectMagicDamage(player, player));
                                this.cancel();
                            }

                            // 持续伤害走附加通道限流；直接改血量不经过护盾，因此不带护盾图标
                            if (player instanceof EntityPlayerMP serverPlayer) {
                                DamageDisplayTracker.sendDirect(serverPlayer, hurter,
                                        DamageDisplayTracker.resolveDirectLoss(hurter, healthBefore, damage),
                                        "§f", "", "", false, DamagePacket.Channel.SECONDARY);
                            }
                        }
                    }.start();
                }
            }

            // 冲刺的拖尾、起点地面环，打中了再加冲击环（a = 0 旗帜，b = 打中的个数）
            KuvaFx.tracking(player, FxId.WEAPON_DASH, 0, hits);

            player.resetCooldown();
            player.getCooldownTracker().setCooldown(stack.getItem(), 200);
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

    // 1.12.2：卸区块、换维度不置 isDead，要连同 isAddedToWorld 一起看
    private static boolean removedFromWorld(EntityLivingBase entity) {
        return entity.isDead || !entity.isAddedToWorld();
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
