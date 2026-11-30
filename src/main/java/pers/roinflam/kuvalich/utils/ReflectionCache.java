package pers.roinflam.kuvalich.utils;

import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.mc112.entity.LivingEntityAccess;

import javax.annotation.Nonnull;

/**
 * {@code LivingEntity} 私有成员的读写入口（原来是缓存反射对象，现在经 {@link LivingEntityAccess}）
 */
public class ReflectionCache {

    /**
     * 设置实体的跳跃延迟
     */
    public static void setJumpTicks(@Nonnull EntityLivingBase livingEntity, int ticks) {
        LivingEntityAccess.setNoJumpDelay(livingEntity, ticks);
    }

    /**
     * 减少物品使用剩余时间
     */
    public static boolean reduceUseItemRemaining(@Nonnull EntityLivingBase livingEntity, int ticksToReduce) {
        LivingEntityAccess.setUseItemRemaining(livingEntity,
                Math.max(0, LivingEntityAccess.getUseItemRemaining(livingEntity) - ticksToReduce));
        return true;
    }

    /**
     * 调用 updatingUsingItem 方法
     */
    public static boolean invokeUpdatingUsingItem(@Nonnull EntityLivingBase livingEntity) {
        // 反射调用时方法里抛的异常是接住只记日志的，这里照旧
        try {
            LivingEntityAccess.updatingUsingItem(livingEntity);
            return true;
        } catch (Exception e) {
            LogUtil.error("调用 updatingUsingItem 失败: " + livingEntity.getName(), e);
        }
        return false;
    }
}
