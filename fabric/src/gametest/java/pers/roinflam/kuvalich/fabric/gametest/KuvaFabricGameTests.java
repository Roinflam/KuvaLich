package pers.roinflam.kuvalich.fabric.gametest;

import net.fabricmc.api.ModInitializer;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import pers.roinflam.kuvalich.gametest.KuvaTestKit;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * 把 common 里两端共用的 GameTest 登记进原版的测试表，命名照 Forge 的 @GameTestHolder("kuvalich") + @PrefixGameTestTemplate(false)：
 * 模板 {@code empty} 落到 {@code kuvalich:empty}。
 *
 * <p>不走 Fabric API 的 fabric-gametest 入口：它要求测试类有公开的无参构造（这些类都是私有构造 + 静态方法），
 * 模板名不带命名空间时按 {@code minecraft:} 找，@AfterBatch 也走原版的反射实例化。
 * 它的 mixin 接管了原版的 turnMethodIntoTestFunction，所以这里直接造 TestFunction 往表里放，不调 GameTestRegistry.register。</p>
 */
public final class KuvaFabricGameTests implements ModInitializer {

    private static final String PACKAGE = "pers/roinflam/kuvalich/gametest";

    @Override
    public void onInitialize() {
        FabricTestReport.install();
        Collection<TestFunction> functions = staticField("TEST_FUNCTIONS");
        Set<String> classNames = staticField("TEST_CLASS_NAMES");
        Map<String, Consumer<ServerLevel>> before = staticField("BEFORE_BATCH_FUNCTIONS");
        Map<String, Consumer<ServerLevel>> after = staticField("AFTER_BATCH_FUNCTIONS");

        for (Class<?> testClass : testClasses()) {
            // 和原版 register(Class) 一样按 getDeclaredMethods 的顺序，批内摆放和 Forge 上一致
            for (Method method : testClass.getDeclaredMethods()) {
                if (method.isAnnotationPresent(GameTestGenerator.class)) {
                    throw new IllegalStateException("没接 @GameTestGenerator：" + testClass.getName() + "#" + method.getName());
                }
                GameTest gameTest = method.getAnnotation(GameTest.class);
                if (gameTest != null) {
                    functions.add(toTestFunction(testClass, method, gameTest));
                    classNames.add(testClass.getSimpleName());
                }
                batchFunction(method, BeforeBatch.class, BeforeBatch::batch, before);
                batchFunction(method, AfterBatch.class, AfterBatch::batch, after);
            }
        }
    }

    private static TestFunction toTestFunction(Class<?> testClass, Method method, GameTest gameTest) {
        String suite = testClass.getSimpleName().toLowerCase(Locale.ROOT);
        String testName = suite + "." + method.getName().toLowerCase(Locale.ROOT);
        String template = gameTest.template().isEmpty() ? method.getName().toLowerCase(Locale.ROOT) : gameTest.template();
        String structure = template.contains(":") ? template : Reference.MOD_ID + ":" + template;
        Consumer<GameTestHelper> body = invoker(method);
        return new TestFunction(gameTest.batch(), testName, structure,
                StructureUtils.getRotationForRotationSteps(gameTest.rotationSteps()),
                gameTest.timeoutTicks(), gameTest.setupTicks(), gameTest.required(), gameTest.manualOnly(),
                gameTest.attempts(), gameTest.requiredSuccesses(), gameTest.skyAccess(), body);
    }

    private static <T extends Annotation> void batchFunction(Method method, Class<T> type, Function<T, String> batchOf,
                                                             Map<String, Consumer<ServerLevel>> table) {
        T annotation = method.getAnnotation(type);
        if (annotation == null) {
            return;
        }
        String batch = batchOf.apply(annotation);
        Consumer<ServerLevel> previous = table.putIfAbsent(batch, invoker(method));
        if (previous != null) {
            throw new IllegalStateException("批次 " + batch + " 有不止一个 " + type.getSimpleName() + "：" + method);
        }
    }

    private static <A> Consumer<A> invoker(Method method) {
        method.setAccessible(true);
        return arg -> {
            try {
                Object target = null;
                if (!Modifier.isStatic(method.getModifiers())) {
                    var ctor = method.getDeclaringClass().getDeclaredConstructor();
                    ctor.setAccessible(true);
                    target = ctor.newInstance();
                }
                method.invoke(target, arg);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw new RuntimeException(e.getCause());
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        };
    }

    private static List<Class<?>> testClasses() {
        Path root;
        try {
            root = Path.of(KuvaTestKit.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (Exception e) {
            throw new IllegalStateException("找不到测试类所在目录", e);
        }
        Path dir = root.resolve(PACKAGE);
        if (!Files.isDirectory(dir)) {
            throw new IllegalStateException("测试类不在目录里（只支持开发环境）：" + root);
        }
        List<Class<?>> classes = new ArrayList<>();
        ClassLoader loader = KuvaTestKit.class.getClassLoader();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.sorted().toList()) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".class") || name.contains("$")) {
                    continue;
                }
                String className = PACKAGE.replace('/', '.') + "." + name.substring(0, name.length() - ".class".length());
                classes.add(Class.forName(className, false, loader));
            }
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException("扫测试类失败", e);
        }
        return classes;
    }

    @SuppressWarnings("unchecked")
    private static <T> T staticField(String name) {
        try {
            Field field = GameTestRegistry.class.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("GameTestRegistry." + name, e);
        }
    }
}
