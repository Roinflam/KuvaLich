package pers.roinflam.kuvalich.utils;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import net.minecraft.util.math.AxisAlignedBB;
import pers.roinflam.kuvalich.mc112.util.Reflect;
import pers.roinflam.kuvalich.utils.LogUtil;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * 实体工具类
 * Entity utility class
 *
 * 提供实体查询、属性访问等常用方法
 * Provides common methods for entity queries and attribute access
 */
public class EntityUtil {

    private static final Field FIRE = Reflect.field(Entity.class, "fire", "field_190534_ay");

    /**
     * 获取指定范围内的实体（立方体范围）
     * Get entities within specified range (cubic range)
     *
     * @param clazz 实体类型 / entity class
     * @param entity 中心实体 / center entity
     * @param range 范围（各方向相同）/ range (same for all directions)
     * @return 实体列表 / entity list
     */
    @Nonnull
    public static <T extends Entity> List<T> getNearbyEntities(
            @Nonnull Class<T> clazz,
            @Nonnull Entity entity,
            double range) {
        return getNearbyEntities(clazz, entity, range, range, range, null);
    }

    /**
     * 获取指定范围内的实体（带过滤器）
     * Get entities within specified range (with filter)
     *
     * @param clazz 实体类型 / entity class
     * @param entity 中心实体 / center entity
     * @param range 范围（各方向相同）/ range (same for all directions)
     * @param predicate 过滤器 / filter
     * @return 实体列表 / entity list
     */
    @Nonnull
    public static <T extends Entity> List<T> getNearbyEntities(
            @Nonnull Class<T> clazz,
            @Nonnull Entity entity,
            double range,
            @Nullable Predicate<? super T> predicate) {
        return getNearbyEntities(clazz, entity, range, range, range, predicate);
    }

    /**
     * 获取指定范围内的实体（圆柱体范围）
     * Get entities within specified range (cylindrical range)
     *
     * @param clazz 实体类型 / entity class
     * @param entity 中心实体 / center entity
     * @param width 水平范围 / horizontal range
     * @param height 垂直范围 / vertical range
     * @param predicate 过滤器 / filter
     * @return 实体列表 / entity list
     */
    @Nonnull
    public static <T extends Entity> List<T> getNearbyEntities(
            @Nonnull Class<T> clazz,
            @Nonnull Entity entity,
            double width,
            double height,
            @Nullable Predicate<? super T> predicate) {
        return getNearbyEntities(clazz, entity, width, width, height, predicate);
    }

    /**
     * 获取指定范围内的实体（自定义各方向范围）
     * Get entities within specified range (custom range for each direction)
     *
     * @param clazz 实体类型 / entity class
     * @param entity 中心实体 / center entity
     * @param x X轴范围 / X-axis range
     * @param z Z轴范围 / Z-axis range
     * @param y Y轴范围 / Y-axis range
     * @param predicate 过滤器 / filter
     * @return 实体列表 / entity list
     */
    @Nonnull
    public static <T extends Entity> List<T> getNearbyEntities(
            @Nonnull Class<T> clazz,
            @Nonnull Entity entity,
            double x,
            double z,
            double y,
            @Nullable Predicate<? super T> predicate) {
        // 1.12.2 的 getPosition() 把 y 加了 0.5，new BlockPos(entity) 才和 1.20.1 的 blockPosition() 一样直接取整
        return getNearbyEntities(clazz, entity.world, new BlockPos(entity), x, z, y, predicate);
    }

    /**
     * 获取指定范围内的实体（基于世界和坐标）
     * Get entities within specified range (based on level and position)
     *
     * @param clazz 实体类型 / entity class
     * @param level 世界 / level
     * @param blockPos 中心坐标 / center position
     * @param x X轴范围 / X-axis range
     * @param z Z轴范围 / Z-axis range
     * @param y Y轴范围 / Y-axis range
     * @param predicate 过滤器 / filter
     * @return 实体列表 / entity list
     */
    @Nonnull
    public static <T extends Entity> List<T> getNearbyEntities(
            @Nonnull Class<T> clazz,
            @Nonnull World level,
            @Nonnull BlockPos blockPos,
            double x,
            double z,
            double y,
            @Nullable Predicate<? super T> predicate) {
        if (level.isRemote) {
            return Collections.emptyList();
        }

        AxisAlignedBB aabb = new AxisAlignedBB(
                blockPos.getX() - x, blockPos.getY() - y, blockPos.getZ() - z,
                blockPos.getX() + x, blockPos.getY() + y, blockPos.getZ() + z
        );

        // 1.20.1使用getEntitiesOfClass方法
        return level.getEntitiesWithinAABB(clazz, aabb, predicate == null ? null : predicate::test);
    }

    /**
     * 获取实体的燃烧时间
     * Get entity's remaining fire ticks
     *
     * 使用缓存的反射字段，避免重复查找
     * Uses cached reflection field to avoid repeated lookups
     *
     * @param entity 实体 / entity
     * @return 燃烧时间（tick），-999表示获取失败 / fire ticks, -999 if failed
     */
    public static int getFire(@Nonnull Entity entity) {
        try {
            Integer fire = Reflect.get(FIRE, entity);
            return fire == null ? -999 : fire;
        } catch (Exception e) {
            LogUtil.error("无法获取Entity燃烧时间", e);
            return -999;
        }
    }
}