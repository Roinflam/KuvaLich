package pers.roinflam.kuvalich.utils;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.item.ItemStack;
import javax.annotation.Nullable;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 属性工具类
 * Attributes utility class
 */
public class AttributesUtil {

    /**
     * 获取伤害值（减去基础值1）
     * Get damage value (subtract base value 1)
     */
    public static double getDamage(double damage) {
        return damage - 1;
    }

    /**
     * 获取攻击速度（减去基础值4）
     * Get attack speed (subtract base value 4)
     */
    public static double getDamageSpeed(double damageSpeed) {
        return damageSpeed - 4;
    }

}