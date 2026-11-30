package pers.roinflam.kuvalich.platform;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pers.roinflam.kuvalich.scan.ClassFixtures;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Services#load}：用接口自己的类加载器找实现，正好一个才给；在别的线程（上下文类加载器不同）上照样找得到。
 * <p>
 * 接口、实现、{@code META-INF/services} 都放在临时目录里、由单独的类加载器加载，
 * 模拟「接口和实现由模组的类加载器加载、测试线程的上下文类加载器看不见它们」。
 * </p>
 */
class ServicesTest {

    private static final String NO_LOAD = "1.12.2 的 Services 不走 ServiceLoader，没有 load 方法";

    private static <T> T load(Class<T> type) {
        throw new UnsupportedOperationException(NO_LOAD);
    }

    private static URLClassLoader fixtureLoader(Path root, String services) throws Exception {
        ClassFixtures.write(root, ClassFixtures.spec("fx.Svc").asInterface());
        ClassFixtures.write(root, ClassFixtures.spec("fx.SvcImpl").implementing("fx/Svc"));
        ClassFixtures.write(root, ClassFixtures.spec("fx.SvcImpl2").implementing("fx/Svc"));
        if (services != null) {
            ClassFixtures.writeText(root, "META-INF/services/fx.Svc", services);
        }
        // 父加载器为空：测试自己的类加载器看不见这些类
        return new URLClassLoader(new URL[]{root.toUri().toURL()}, null);
    }

    @Test
    @Disabled(NO_LOAD)
    void findsSingleImplementationOnAnyThread(@TempDir Path tmp) throws Exception {
        try (URLClassLoader loader = fixtureLoader(tmp, "fx.SvcImpl\n")) {
            Class<?> svc = loader.loadClass("fx.Svc");
            Object here = load(svc);
            assertEquals("fx.SvcImpl", here.getClass().getName());

            // 另一个线程，上下文类加载器换成什么都看不见的，照样找得到
            Object there = CompletableFuture.supplyAsync(() -> {
                Thread.currentThread().setContextClassLoader(ClassLoader.getSystemClassLoader().getParent());
                return load(svc);
            }).get();
            assertEquals("fx.SvcImpl", there.getClass().getName());
        }
    }

    @Test
    @Disabled(NO_LOAD)
    void noImplementationThrows(@TempDir Path tmp) throws Exception {
        try (URLClassLoader loader = fixtureLoader(tmp, null)) {
            Class<?> svc = loader.loadClass("fx.Svc");
            IllegalStateException e = assertThrows(IllegalStateException.class, () -> load(svc));
            assertTrue(e.getMessage().contains("找不到平台实现"), e.getMessage());
        }
    }

    @Test
    @Disabled(NO_LOAD)
    void twoImplementationsThrow(@TempDir Path tmp) throws Exception {
        try (URLClassLoader loader = fixtureLoader(tmp, "fx.SvcImpl\nfx.SvcImpl2\n")) {
            Class<?> svc = loader.loadClass("fx.Svc");
            IllegalStateException e = assertThrows(IllegalStateException.class, () -> load(svc));
            assertTrue(e.getMessage().contains("不止一个"), e.getMessage());
        }
    }

    @Test
    @Disabled(NO_LOAD)
    void brokenRegistrationThrows(@TempDir Path tmp) throws Exception {
        try (URLClassLoader loader = fixtureLoader(tmp, "fx.Missing\n")) {
            Class<?> svc = loader.loadClass("fx.Svc");
            IllegalStateException e = assertThrows(IllegalStateException.class, () -> load(svc));
            assertTrue(e.getMessage().contains("建不出来"), e.getMessage());
        }
    }

    @Test
    void byNameBuildsInstance() {
        Object o = Services.byName("java.util.ArrayList", java.util.List.class);
        assertEquals(java.util.ArrayList.class, o.getClass());
    }

    @Test
    void byNameMissingClassThrows() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> Services.byName("fx.Missing", Object.class));
        assertTrue(e.getMessage().contains("建不出来"), e.getMessage());
    }
}
