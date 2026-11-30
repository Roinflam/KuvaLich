package pers.roinflam.kuvalich.mc112.geo.client;

import software.bernie.geckolib3.core.builder.Animation;
import software.bernie.geckolib3.file.AnimationFile;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** 1.20.1 GeckoLib 4 {@code BakedAnimations}：一个动画文件里按名字取段。段对象就是 GeckoLib 3 的 {@link Animation}。 */
public final class BakedAnimations {

    private final Map<String, Animation> animations;

    BakedAnimations(AnimationFile file) {
        Map<String, Animation> map = new LinkedHashMap<>();
        for (Animation animation : file.getAllAnimations()) {
            map.put(animation.animationName, animation);
        }
        this.animations = Collections.unmodifiableMap(map);
    }

    public Map<String, Animation> animations() {
        return this.animations;
    }

    @Nullable
    public Animation getAnimation(String name) {
        return this.animations.get(name);
    }
}
