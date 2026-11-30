package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.CriticalHitEvent;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributeManager;
import pers.roinflam.kuvalich.dynamicattribute.DynamicAttributes;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 阿卡提龙（1.20.1版本，使用动态属性系统）
 * Arca Titron (1.20.1 version, using dynamic attribute system)
 */
@EventBusSubscriber
public class ArcaTitron extends AbstractKuvaWeapon {

    /** 击杀叠层上限（amplifier 从 0 起算，9 即第 10 层） */
    private static final int MAX_AMPLIFIER = 9;
    /** 每层给暴击伤害倍率的加成 */
    private static final float CRIT_BONUS_PER_STACK = 0.05f;

    public ArcaTitron(@Nonnull Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.24, 2.0, 0.38);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, order = 6)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isRemote) return;
        if (!(event.getSource().getEntity() instanceof EntityLivingBase)) return;

        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getEntity();
        ItemStack weapon = WeaponEventUtil.getActiveWeapon(attacker);

        if (weapon != null && weapon.getItem() instanceof ArcaTitron) {
            // 修复叠层：原来首杀直接 5 层、之后永远 6 层。现在每次击杀 +1 层，最高 9（共 10 层）；
            //    到顶后只刷新持续时间
            int current = DynamicAttributeManager.getAmplifier(attacker, DynamicAttributes.ARCA_TITRON);
            int newAmplifier = current < 0 ? 0 : Math.min(MAX_AMPLIFIER, current + 1);

            DynamicAttributeManager.apply(
                    attacker,
                    DynamicAttributes.ARCA_TITRON.createInstance(
                            (int) KuvaWeaponUtil.getMagnification(weapon, 400),
                            newAmplifier
                    )
            );
        }
    }

    @SubscribeEvent(order = 1)
    public static void onCriticalHit(@Nonnull CriticalHitEvent event) {
        if (event.getEntity().level().isRemote) return;
        if (!(event.getTarget() instanceof EntityLivingBase)) return;

        EntityPlayer attacker = event.getEntity();
        ItemStack weapon = WeaponEventUtil.getActiveWeapon(attacker);

        if (weapon != null && weapon.getItem() instanceof ArcaTitron) {
            // 修复叠层：暴击加成按实际层数算（原来写死 6 层）。每层 +5%，10 层 +50%
            int amplifier = DynamicAttributeManager.getAmplifier(attacker, DynamicAttributes.ARCA_TITRON);
            if (amplifier >= 0) {
                int level = amplifier + 1;
                float bonusDamage = KuvaWeaponUtil.getMagnification(weapon,
                        event.getDamageModifier() * level * CRIT_BONUS_PER_STACK);

                event.setDamageModifier(event.getDamageModifier() + bonusDamage);
            }
        }
    }

    // Forge 加在 Item 上的方法，故意不写 @Override：Forge 上照样是覆写，别的加载器上由平台那边转调
    public boolean canDisableShield(ItemStack stack, ItemStack shield, EntityLivingBase entity, EntityLivingBase attacker) {
        return true;
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamageArcaTitron.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedArcaTitron.get(), 2));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.min(0, -1 + KuvaWeaponUtil.getMagnification(itemStack,
                1 + ModConfig.KUVA_WEAPON.movementSpeedArcaTitron.get(), 2));
    }

    @Override
    public Operation getMovementSpeedOperation() {
        return Operation.MULTIPLY_BASE;
    }
}
