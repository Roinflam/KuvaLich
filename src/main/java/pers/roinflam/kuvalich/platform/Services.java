package pers.roinflam.kuvalich.platform;

import pers.roinflam.kuvalich.forge.platform.ForgeAttributes;
import pers.roinflam.kuvalich.forge.platform.ForgeEntityData;
import pers.roinflam.kuvalich.forge.platform.ForgePlatform;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformMenus;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformNetwork;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformRegistry;
import pers.roinflam.kuvalich.forge.platform.ForgeTestPlatform;

import java.util.function.Supplier;

/**
 * 平台实现的取用点。
 * 1.12.2：不走 ServiceLoader，直接建 forge 壳里的实现；客户端那份按类名取，专用服的构建里没有这个类。
 */
public final class Services {

    private static final String CLIENT_IMPL = "pers.roinflam.kuvalich.forge.platform.ForgeClientPlatform";

    private static final Lazy<Platform> PLATFORM = new Lazy<>(ForgePlatform::new);
    private static final Lazy<PlatformRegistry> REGISTRY = new Lazy<>(ForgePlatformRegistry::new);
    private static final Lazy<PlatformNetwork> NETWORK = new Lazy<>(ForgePlatformNetwork::new);
    private static final Lazy<PlatformMenus> MENUS = new Lazy<>(ForgePlatformMenus::new);
    private static final Lazy<PlatformEntityData> ENTITY_DATA = new Lazy<>(ForgeEntityData::new);
    private static final Lazy<PlatformAttributes> ATTRIBUTES = new Lazy<>(ForgeAttributes::new);
    private static final Lazy<TestPlatform> TESTING = new Lazy<>(ForgeTestPlatform::new);

    private Services() {
    }

    public static Platform platform() {
        return PLATFORM.get();
    }

    public static PlatformRegistry registry() {
        return REGISTRY.get();
    }

    public static PlatformNetwork network() {
        return NETWORK.get();
    }

    public static PlatformMenus menus() {
        return MENUS.get();
    }

    public static PlatformEntityData entityData() {
        return ENTITY_DATA.get();
    }

    public static PlatformAttributes attributes() {
        return ATTRIBUTES.get();
    }

    public static TestPlatform testing() {
        return TESTING.get();
    }

    public static ClientPlatform client() {
        if (!platform().isClient()) {
            throw new IllegalStateException("专用服上不能取客户端平台实现：调用方是只该在客户端运行的代码");
        }
        return ClientHolder.CLIENT.get();
    }

    // 单放一个类：Services 初始化时不碰 ClientPlatform，专用服上永远不加载它
    private static final class ClientHolder {
        static final Lazy<ClientPlatform> CLIENT = new Lazy<>(() -> byName(CLIENT_IMPL, ClientPlatform.class));
    }

    static <T> T byName(String className, Class<T> type) {
        try {
            Class<?> c = Class.forName(className, true, Services.class.getClassLoader());
            return type.cast(c.getDeclaredConstructor().newInstance());
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new IllegalStateException("平台实现建不出来：" + className, e);
        }
    }

    static final class Lazy<T> {
        private final Supplier<? extends T> factory;
        private volatile T value;

        Lazy(Supplier<? extends T> factory) {
            this.factory = factory;
        }

        T get() {
            T v = value;
            if (v == null) {
                synchronized (this) {
                    v = value;
                    if (v == null) {
                        value = v = factory.get();
                    }
                }
            }
            return v;
        }
    }
}
