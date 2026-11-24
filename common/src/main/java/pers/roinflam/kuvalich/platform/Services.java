package pers.roinflam.kuvalich.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;

/**
 * 取平台实现的唯一入口。
 * <p>
 * 用 {@link ServiceLoader} 加接口自己的类加载器找：Forge 1.20.1（{@code TransformingClassLoader}）和
 * Fabric（{@code KnotClassLoader}）上接口和实现都由加载模组的那个类加载器载入，用它一定找得到；
 * 线程上下文类加载器在服务端线程、渲染线程、工作线程上各不一样，不用它。
 * </p>
 * <p>
 * 每个接口第一次取时建实例并缓存。实现必须正好一个：一个都没有说明平台模块没登记（或打包漏了 {@code META-INF/services}），
 * 多于一个说明两个平台的实现混进了同一个 jar，都直接抛异常，不猜。
 * </p>
 */
public final class Services {

    private static volatile Platform platform;

    private Services() {
    }

    public static Platform platform() {
        Platform p = platform;
        if (p == null) {
            synchronized (Services.class) {
                p = platform;
                if (p == null) {
                    platform = p = load(Platform.class);
                }
            }
        }
        return p;
    }

    /**
     * 新取一次实现，不经缓存。不公开给业务代码：注册器这类有状态的实现，另建一个实例在上面声明的东西不会生效。
     *
     * @throws IllegalStateException 没有实现、多于一个实现，或实现建不出来
     */
    static <T> T load(Class<T> type) {
        List<T> found = new ArrayList<>(1);
        try {
            for (T impl : ServiceLoader.load(type, type.getClassLoader())) {
                found.add(impl);
            }
        } catch (ServiceConfigurationError | LinkageError e) {
            // LinkageError：实现类引用的类在这个进程里不存在（比如客户端实现被拿到专用服上）
            throw new IllegalStateException("平台实现建不出来：" + type.getName(), e);
        }
        if (found.isEmpty()) {
            throw new IllegalStateException("找不到平台实现：" + type.getName()
                    + "（平台模块的 META-INF/services 里没有登记）");
        }
        if (found.size() > 1) {
            List<String> names = new ArrayList<>(found.size());
            for (T impl : found) {
                names.add(impl.getClass().getName());
            }
            throw new IllegalStateException("平台实现不止一个：" + type.getName() + " -> " + names);
        }
        return found.get(0);
    }
}
