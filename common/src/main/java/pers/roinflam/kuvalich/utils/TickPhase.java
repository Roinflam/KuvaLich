package pers.roinflam.kuvalich.utils;

import javax.annotation.Nullable;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * 有的服务端核心会让几个维度的 tick 同时在不同线程上跑，这里问一句现在是不是在那一段里。
 * 原版、Forge 和不并行的核心上恒为 false。
 */
public final class TickPhase {

    private static final MethodHandle PARALLEL = find();

    private TickPhase() {
    }

    public static boolean parallel() {
        if (PARALLEL == null) {
            return false;
        }
        try {
            return (boolean) PARALLEL.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    @Nullable
    private static MethodHandle find() {
        try {
            Class<?> owner = Class.forName("com.mohistmc.tenet.parallel.TickOwner", false, TickPhase.class.getClassLoader());
            return MethodHandles.publicLookup().findStatic(owner, "isParallelPhase", MethodType.methodType(boolean.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
