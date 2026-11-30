package pers.roinflam.kuvalich.parity;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * 一个版本的类加载器，加上按名字调静态方法、造对象、取枚举常量的几个小方法。
 * 两个版本的同名类不是同一个 Class，没法直接互相传参，所以参数只用基本类型、字符串、数组和枚举常量名，
 * 结果一律转成 {@link Dump} 文本再比。
 */
public final class Side {

    public final String label;
    private final ClassLoader loader;

    Side(String label, ClassLoader loader) {
        this.label = label;
        this.loader = loader;
    }

    public Class<?> load(String name) {
        try {
            return Class.forName(name, true, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            throw new IllegalStateException(label + " 加载不了 " + name + "：" + e, e);
        }
    }

    public boolean has(String name) {
        try {
            Class.forName(name, false, loader);
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    public Object enumConstant(String className, String constant) {
        for (Object o : load(className).getEnumConstants()) {
            if (((Enum<?>) o).name().equals(constant)) {
                return o;
            }
        }
        throw new IllegalArgumentException(label + " 的 " + className + " 没有常量 " + constant);
    }

    public Object staticField(String className, String field) {
        try {
            return load(className).getField(field).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(label + " 取不到 " + className + "." + field, e);
        }
    }

    /** 按名字和实参个数、类型找一个公开静态方法调用；实参里的 {@link EnumArg} 换成本版本的枚举常量 */
    public Object call(String className, String method, Object... args) {
        return invoke(load(className), null, method, args);
    }

    public Object callOn(Object target, String method, Object... args) {
        return invoke(target.getClass(), target, method, args);
    }

    public Object make(String className, Object... args) {
        Class<?> c = load(className);
        Object[] real = resolve(args);
        List<Constructor<?>> ctors = new ArrayList<>(Arrays.asList(c.getConstructors()));
        ctors.sort(Comparator.comparing(Constructor::toString));
        for (Constructor<?> k : ctors) {
            if (fits(k.getParameterTypes(), real)) {
                try {
                    return k.newInstance(real);
                } catch (InvocationTargetException e) {
                    throw rethrow(e.getCause());
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalArgumentException(label + " 的 " + className + " 没有合适的公开构造器");
    }

    private Object invoke(Class<?> c, Object target, String name, Object[] args) {
        Object[] real = resolve(args);
        List<Method> ms = new ArrayList<>(Arrays.asList(c.getMethods()));
        ms.sort(Comparator.comparing(Method::toString));
        for (Method m : ms) {
            if (m.getName().equals(name) && (target == null) == Modifier.isStatic(m.getModifiers())
                    && fits(m.getParameterTypes(), real)) {
                try {
                    return m.invoke(target, real);
                } catch (InvocationTargetException e) {
                    throw rethrow(e.getCause());
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalArgumentException(label + " 的 " + c.getName() + " 没有合适的方法 " + name);
    }

    private static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException) {
            return (RuntimeException) t;
        }
        if (t instanceof Error) {
            throw (Error) t;
        }
        return new IllegalStateException(t);
    }

    private Object[] resolve(Object[] args) {
        Object[] out = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            out[i] = args[i] instanceof EnumArg ? enumConstant(((EnumArg) args[i]).type, ((EnumArg) args[i]).name) : args[i];
        }
        return out;
    }

    private static boolean fits(Class<?>[] params, Object[] args) {
        if (params.length != args.length) {
            return false;
        }
        for (int i = 0; i < params.length; i++) {
            Class<?> p = box(params[i]);
            if (args[i] == null ? params[i].isPrimitive() : !p.isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> box(Class<?> c) {
        if (!c.isPrimitive()) {
            return c;
        }
        if (c == int.class) {
            return Integer.class;
        }
        if (c == long.class) {
            return Long.class;
        }
        if (c == float.class) {
            return Float.class;
        }
        if (c == double.class) {
            return Double.class;
        }
        if (c == boolean.class) {
            return Boolean.class;
        }
        if (c == byte.class) {
            return Byte.class;
        }
        if (c == short.class) {
            return Short.class;
        }
        return Character.class;
    }

    ClassLoader loader() {
        return loader;
    }

    @Override
    public String toString() {
        return label;
    }

    /** 实参里写枚举常量用：两个版本各自换成自己的那个 */
    public static final class EnumArg {
        final String type;
        final String name;

        private EnumArg(String type, String name) {
            this.type = type;
            this.name = name;
        }

        public static EnumArg of(String type, String name) {
            return new EnumArg(type, name);
        }
    }
}
