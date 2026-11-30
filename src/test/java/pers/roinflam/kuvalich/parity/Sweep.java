package pers.roinflam.kuvalich.parity;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 对一个纯 Java 类把能调的都调一遍，结果写成文本，两个版本各出一份再比：
 * <ul>
 *   <li>公开常量和枚举常量的字段；</li>
 *   <li>公开静态方法：参数只认基本类型、字符串、几种数组和枚举，每个参数取一小组样本做笛卡尔积
 *       （超过 {@link #MAX_CALLS} 就按固定步长抽样），返回值和异常都写下来；</li>
 *   <li>公开构造器（参数同上）造出的对象：字段展开，再调一遍无参的公开取值方法。</li>
 * </ul>
 * 参数里有别的类型的方法、构造器整个跳过，两边同样跳。键是「类#方法(参数类型)」，两边的键集合不同也算不一致。
 */
public final class Sweep {

    static final int MAX_CALLS = 1500;
    static final int MAX_OBJECTS = 150;
    private static final Set<String> OBJECT_METHODS = new java.util.HashSet<>(Arrays.asList(
            "hashCode", "toString", "getClass", "wait", "notify", "notifyAll", "clone", "values", "valueOf", "equals"));

    private Sweep() {
    }

    /** 键 → 逐行的结果。skip 里写方法名或「方法名(参数类型)」，命中的整个方法不比 */
    public static Map<String, List<String>> run(Side side, String className, Set<String> skip) {
        Class<?> c = side.load(className);
        Map<String, List<String>> out = new LinkedHashMap<>();
        constants(c, out);
        if (c.isEnum()) {
            for (Object e : c.getEnumConstants()) {
                instance(out, c.getName() + "#enum " + ((Enum<?>) e).name(), e, skip);
            }
        }
        statics(c, out, skip);
        constructors(c, out, skip);
        return out;
    }

    private static void constants(Class<?> c, Map<String, List<String>> out) {
        List<Field> fs = new ArrayList<>(Arrays.asList(c.getDeclaredFields()));
        fs.sort(Comparator.comparing(Field::getName));
        List<String> lines = new ArrayList<>();
        for (Field f : fs) {
            int m = f.getModifiers();
            if (Modifier.isPublic(m) && Modifier.isStatic(m) && Modifier.isFinal(m) && !f.isSynthetic()) {
                try {
                    lines.add(f.getName() + " = " + Dump.of(f.get(null)));
                } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                    lines.add(f.getName() + " = " + Dump.ofThrown(e));
                }
            }
        }
        if (!lines.isEmpty()) {
            out.put(c.getName() + "#constants", lines);
        }
    }

    private static void statics(Class<?> c, Map<String, List<String>> out, Set<String> skip) {
        List<Method> ms = new ArrayList<>(Arrays.asList(c.getDeclaredMethods()));
        ms.sort(Comparator.comparing(Sweep::signature));
        for (Method m : ms) {
            if (!Modifier.isPublic(m.getModifiers()) || !Modifier.isStatic(m.getModifiers()) || m.isSynthetic()
                    || c.isEnum() && (m.getName().equals("values") || m.getName().equals("valueOf"))) {
                continue;
            }
            String key = c.getName() + "#" + signature(m);
            if (skipped(skip, m.getName(), signature(m))) {
                continue;
            }
            List<List<Object>> pools = pools(m.getParameterTypes());
            List<String> lines = new ArrayList<>();
            if (pools == null) {
                lines.add("跳过：参数里有不支持的类型");
            } else {
                for (Object[] args : combos(pools, MAX_CALLS)) {
                    String line = Dump.of(args) + " => ";
                    try {
                        line += Dump.of(m.invoke(null, args));
                    } catch (InvocationTargetException e) {
                        line += Dump.ofThrown(e.getCause());
                    } catch (ReflectiveOperationException | LinkageError e) {
                        line += Dump.ofThrown(e);
                    }
                    lines.add(line);
                }
            }
            out.put(key, lines);
        }
    }

    private static void constructors(Class<?> c, Map<String, List<String>> out, Set<String> skip) {
        if (c.isEnum() || c.isInterface() || Modifier.isAbstract(c.getModifiers())) {
            return;
        }
        List<Constructor<?>> ks = new ArrayList<>(Arrays.asList(c.getConstructors()));
        ks.sort(Comparator.comparing(Constructor::toString));
        for (Constructor<?> k : ks) {
            String sig = "new(" + typeNames(k.getParameterTypes()) + ")";
            if (skipped(skip, "new", sig)) {
                continue;
            }
            List<List<Object>> pools = pools(k.getParameterTypes());
            if (pools == null) {
                out.put(c.getName() + "#" + sig, Collections.singletonList("跳过：参数里有不支持的类型"));
                continue;
            }
            List<String> lines = new ArrayList<>();
            for (Object[] args : combos(pools, MAX_OBJECTS)) {
                Object o;
                try {
                    o = k.newInstance(args);
                } catch (InvocationTargetException e) {
                    lines.add(Dump.of(args) + " => " + Dump.ofThrown(e.getCause()));
                    continue;
                } catch (ReflectiveOperationException | LinkageError e) {
                    lines.add(Dump.of(args) + " => " + Dump.ofThrown(e));
                    continue;
                }
                lines.add(Dump.of(args) + " => " + Dump.of(o));
                StringBuilder getters = new StringBuilder();
                getters(o, getters, skip);
                lines.add("    " + getters);
            }
            out.put(c.getName() + "#" + sig, lines);
        }
    }

    private static void instance(Map<String, List<String>> out, String key, Object o, Set<String> skip) {
        StringBuilder sb = new StringBuilder();
        sb.append(Dump.of(o)).append(' ');
        getters(o, sb, skip);
        out.put(key, Collections.singletonList(sb.toString()));
    }

    /** 无参的公开取值方法（有返回值、不是静态的），按名字排序依次调 */
    private static void getters(Object o, StringBuilder sb, Set<String> skip) {
        List<Method> ms = new ArrayList<>(Arrays.asList(o.getClass().getMethods()));
        ms.sort(Comparator.comparing(Method::getName));
        for (Method m : ms) {
            if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers()) || m.getReturnType() == void.class
                    || OBJECT_METHODS.contains(m.getName()) || m.isSynthetic() || m.isBridge()
                    || m.getDeclaringClass() == Object.class || m.getDeclaringClass() == Enum.class
                    || m.getDeclaringClass().getName().startsWith("java.") || skipped(skip, m.getName(), m.getName() + "()")) {
                continue;
            }
            sb.append(m.getName()).append("()=");
            try {
                sb.append(Dump.of(m.invoke(o)));
            } catch (InvocationTargetException e) {
                sb.append(Dump.ofThrown(e.getCause()));
            } catch (ReflectiveOperationException | LinkageError e) {
                sb.append(Dump.ofThrown(e));
            }
            sb.append("; ");
        }
    }

    private static boolean skipped(Set<String> skip, String name, String signature) {
        return skip.contains(name) || skip.contains(signature);
    }

    static String signature(Method m) {
        return m.getName() + "(" + typeNames(m.getParameterTypes()) + ")";
    }

    private static String typeNames(Class<?>[] types) {
        StringBuilder sb = new StringBuilder();
        for (Class<?> t : types) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(t.getSimpleName());
        }
        return sb.toString();
    }

    // ---- 样本

    private static List<List<Object>> pools(Class<?>[] types) {
        List<List<Object>> pools = new ArrayList<>();
        for (Class<?> t : types) {
            List<Object> p = samples(t);
            if (p == null) {
                return null;
            }
            pools.add(p);
        }
        return pools;
    }

    private static List<Object> samples(Class<?> t) {
        List<Object> s = new ArrayList<>();
        if (t == int.class) {
            for (int v : new int[]{-1, 0, 1, 2, 3, 7, 20, 100, 1000}) {
                s.add(v);
            }
        } else if (t == long.class) {
            for (long v : new long[]{-1L, 0L, 1L, 2L, 100L, 6000L, 1L << 40}) {
                s.add(v);
            }
        } else if (t == float.class) {
            for (float v : new float[]{-1.0F, 0.0F, 0.25F, 0.5F, 1.0F, 1.5F, 3.75F, 100.0F}) {
                s.add(v);
            }
        } else if (t == double.class) {
            for (double v : new double[]{-1.0D, 0.0D, 0.25D, 0.5D, 1.0D, 1.5D, 3.75D, 100.0D}) {
                s.add(v);
            }
        } else if (t == boolean.class) {
            s.add(false);
            s.add(true);
        } else if (t == byte.class) {
            for (byte v : new byte[]{-1, 0, 1, 2}) {
                s.add(v);
            }
        } else if (t == short.class) {
            for (short v : new short[]{-1, 0, 1, 2, 300}) {
                s.add(v);
            }
        } else if (t == char.class) {
            s.add('a');
            s.add('0');
        } else if (t == String.class) {
            Collections.addAll(s, "", "a", "Drokag Tuzz", "minecraft:stone", "-1");
        } else if (t == int[].class) {
            s.add(new int[0]);
            s.add(new int[]{0});
            s.add(new int[]{3, -1, 6});
            s.add(new int[]{1, 2, 3, 4, 5});
        } else if (t == byte[].class) {
            s.add(new byte[0]);
            s.add(new byte[]{1, 2, 0});
        } else if (t == float[].class) {
            s.add(new float[0]);
            s.add(new float[]{0.5F, 2.0F});
        } else if (t == double[].class) {
            s.add(new double[0]);
            s.add(new double[]{0.5D, 2.0D});
        } else if (t == long[].class) {
            s.add(new long[0]);
            s.add(new long[]{1L, 2L});
        } else if (t == String[].class) {
            s.add(new String[0]);
            s.add(new String[]{"a", "b"});
        } else if (t.isEnum()) {
            Collections.addAll(s, t.getEnumConstants());
        } else {
            return null;
        }
        return s;
    }

    /** 笛卡尔积；超过 max 个就按固定步长抽 max 个，两个版本抽到的位置一样 */
    static List<Object[]> combos(List<List<Object>> pools, int max) {
        long total = 1;
        for (List<Object> p : pools) {
            total *= p.size();
            if (total > Integer.MAX_VALUE) {
                total = Integer.MAX_VALUE;
            }
        }
        List<Object[]> out = new ArrayList<>();
        long n = Math.min(total, max);
        for (long k = 0; k < n; k++) {
            long idx = total <= max ? k : k * total / max;
            Object[] args = new Object[pools.size()];
            for (int i = pools.size() - 1; i >= 0; i--) {
                int size = pools.get(i).size();
                args[i] = pools.get(i).get((int) (idx % size));
                idx /= size;
            }
            out.add(args);
        }
        return out;
    }
}
