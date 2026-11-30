package pers.roinflam.kuvalich.parity;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * 把任意对象转成可以逐字比较的文本。两个版本的同名类各有各的 Class，对象没法直接 equals，转成文本再比。
 * 浮点数写成 Float.toString / Double.toString（能区分 -0.0、NaN，也不会丢最后一位）；
 * 自己包里的对象按字段（含父类）逐个展开，枚举写成「类名.常量名」，集合和数组逐项展开，Map 按键的文本排序。
 */
public final class Dump {

    private static final int MAX_DEPTH = 6;

    private Dump() {
    }

    public static String of(Object o) {
        StringBuilder sb = new StringBuilder();
        write(sb, o, 0, new IdentityHashMap<>());
        return sb.toString();
    }

    private static void write(StringBuilder sb, Object o, int depth, IdentityHashMap<Object, Boolean> seen) {
        if (o == null) {
            sb.append("null");
            return;
        }
        Class<?> c = o.getClass();
        if (o instanceof String) {
            sb.append('"').append(o).append('"');
        } else if (o instanceof Character) {
            sb.append('\'').append(o).append('\'');
        } else if (o instanceof Number || o instanceof Boolean) {
            sb.append(c.getSimpleName().charAt(0)).append(':').append(o);
        } else if (o instanceof Enum) {
            sb.append(((Enum<?>) o).getDeclaringClass().getName()).append('.').append(((Enum<?>) o).name());
        } else if (o instanceof Class) {
            sb.append("class ").append(((Class<?>) o).getName());
        } else if (c.isArray()) {
            sb.append('[');
            int n = Array.getLength(o);
            for (int i = 0; i < n; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                write(sb, Array.get(o, i), depth + 1, seen);
            }
            sb.append(']');
        } else if (depth >= MAX_DEPTH) {
            sb.append("<深度超限 ").append(c.getName()).append('>');
        } else if (o instanceof Optional) {
            sb.append("Optional");
            Optional<?> op = (Optional<?>) o;
            if (op.isPresent()) {
                sb.append('(');
                write(sb, op.get(), depth + 1, seen);
                sb.append(')');
            } else {
                sb.append(".empty");
            }
        } else if (o instanceof Collection) {
            sb.append(o instanceof java.util.Set && !(o instanceof java.util.LinkedHashSet || o instanceof java.util.SortedSet)
                    ? "set" : "list").append('[');
            List<String> parts = new ArrayList<>();
            for (Object e : (Collection<?>) o) {
                StringBuilder p = new StringBuilder();
                write(p, e, depth + 1, seen);
                parts.add(p.toString());
            }
            if (o instanceof java.util.Set && !(o instanceof java.util.LinkedHashSet || o instanceof java.util.SortedSet)) {
                java.util.Collections.sort(parts);
            }
            sb.append(String.join(", ", parts)).append(']');
        } else if (o instanceof Map) {
            TreeMap<String, String> sorted = new TreeMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                StringBuilder k = new StringBuilder();
                StringBuilder v = new StringBuilder();
                write(k, e.getKey(), depth + 1, seen);
                write(v, e.getValue(), depth + 1, seen);
                sorted.put(k.toString(), v.toString());
            }
            sb.append("map{");
            boolean first = true;
            for (Map.Entry<String, String> e : sorted.entrySet()) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                sb.append(e.getKey()).append(" -> ").append(e.getValue());
            }
            sb.append('}');
        } else if (c.getName().startsWith("java.") || c.getName().startsWith("javax.")) {
            String s = String.valueOf(o);
            sb.append(s.contains("@") ? c.getName() : s);
        } else if (c.isSynthetic() || c.getName().contains("$$Lambda")) {
            sb.append("<lambda>");
        } else if (seen.put(o, Boolean.TRUE) != null) {
            sb.append("<循环 ").append(c.getName()).append('>');
        } else {
            sb.append(c.getName()).append('{');
            boolean first = true;
            for (Field f : fieldsOf(c)) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                sb.append(f.getName()).append('=');
                try {
                    f.setAccessible(true);
                    write(sb, f.get(o), depth + 1, seen);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    sb.append("<读不了 ").append(e.getClass().getSimpleName()).append('>');
                }
            }
            sb.append('}');
            seen.remove(o);
        }
    }

    private static List<Field> fieldsOf(Class<?> c) {
        List<Class<?>> chain = new ArrayList<>();
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
            chain.add(0, k);
        }
        List<Field> out = new ArrayList<>();
        for (Class<?> k : chain) {
            for (Field f : k.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                    out.add(f);
                }
            }
        }
        return out;
    }

    /** 异常按「类名: 消息」写，两边抛的要一样 */
    public static String ofThrown(Throwable t) {
        return "!" + t.getClass().getName() + ": " + t.getMessage();
    }
}
