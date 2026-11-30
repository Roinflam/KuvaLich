package pers.roinflam.kuvalich.base.item;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.NonNullList;
import pers.roinflam.kuvalich.mc112.registry.CreativeModeTab;
import net.minecraftforge.common.util.EnumHelper;
import pers.roinflam.kuvalich.mc112.attr.Operation;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;
import pers.roinflam.kuvalich.utils.KuvaItemData;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nonnull;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 赤毒武器基类
 * Kuva Weapon Base Class
 */
public abstract class AbstractKuvaWeapon extends ItemSword {

    // 1.20.1 是 Tier，1.12.2 用 ToolMaterial；名字和数值照 2.0.0 那份，修复材料为空
    public static final Item.ToolMaterial KUVA = EnumHelper.addToolMaterial(
            "kuva",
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

    public AbstractKuvaWeapon() {
        super(KUVA);  // 攻击伤害和速度由getAttributeModifiers控制
    }

    public abstract ItemStack getBaseAttribute(ItemStack itemStack);

    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public @Nonnull String getItemStackDisplayName(@Nonnull ItemStack stack) {
        return TextLanguage.getOrDefault(getUnlocalizedName(stack)).trim();
    }

    // 1.12.2：搜索页和 JEI 逐个物品要子物品，不经过本模组那一页的生成器；从生成器里挑出自己的，两边列的才一样
    @Override
    public void getSubItems(@Nonnull CreativeTabs tab, @Nonnull NonNullList<ItemStack> items) {
        if (!(getCreativeTab() instanceof CreativeModeTab)) {
            super.getSubItems(tab, items);
            return;
        }
        if (!isInCreativeTab(tab)) {
            return;
        }
        NonNullList<ItemStack> all = NonNullList.create();
        // 1.12.2：CreativeTabs 上的这个方法只在客户端有，经自己的子类调才不会在专用服上找不到
        ((CreativeModeTab) getCreativeTab()).displayAllRelevantItems(all);
        for (ItemStack stack : all) {
            if (stack.getItem() == this) {
                items.add(stack);
            }
        }
    }

    /**
     * 获取属性修饰符（1.20.1新API）
     * Get attribute modifiers (1.20.1 new API)
     * <p>
     * 这是 Forge 加在 Item 上的方法，故意不写 @Override：同名同描述符，Forge 上照样是覆写，别的加载器上由平台那边转调。
     * </p>
     */
    public @Nonnull Multimap<String, AttributeModifier> getAttributeModifiers(
            @Nonnull EntityEquipmentSlot slot,
            @Nonnull ItemStack stack) {

        Multimap<String, AttributeModifier> multimap = HashMultimap.create();

        if (slot == EntityEquipmentSlot.MAINHAND) {
            // 攻击伤害 / Attack damage
            multimap.put(
                    SharedMonsterAttributes.ATTACK_DAMAGE.getName(),
                    new AttributeModifier(
                            ATTACK_DAMAGE_MODIFIER,
                            Reference.MOD_ID + ":" + "attack_damage",
                            getAttackDamageAmount(stack),
                            getAttackDamageOperation().id()
                    )
            );

            // 攻击速度 / Attack speed
            multimap.put(
                    SharedMonsterAttributes.ATTACK_SPEED.getName(),
                    new AttributeModifier(
                            ATTACK_SPEED_MODIFIER,
                            Reference.MOD_ID + ":" + "attack_speed",
                            getAttackSpeedAmount(stack),
                            getAttackSpeedOperation().id()
                    )
            );

            // 移动速度 / Movement speed
            if (getMovementSpeedAmount(stack) != 0) {
                multimap.put(
                        SharedMonsterAttributes.MOVEMENT_SPEED.getName(),
                        new AttributeModifier(
                                MOVEMENT_SPEED,
                                Reference.MOD_ID + ":" + "movement_speed",
                                getMovementSpeedAmount(stack),
                                getMovementSpeedOperation().id()
                        )
                );
            }

            // 击退抗性 / Knockback resistance
            if (getKnockbackResistanceAmount(stack) != 0) {
                multimap.put(
                        SharedMonsterAttributes.KNOCKBACK_RESISTANCE.getName(),
                        new AttributeModifier(
                                KNOCKBACK_RESISTANCE,
                                Reference.MOD_ID + ":" + "knockback_resistance",
                                getKnockbackResistanceAmount(stack),
                                getKnockbackResistanceOperation().id()
                        )
                );
            }

            // 最大生命值 / Max health
            if (getMaxHealthAmount(stack) != 0) {
                multimap.put(
                        SharedMonsterAttributes.MAX_HEALTH.getName(),
                        new AttributeModifier(
                                MAX_HEALTH,
                                Reference.MOD_ID + ":" + "max_health",
                                getMaxHealthAmount(stack),
                                getMaxHealthOperation().id()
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
            weaponModule.setDouble("damage", damage);
            weaponModule.setDouble("criticalStrikeProbability", critProb);
            weaponModule.setDouble("criticalStrikeMultiplier", critMult);
            weaponModule.setDouble("triggerChance", triggerChance);
        });
        return itemStack;
    }
}
