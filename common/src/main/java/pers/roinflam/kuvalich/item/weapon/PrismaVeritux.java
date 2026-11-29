package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.utils.KuvaAttrs;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.WeaponEventUtil;

import javax.annotation.Nonnull;
import java.util.function.BiConsumer;

/**
 * 棱晶维利图（1.20.1版本，修复攻击距离问题）
 * Prisma Veritux (1.20.1 version, fixed reach distance issue)
 */
@EventBusSubscriber
public class PrismaVeritux extends AbstractKuvaWeapon {

    public PrismaVeritux(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.30, 2.0, 0.20);
    }

    @SubscribeEvent(order = 2)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity)) return;

        LivingEntity hurter = event.getEntity();
        LivingEntity attacker = (LivingEntity) event.getSource().getEntity();

        ItemStack weapon = WeaponEventUtil.checkWeaponAttack(attacker, PrismaVeritux.class);

        if (weapon != null) {
            if (hurter.getArmorValue() > 0) {
                // 目标有护甲时不额外增伤
                // No extra damage when target has armor
            } else {
                // 目标无护甲时增加25%伤害
                // +25% damage when target has no armor
                event.setAmount(event.getAmount() * KuvaWeaponUtil.getMagnification(weapon, 1.25f));
            }
        }
    }

    /**
     * 在基础属性之外加方块、实体交互距离
     * Add block and entity reach on top of the base attributes
     */
    @Override
    protected void addWeaponModifiers(ItemStack stack, BiConsumer<Holder<Attribute>, AttributeModifier> out) {
        super.addWeaponModifiers(stack, out);

        double reachBonus = KuvaWeaponUtil.getMagnification(stack, 1, 2);
        out.accept(Attributes.BLOCK_INTERACTION_RANGE, KuvaAttrs.modifier("weapon_block_reach", reachBonus, KuvaAttrs.ADD));
        out.accept(Attributes.ENTITY_INTERACTION_RANGE, KuvaAttrs.modifier("weapon_entity_reach", reachBonus, KuvaAttrs.ADD));
    }

    // Forge 加在 Item 上的方法，故意不写 @Override：Forge 上照样是覆写，别的加载器上由平台那边转调
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        return true;
    }

    @Override
    public double getAttackDamageAmount(ItemStack itemStack) {
        return AttributesUtil.getDamage(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackDamagePrismaVeritux.get()));
    }

    @Override
    public double getAttackSpeedAmount(ItemStack itemStack) {
        return AttributesUtil.getDamageSpeed(KuvaWeaponUtil.getMagnification(itemStack,
                ModConfig.KUVA_WEAPON.attackSpeedPrismaVeritux.get()));
    }

    @Override
    public double getMovementSpeedAmount(ItemStack itemStack) {
        return Math.min(0, -1 + KuvaWeaponUtil.getMagnification(itemStack,
                1 + ModConfig.KUVA_WEAPON.movementSpeedPrismaVeritux.get()));
    }

    @Override
    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
    }
}