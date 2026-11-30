package pers.roinflam.kuvalich.base.item;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.world.item.*;
import net.minecraft.item.crafting.Ingredient;
import javax.annotation.Nonnull;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.UUID;
import java.util.function.Consumer;
import com.github.bsideup.jabel.Desugar;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemElytra;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemShield;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import pers.roinflam.kuvalich.mc112.attr.Operation;

/**
 * 赤毒武器基类
 * Kuva Weapon Base Class
 */
public abstract class AbstractKuvaWeapon extends ItemSword {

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
    public static Consumer<EntityLivingBase> CHARGE_READY_FX = entity -> {
    };

    // UUID常量 / UUID constants
    public static UUID MOVEMENT_SPEED = UUID.fromString("ea068571-91fe-da31-18c4-ca86c557bb58");
    public static UUID KNOCKBACK_RESISTANCE = UUID.fromString("d9bb87cf-b828-2154-215b-e8ca2b21d875");
    public static UUID MAX_HEALTH = UUID.fromString("157634e9-f993-110e-8705-dab08f43c437");
    public static UUID REACH_DISTANCE = UUID.fromString("e4e74f53-41a0-f8ae-41e8-8de5cfd7f2ed");

    public AbstractKuvaWeapon(@Nonnull Item.Properties properties) {
        super(KUVA, 0, 0, properties);  // 攻击伤害和速度由getAttributeModifiers控制
    }

    public abstract ItemStack getBaseAttribute(ItemStack itemStack);

    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.EPIC;
    }

    /**
     * 获取属性修饰符（1.20.1新API）
     * Get attribute modifiers (1.20.1 new API)
     * <p>
     * 这是 Forge 加在 Item 上的方法，故意不写 @Override：同名同描述符，Forge 上照样是覆写，别的加载器上由平台那边转调。
     * </p>
     */
    public @Nonnull Multimap<IAttribute, AttributeModifier> getAttributeModifiers(
            @Nonnull EntityEquipmentSlot slot,
            @Nonnull ItemStack stack) {

        Multimap<IAttribute, AttributeModifier> multimap = HashMultimap.create();

        if (slot == EntityEquipmentSlot.MAINHAND) {
            // 攻击伤害 / Attack damage
            multimap.put(
                    SharedMonsterAttributes.ATTACK_DAMAGE,
                    new AttributeModifier(
                            BASE_ATTACK_DAMAGE_UUID,
                            Reference.MOD_ID + ":" + "attack_damage",
                            getAttackDamageAmount(stack),
                            getAttackDamageOperation()
                    )
            );

            // 攻击速度 / Attack speed
            multimap.put(
                    SharedMonsterAttributes.ATTACK_SPEED,
                    new AttributeModifier(
                            BASE_ATTACK_SPEED_UUID,
                            Reference.MOD_ID + ":" + "attack_speed",
                            getAttackSpeedAmount(stack),
                            getAttackSpeedOperation()
                    )
            );

            // 移动速度 / Movement speed
            if (getMovementSpeedAmount(stack) != 0) {
                multimap.put(
                        SharedMonsterAttributes.MOVEMENT_SPEED,
                        new AttributeModifier(
                                MOVEMENT_SPEED,
                                Reference.MOD_ID + ":" + "movement_speed",
                                getMovementSpeedAmount(stack),
                                getMovementSpeedOperation()
                        )
                );
            }

            // 击退抗性 / Knockback resistance
            if (getKnockbackResistanceAmount(stack) != 0) {
                multimap.put(
                        SharedMonsterAttributes.KNOCKBACK_RESISTANCE,
                        new AttributeModifier(
                                KNOCKBACK_RESISTANCE,
                                Reference.MOD_ID + ":" + "knockback_resistance",
                                getKnockbackResistanceAmount(stack),
                                getKnockbackResistanceOperation()
                        )
                );
            }

            // 最大生命值 / Max health
            if (getMaxHealthAmount(stack) != 0) {
                multimap.put(
                        SharedMonsterAttributes.MAX_HEALTH,
                        new AttributeModifier(
                                MAX_HEALTH,
                                Reference.MOD_ID + ":" + "max_health",
                                getMaxHealthAmount(stack),
                                getMaxHealthOperation()
                        )
                );
            }
        }

        return multimap;
    }

    // ========== 抽象方法（子类实现）/ Abstract methods (implemented by subclass) ==========

    public abstract double getAttackDamageAmount(ItemStack itemStack);

    public Operation getAttackDamageOperation() {
        return Operation.ADDITION;
    }

    public abstract double getAttackSpeedAmount(ItemStack itemStack);

    public Operation getAttackSpeedOperation() {
        return Operation.ADDITION;
    }

    public double getMovementSpeedAmount(ItemStack itemStack) {
        return 0;
    }

    public Operation getMovementSpeedOperation() {
        return Operation.ADDITION;
    }

    public double getKnockbackResistanceAmount(ItemStack itemStack) {
        return 0;
    }

    public Operation getKnockbackResistanceOperation() {
        return Operation.ADDITION;
    }

    public double getMaxHealthAmount(ItemStack itemStack) {
        return 0;
    }

    public Operation getMaxHealthOperation() {
        return Operation.ADDITION;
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

    // 原来是 ForgeTier，数值照抄；修复材料为空、挖掘标签为 null 也和那时一样
    private @Desugar record KuvaTier(int level, int uses, float speed, float attackDamageBonus,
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

        @Override
        public int getLevel() {
            return level;
        }

        @Override
        public int getEnchantmentValue() {
            return enchantmentValue;
        }

        @Override
        public @Nonnull Ingredient getRepairIngredient() {
            return Ingredient.EMPTY;
        }
    }
}
