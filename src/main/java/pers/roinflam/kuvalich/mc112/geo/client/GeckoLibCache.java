package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.util.ResourceLocation;
import software.bernie.geckolib3.file.AnimationFile;

import java.util.AbstractMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 1.20.1 GeckoLib 4 {@code GeckoLibCache} 里业务用到的 {@link #getBakedAnimations()}。
 * 底下读的是 GeckoLib 3 的缓存，资源重载后自动换成新的。
 */
public final class GeckoLibCache {

    private static final Map<AnimationFile, BakedAnimations> WRAPPED = new WeakHashMap<>();
    private static final Map<ResourceLocation, BakedAnimations> VIEW = new BakedView();

    private GeckoLibCache() {
    }

    /** 只读视图，按动画文件位置取。 */
    public static Map<ResourceLocation, BakedAnimations> getBakedAnimations() {
        return VIEW;
    }

    private static Map<ResourceLocation, AnimationFile> files() {
        return software.bernie.geckolib3.resource.GeckoLibCache.getInstance().getAnimations();
    }

    private static BakedAnimations wrap(AnimationFile file) {
        BakedAnimations baked = WRAPPED.get(file);
        if (baked == null) {
            baked = new BakedAnimations(file);
            WRAPPED.put(file, baked);
        }
        return baked;
    }

    private static final class BakedView extends AbstractMap<ResourceLocation, BakedAnimations> {

        @Override
        public BakedAnimations get(Object key) {
            AnimationFile file = files().get(key);
            return file == null ? null : wrap(file);
        }

        @Override
        public boolean containsKey(Object key) {
            return files().containsKey(key);
        }

        @Override
        public Set<Entry<ResourceLocation, BakedAnimations>> entrySet() {
            Set<Entry<ResourceLocation, BakedAnimations>> entries = new LinkedHashSet<>();
            for (Map.Entry<ResourceLocation, AnimationFile> e : files().entrySet()) {
                entries.add(new SimpleImmutableEntry<>(e.getKey(), wrap(e.getValue())));
            }
            return entries;
        }
    }
}
