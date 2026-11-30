package pers.roinflam.kuvalich.enchantment;

import pers.roinflam.kuvalich.mc112.damage.DamageTags;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.enchantment.EnchantmentHelper;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.init.KuvaLichEnchantments;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.KuvaPalette;
import pers.roinflam.kuvalich.utils.PlayerFeedback;

import pers.roinflam.kuvalich.base.enchantment.AbstractEnchantment;

/**
 * 死亡抵抗附魔
 * Death Resistance Enchantment
 *
 * 效果：提供对致命伤害的抵抗
 * Effect: Provide resistance to lethal damage
 *
 * 注意：具体的死亡抵抗逻辑需要在LivingDeathEvent中实现
 * Note: Specific death resistance logic needs to be implemented in LivingDeathEvent
 */
@EventBusSubscriber
public class DeathResistanceEnchantment extends AbstractEnchantment {

    // 常量定义 / Constants
    private static final int MAX_LEVEL = 3;
    private static final int BASE_ENCHANTABILITY = 25;
    private static final int ENCHANTABILITY_PER_LEVEL = 25;

    // 以下三个数值是本次补实现时定的，语言文件只写了"牺牲经验值抵抗致命伤害,牺牲的数值基于附魔等级与伤害值"，
    //    没有给出公式，按需调整即可
    /** 1 级时每点致命伤害要消耗的经验点数；等级越高越便宜（除以等级） */
    private static final float XP_COST_PER_DAMAGE = 4.0F;
    /** 抵抗成功后保留的生命值 */
    private static final float HEALTH_LEFT_AFTER_RESIST = 1.0F;

    public DeathResistanceEnchantment() {
        super(Rarity.VERY_RARE,
                EnumEnchantmentType.ARMOR,
                new EntityEquipmentSlot[]{
                        EntityEquipmentSlot.HEAD,
                        EntityEquipmentSlot.CHEST,
                        EntityEquipmentSlot.LEGS,
                        EntityEquipmentSlot.FEET
                },
                "death_resistance");
    }

    /**
     * 本附魔原来只有注册、没有任何效果实现（应是移植时丢了）。补上：
     * 玩家受到致命伤害时，若护甲带本附魔且经验足够，扣除经验并把伤害压到只剩 1 点血。
     *
     * <p>用 LivingDamageEvent 而不是 LivingHurtEvent：这里的伤害已经扣过护甲、抗性和吸收，
     * 才能准确判断"这一下会不会死"。优先级最低，让其他减伤先算完。</p>
     *
     * <p>不拦截 {@code BYPASSES_INVULNERABILITY}（/kill、虚空）这类伤害。</p>
     *
     * @param evt 伤害事件
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 3)
    public static void onLivingDamage(LivingDamageEvent.Pre evt) {
        if (!(evt.getEntity() instanceof EntityPlayer player) || player.world.isRemote) {
            return;
        }
        if (DamageTags.is(evt.getSource(), DamageTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float damage = evt.getAmount();
        if (damage < player.getHealth()) {
            return;
        }
        int level = getMaxEnchantmentLevel(player);
        if (level <= 0) {
            return;
        }
        int cost = (int) Math.ceil(damage * XP_COST_PER_DAMAGE / level);
        int available = getTotalExperiencePoints(player);
        if (cost <= 0 || available < cost) {
            return;
        }
        takeExperiencePoints(player, cost);
        float newDamage = Math.max(0.0F, player.getHealth() - HEALTH_LEFT_AFTER_RESIST);
        evt.setAmount(newDamage);
        // 金色护壳、地面环和死亡抵抗的声音由客户端放（以前借的是不死图腾的声音）
        KuvaFx.tracking(player, FxId.LAST_STAND, 0, 0);
        PlayerFeedback.actionBar(player, KuvaPalette.ACCENT, "message.kuvalich.deathResistance", cost);
        LogUtil.debugEvent("死亡抵抗", player.getName(),
                "等级=" + level + " 致命伤害=" + damage + " 消耗经验=" + cost);
    }

    /**
     * 取四件护甲上本附魔的最高等级
     *
     * @param entity 目标实体
     * @return 最高等级，没有则为 0
     */
    private static int getMaxEnchantmentLevel(EntityLivingBase entity) {
        int maxLevel = 0;
        for (ItemStack armor : entity.getArmorInventoryList()) {
            if (armor == null || armor.isEmpty()) {
                continue;
            }
            maxLevel = Math.max(maxLevel, EnchantmentHelper.getEnchantmentLevel(
                    KuvaLichEnchantments.DEATH_RESISTANCE.get(), armor));
        }
        return maxLevel;
    }

    /**
     * 按当前等级和进度实际算出玩家拥有的经验点数
     *
     * <p>不用 {@code player.totalExperience}：附魔台扣等级时原版不会同步更新它，数值会失真。</p>
     *
     * @param player 玩家
     * @return 经验点数
     */
    private static int getTotalExperiencePoints(EntityPlayer player) {
        int total = 0;
        for (int lvl = 0; lvl < player.experienceLevel; lvl++) {
            total += xpNeededForLevel(lvl);
        }
        total += (int) (player.experience * player.xpBarCap());
        return total;
    }

    /**
     * 1.12.2：原版 addExperience 传负数只会把进度扣成负的、不降级，这里照 1.20.1 giveExperiencePoints 的扣法：
     * 进度扣到负数就降一级、把欠的从上一级里扣
     */
    private static void takeExperiencePoints(EntityPlayer player, int amount) {
        int xp = -amount;
        player.addScore(xp);
        player.experience += (float) xp / (float) player.xpBarCap();
        player.experienceTotal = Math.max(0, player.experienceTotal + xp);
        while (player.experience < 0.0F) {
            float owed = player.experience * (float) player.xpBarCap();
            if (player.experienceLevel > 0) {
                player.addExperienceLevel(-1);
                player.experience = 1.0F + owed / (float) player.xpBarCap();
            } else {
                player.addExperienceLevel(-1);
                player.experience = 0.0F;
            }
        }
    }

    /**
     * 从第 lvl 级升到 lvl+1 级需要的经验（与原版 {@code Player.getXpNeededForNextLevel} 同一公式）
     *
     * @param lvl 当前等级
     * @return 所需经验
     */
    private static int xpNeededForLevel(int lvl) {
        if (lvl >= 30) {
            return 112 + (lvl - 30) * 9;
        }
        if (lvl >= 15) {
            return 37 + (lvl - 15) * 5;
        }
        return 7 + lvl * 2;
    }

    @Override
    public int getMaxLevel() {
        return MAX_LEVEL;
    }

    @Override
    public int getMinEnchantability(int enchantmentLevel) {
        return BASE_ENCHANTABILITY + (enchantmentLevel - 1) * ENCHANTABILITY_PER_LEVEL;
    }
}
