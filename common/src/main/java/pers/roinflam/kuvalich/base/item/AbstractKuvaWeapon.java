package pers.roinflam.kuvalich.base.item;

import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;
import pers.roinflam.kuvalich.utils.KuvaAttrs;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nonnull;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * 赤毒武器基类
 * Kuva Weapon Base Class
 */
public abstract class AbstractKuvaWeapon extends SwordItem {

    // 1.20.1使用Tier代替ToolMaterial
    // 1.20.1 uses Tier instead of ToolMaterial
    public static final Tier KUVA = new KuvaTier(
            3,                              // 采集等级 / Harvest level
            23333,                          // 耐久度 / Durability
            100.0f,                         // 挖掘速度 / Mining speed
            23.33f,                         // 攻击伤害加成 / Attack damage bonus
            50                              // 附魔能力 / Enchantability
    );

    /** 蓄满提示（客户端光环和提示音）；默认什么都不做，客户端启动完成后换成真演出 */
    public static Consumer<LivingEntity> CHARGE_READY_FX = entity -> {
    };

    public AbstractKuvaWeapon(@Nonnull Item.Properties properties) {
        super(KUVA, properties.rarity(Rarity.EPIC));  // 攻击伤害和速度由 KuvaWeaponAttributes 按物品现算
    }

    public abstract ItemStack getBaseAttribute(ItemStack itemStack);

    /**
     * 主手时要加的修饰符，只给 {@link KuvaWeaponAttributes#compute} 调。攻击伤害、攻速用原版的那两个 id，
     * 提示框才会把它们和玩家基础值合成绿字；其余的 id 固定，来回切手不会叠。
     */
    protected void addWeaponModifiers(ItemStack stack, BiConsumer<Holder<Attribute>, AttributeModifier> out) {
        out.accept(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(BASE_ATTACK_DAMAGE_ID, getAttackDamageAmount(stack), getAttackDamageOperation()));
        out.accept(Attributes.ATTACK_SPEED,
                new AttributeModifier(BASE_ATTACK_SPEED_ID, getAttackSpeedAmount(stack), getAttackSpeedOperation()));

        if (getMovementSpeedAmount(stack) != 0) {
            out.accept(Attributes.MOVEMENT_SPEED,
                    KuvaAttrs.modifier("weapon_movement_speed", getMovementSpeedAmount(stack), getMovementSpeedOperation()));
        }
        if (getKnockbackResistanceAmount(stack) != 0) {
            out.accept(Attributes.KNOCKBACK_RESISTANCE,
                    KuvaAttrs.modifier("weapon_knockback_resistance", getKnockbackResistanceAmount(stack), getKnockbackResistanceOperation()));
        }
        if (getMaxHealthAmount(stack) != 0) {
            out.accept(Attributes.MAX_HEALTH,
                    KuvaAttrs.modifier("weapon_max_health", getMaxHealthAmount(stack), getMaxHealthOperation()));
        }
    }

    // ========== 抽象方法（子类实现）/ Abstract methods (implemented by subclass) ==========

    public abstract double getAttackDamageAmount(ItemStack itemStack);

    public AttributeModifier.Operation getAttackDamageOperation() {
        return AttributeModifier.Operation.ADD_VALUE;
    }

    public abstract double getAttackSpeedAmount(ItemStack itemStack);

    public AttributeModifier.Operation getAttackSpeedOperation() {
        return AttributeModifier.Operation.ADD_VALUE;
    }

    public double getMovementSpeedAmount(ItemStack itemStack) {
        return 0;
    }

    public AttributeModifier.Operation getMovementSpeedOperation() {
        return AttributeModifier.Operation.ADD_VALUE;
    }

    public double getKnockbackResistanceAmount(ItemStack itemStack) {
        return 0;
    }

    public AttributeModifier.Operation getKnockbackResistanceOperation() {
        return AttributeModifier.Operation.ADD_VALUE;
    }

    public double getMaxHealthAmount(ItemStack itemStack) {
        return 0;
    }

    public AttributeModifier.Operation getMaxHealthOperation() {
        return AttributeModifier.Operation.ADD_VALUE;
    }

    /**
     * 统一设置武器基础属性
     * Set base weapon attributes uniformly
     */
    protected ItemStack setBaseWeaponAttribute(ItemStack itemStack,
                                               double damage,
                                               double critProb,
                                               double critMult,
                                               double triggerChance) {
        KuvaItemData.updateSub(itemStack, Reference.MOD_ID + "_weaponModules", weaponModule -> {
            weaponModule.putDouble("damage", damage);
            weaponModule.putDouble("criticalStrikeProbability", critProb);
            weaponModule.putDouble("criticalStrikeMultiplier", critMult);
            weaponModule.putDouble("triggerChance", triggerChance);
        });
        return itemStack;
    }

    // 原来是 ForgeTier，数值照抄；修复材料为空也和那时一样
    private record KuvaTier(int level, int uses, float speed, float attackDamageBonus,
                            int enchantmentValue) implements Tier {

        @Override
        public int getUses() {
            return uses;
        }

        @Override
        public float getSpeed() {
            return speed;
        }

        @Override
        public float getAttackDamageBonus() {
            return attackDamageBonus;
        }

        // 原来的采集等级 3 就是钻石级
        @Override
        public @NotNull TagKey<Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
        }

        @Override
        public int getEnchantmentValue() {
            return enchantmentValue;
        }

        @Override
        public @NotNull Ingredient getRepairIngredient() {
            return Ingredient.EMPTY;
        }
    }
}
