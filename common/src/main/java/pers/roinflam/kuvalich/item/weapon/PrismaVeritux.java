package pers.roinflam.kuvalich.item.weapon;

import com.google.common.collect.Multimap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import pers.roinflam.kuvalich.base.item.AbstractKuvaWeapon;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.AttributesUtil;
import pers.roinflam.kuvalich.utils.KuvaWeaponUtil;
import pers.roinflam.kuvalich.utils.RandomUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.UUID;
import javax.annotation.Nonnull;

/**
 * 棱晶维利图（1.20.1版本，修复攻击距离问题）
 * Prisma Veritux (1.20.1 version, fixed reach distance issue)
 */
public class PrismaVeritux extends AbstractKuvaWeapon {

    /**
     * 实体交互距离UUID（用于攻击距离）
     * Entity reach UUID (for attack range)
     */
    private static final UUID ENTITY_REACH_UUID = UUID.fromString("e4e74f53-41a0-f8ae-41e8-8de5cfd7f2ee");

    public PrismaVeritux(@Nonnull Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getBaseAttribute(ItemStack itemStack) {
        double damage = RandomUtil.percentageChance(95) ? 1.0 : RandomUtil.getInt(80, 120) / 100.0;
        return setBaseWeaponAttribute(itemStack, damage, 0.30, 2.0, 0.20);
    }

    static boolean strike(MeleeHit hit) {
        float distance = hit.player().distanceTo(hit.target());
        hit.bonus(Math.max(0, Math.min(0.75F, (distance - 2) * 0.25F)));
        return distance > 2;
    }

    /**
     * 重写属性修饰符以添加交互距离
     * Override attribute modifiers to add reach distance
     */
    @Override
    public @NotNull Multimap<Attribute, AttributeModifier> getAttributeModifiers(
            @NotNull EquipmentSlot slot,
            @NotNull ItemStack stack) {

        // 先获取基础属性（攻击力、攻速等）
        // First get base attributes (attack damage, speed, etc.)
        Multimap<Attribute, AttributeModifier> multimap = super.getAttributeModifiers(slot, stack);

        if (slot == EquipmentSlot.MAINHAND) {
            double reachBonus = KuvaWeaponUtil.getMagnification(stack, 1, 2);

            // 添加方块交互距离（挖掘、放置方块）
            // Add block reach (mining, placing blocks)
            // 平台没有交互距离属性时取到 null，这一条就不加
            Attribute blockReach = Services.attributes().blockReach();
            if (blockReach != null) {
                multimap.put(
                        blockReach,
                        new AttributeModifier(
                                REACH_DISTANCE,  // 使用基类定义的UUID
                                Reference.MOD_ID + ":block_reach",
                                reachBonus,
                                AttributeModifier.Operation.ADDITION
                        )
                );
            }

            // 关键修复：添加实体交互距离（攻击、交互实体）
            // Critical fix: Add entity reach (attacking, interacting with entities)
            Attribute entityReach = Services.attributes().entityReach();
            if (entityReach != null) {
                multimap.put(
                        entityReach,
                        new AttributeModifier(
                                ENTITY_REACH_UUID,  // 使用独立的UUID避免冲突
                                Reference.MOD_ID + ":entity_reach",
                                reachBonus,
                                AttributeModifier.Operation.ADDITION
                        )
                );
            }
        }

        return multimap;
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
        return AttributeModifier.Operation.MULTIPLY_BASE;
    }
}