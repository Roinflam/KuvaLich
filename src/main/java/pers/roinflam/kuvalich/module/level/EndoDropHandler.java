package pers.roinflam.kuvalich.module.level;

import net.minecraft.world.WorldServer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.module.weapon.WeaponModuleHandler;
import pers.roinflam.kuvalich.utils.RandomUtil;

import javax.annotation.Nonnull;

/**
 * 内融核心（Endo）掉落事件处理器
 * <p>
 * 条件：等级系统启用 + 击杀者持开光武器 + 击杀Monster → 概率掉落内融核心
 * 击杀者可以是任何LivingEntity（玩家、女仆、铁傀儡、驯服狼等均可触发）
 * 掉落数量由配置 endoDropMinAmount / endoDropMaxAmount 控制
 * </p>
 *
 * @author RoinFlam
 */
@EventBusSubscriber
public class EndoDropHandler {

    /**
     * 监听生物死亡事件，处理内融核心掉落
     */
    @SubscribeEvent(order = 2)
    public static void onLivingDeath(@Nonnull LivingDeathEvent event) {
        if (!ModuleLevelHelper.isLevelSystemEnabled()) { return; }
        if (event.getEntity().level().isClientSide()) { return; }
        if (!(event.getEntity() instanceof EntityMob)) { return; }

        // 击杀者必须是LivingEntity（玩家、女仆、铁傀儡等均可）
        if (!(event.getSource().getEntity() instanceof EntityLivingBase killer)) { return; }

        // 击杀者主手必须持有已开光的武器
        ItemStack weapon = killer.getHeldItemMainhand();
        if (weapon.isEmpty() || !WeaponModuleHandler.hasBase(weapon)) { return; }

        // 基础掉落概率判定
        double chance = ModConfig.KUVA_LICH.endoDropChance.get();
        if (chance <= 0 || !RandomUtil.percentageChance(chance)) { return; }

        // 根据配置计算掉落数量
        int minAmount = ModConfig.KUVA_LICH.endoDropMinAmount.get();
        int maxAmount = ModConfig.KUVA_LICH.endoDropMaxAmount.get();
        int amount = (minAmount >= maxAmount) ? minAmount : RandomUtil.getInt(minAmount, maxAmount);

        // 掉落内融核心（在被击杀怪物的位置）
        ItemStack endoStack = new ItemStack(KuvaLichItems.ENDO.get(), amount);
        WorldServer level = (WorldServer) event.getEntity().level();
        EntityItem entityItem = new EntityItem(level,
                event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ(), endoStack);
        level.spawnEntity(entityItem);
    }
}