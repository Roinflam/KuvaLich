package pers.roinflam.kuvalich.utils;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import pers.roinflam.kuvalich.platform.Services;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * 给提示框、指南这类只读显示取当前的注册表。存档、读档、网络编码不许用这里：那些路径要显式传玩家或世界的
 * {@code registryAccess()}，集成服上从这里拿到的可能是客户端那份，编码服务端的物品会抛异常、整份玩家档存不上。
 * <p>
 * 先后：在服务器线程上用服务器的；否则用客户端连接的（客户端入口登记）；再否则用服务器的；都没有时只剩内置注册表，
 * 里面没有附魔这类数据包注册表，查出来是空的。
 * </p>
 */
public final class KuvaRegistries {

    private static volatile Supplier<? extends HolderLookup.Provider> clientSource;

    private KuvaRegistries() {
    }

    /** 客户端入口调一次；返回 null 表示现在没连着世界 */
    public static void setClientSource(Supplier<? extends HolderLookup.Provider> source) {
        if (clientSource != null) {
            throw new IllegalStateException("客户端的注册表来源已经设过了");
        }
        clientSource = Objects.requireNonNull(source);
    }

    public static HolderLookup.Provider access() {
        MinecraftServer server = Services.platform().currentServer();
        if (server != null && server.isSameThread()) {
            return server.registryAccess();
        }
        Supplier<? extends HolderLookup.Provider> source = clientSource;
        if (source != null) {
            HolderLookup.Provider client = source.get();
            if (client != null) {
                return client;
            }
        }
        if (server != null) {
            return server.registryAccess();
        }
        return Builtin.ACCESS;
    }

    // 用到才建：类加载时原版的注册表可能还没引导完
    private static final class Builtin {
        static final RegistryAccess ACCESS = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }
}
