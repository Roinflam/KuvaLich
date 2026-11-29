package pers.roinflam.kuvalich.module.weapon;

import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/**
 * 克制、元素加成按的生物种类，对应 1.20.1 的 {@code MobType} 五个值。1.21.1 没有 MobType 了，改按实体类型标签判。
 * 一个实体可能同时在几个标签里，按亡灵、节肢、灾厄村民、水生的顺序取第一个，都不在就是 {@link #UNDEFINED}。
 */
public enum MobKind {
    UNDEFINED,
    UNDEAD,
    ARTHROPOD,
    ILLAGER,
    WATER;

    public static MobKind of(LivingEntity entity) {
        EntityType<?> type = entity.getType();
        if (type.is(EntityTypeTags.UNDEAD)) {
            return UNDEAD;
        }
        if (type.is(EntityTypeTags.ARTHROPOD)) {
            return ARTHROPOD;
        }
        if (type.is(EntityTypeTags.ILLAGER)) {
            return ILLAGER;
        }
        if (type.is(EntityTypeTags.AQUATIC)) {
            return WATER;
        }
        return UNDEFINED;
    }
}
