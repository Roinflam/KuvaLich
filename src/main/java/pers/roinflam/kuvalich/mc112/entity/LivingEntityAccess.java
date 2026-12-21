package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.mc112.util.Reflect;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

// 1.20.1 用访问器读写的 LivingEntity 私有成员：noJumpDelay、useItemRemaining、lastHurt、updatingUsingItem()
public final class LivingEntityAccess {

    private static final Field JUMP_TICKS = Reflect.field(EntityLivingBase.class, "jumpTicks", "field_70773_bE");
    private static final Field USE_COUNT =
            Reflect.field(EntityLivingBase.class, "activeItemStackUseCount", "field_184628_bn");
    private static final Field LAST_DAMAGE = Reflect.field(EntityLivingBase.class, "lastDamage", "field_110153_bc");
    private static final Method UPDATE_ACTIVE_HAND =
            Reflect.method(EntityLivingBase.class, "updateActiveHand", "func_184608_ct");

    private LivingEntityAccess() {
    }

    public static float getLastHurt(EntityLivingBase entity) {
        Float v = Reflect.get(LAST_DAMAGE, entity);
        return v == null ? 0 : v;
    }

    public static void setNoJumpDelay(EntityLivingBase entity, int ticks) {
        Reflect.set(JUMP_TICKS, entity, ticks);
    }

    public static int getUseItemRemaining(EntityLivingBase entity) {
        Integer v = Reflect.get(USE_COUNT, entity);
        return v == null ? 0 : v;
    }

    public static void setUseItemRemaining(EntityLivingBase entity, int ticks) {
        Reflect.set(USE_COUNT, entity, ticks);
    }

    // 方法里抛的异常原样抛出去（1.20.1 的访问器也是直接调）
    public static void updatingUsingItem(EntityLivingBase entity) {
        try {
            UPDATE_ACTIVE_HAND.invoke(entity);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw new IllegalStateException(cause);
        }
    }
}
