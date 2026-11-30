package pers.roinflam.kuvalich.mc112.util;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

// 开发环境里原版成员是 MCP 名，打出来的 jar 里是 SRG 名，两个都给，哪个找得到用哪个。
// 只查声明类本身、不查父类；结果由调用方缓存成静态字段。Forge 和本模组的类不混淆，两个名字传一样的。
public final class Reflect {

    private Reflect() {
    }

    @Nonnull
    public static Field field(@Nonnull Class<?> owner, @Nonnull String mcpName, @Nonnull String srgName) {
        Field f = fieldOrNull(owner, mcpName, srgName);
        if (f == null) {
            throw new IllegalStateException("找不到字段 " + owner.getName() + "." + mcpName + " / " + srgName);
        }
        return f;
    }

    @Nullable
    public static Field fieldOrNull(@Nonnull Class<?> owner, @Nonnull String mcpName, @Nonnull String srgName) {
        for (String name : new String[]{mcpName, srgName}) {
            try {
                Field f = owner.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            } catch (SecurityException e) {
                return null;
            }
        }
        return null;
    }

    @Nonnull
    public static Method method(@Nonnull Class<?> owner, @Nonnull String mcpName, @Nonnull String srgName,
                                @Nonnull Class<?>... params) {
        Method m = methodOrNull(owner, mcpName, srgName, params);
        if (m == null) {
            throw new IllegalStateException("找不到方法 " + owner.getName() + "." + mcpName + " / " + srgName);
        }
        return m;
    }

    @Nullable
    public static Method methodOrNull(@Nonnull Class<?> owner, @Nonnull String mcpName, @Nonnull String srgName,
                                      @Nonnull Class<?>... params) {
        for (String name : new String[]{mcpName, srgName}) {
            try {
                Method m = owner.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            } catch (SecurityException e) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    public static Class<?> classOrNull(@Nonnull String name) {
        try {
            return Class.forName(name, false, Reflect.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> T get(@Nonnull Field field, @Nullable Object target) {
        try {
            return (T) field.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void set(@Nonnull Field field, @Nullable Object target, @Nullable Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
