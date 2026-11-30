package pers.roinflam.kuvalich.utils;

import net.minecraft.util.ResourceLocation;

/**
 * {@link ResourceLocation} 的两种构造。1.21.1 的构造器不再公开，换成了同名的两个静态方法，
 * 业务代码统一走这里，两个分支只有这个类的实现不同。
 */
public final class KuvaIds {

    private KuvaIds() {
    }

    public static ResourceLocation of(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    /**
     * {@code "ns:path"}，不带命名空间的算 {@code minecraft}。
     * 1.12.2：构造器不校验格式、不抛异常，大写字母直接转成小写（1.20.1 抛 {@code ResourceLocationException}）。
     */
    public static ResourceLocation parse(String id) {
        return new ResourceLocation(id);
    }
}
