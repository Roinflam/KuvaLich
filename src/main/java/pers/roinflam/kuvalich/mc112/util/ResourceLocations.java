package pers.roinflam.kuvalich.mc112.util;

import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;

/**
 * 1.20.1 {@code ResourceLocation.tryParse}：1.12.2 的 {@link ResourceLocation} 不校验字符，照 1.20.1 的规则把不合法的丢掉，
 * 不抛异常。没写命名空间（或冒号在开头）的算 {@code minecraft}。
 */
public final class ResourceLocations {

    private ResourceLocations() {
    }

    @Nullable
    public static ResourceLocation tryParse(String id) {
        int colon = id.indexOf(':');
        String ns = colon >= 1 ? id.substring(0, colon) : "minecraft";
        String path = colon >= 0 ? id.substring(colon + 1) : id;
        if (!valid(ns, false) || !valid(path, true)) {
            return null;
        }
        return new ResourceLocation(ns, path);
    }

    private static boolean valid(String s, boolean path) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(c == '_' || c == '-' || c == '.' || path && c == '/' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9')) {
                return false;
            }
        }
        return true;
    }
}
