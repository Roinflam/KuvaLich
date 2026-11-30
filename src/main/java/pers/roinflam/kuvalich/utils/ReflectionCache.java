package pers.roinflam.kuvalich.utils;

import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.mixin.LivingEntityAccessor;

import javax.annotation.Nonnull;

/**
 * {@code LivingEntity} 私有成员的读写入口（原来是缓存反射对象，现在经 {@link LivingEntityAccessor}）
 */
public class ReflectionCache {

    /**
     * 设置实体的跳跃延迟
     */
    public static void setJumpTicks(@Nonnull EntityLivingBase livingEntity, int ticks) {
        ((LivingEntityAccessor) livingEntity).kuvalich$setNoJumpDelay(ticks);
    }

    /**
     * 减少物品使用剩余时间
     */
    public static boolean reduceUseItemRemaining(@Nonnull EntityLivingBase livingEntity, int ticksToReduce) {
        LivingEntityAccessor accessor = (LivingEntityAccessor) livingEntity;
        accessor.kuvalich$setUseItemRemaining(Math.max(0, accessor.kuvalich$getUseItemRemaining() - ticksToReduce));
        return true;
    }

    /**
     * 调用 updatingUsingItem 方法
     */
    public static boolean invokeUpdatingUsingItem(@Nonnull EntityLivingBase livingEntity) {
        // 反射调用时方法里抛的异常是接住只记日志的，这里照旧
        try {
            ((LivingEntityAccessor) livingEntity).kuvalich$updatingUsingItem();
            return true;
        } catch (Exception e) {
            LogUtil.error("调用 updatingUsingItem 失败: " + livingEntity.getName().getString(), e);
        }
        return false;
    }
}
