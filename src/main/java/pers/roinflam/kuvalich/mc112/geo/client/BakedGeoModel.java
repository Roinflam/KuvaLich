package pers.roinflam.kuvalich.mc112.geo.client;

import software.bernie.geckolib3.geo.raw.pojo.ModelProperties;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * 1.20.1 GeckoLib 4 {@code BakedGeoModel}：GeckoLib 3 的模型包一层 4 的骨骼树。每个 3 模型只包一次，
 * 资源重载换了新的 3 模型就重包。
 */
public final class BakedGeoModel {

    private static final Map<software.bernie.geckolib3.geo.render.built.GeoModel, BakedGeoModel> CACHE = new WeakHashMap<>();

    private final software.bernie.geckolib3.geo.render.built.GeoModel raw;
    private final List<GeoBone> topLevelBones = new ArrayList<>();
    private final Map<String, GeoBone> byName = new HashMap<>();

    private BakedGeoModel(software.bernie.geckolib3.geo.render.built.GeoModel raw) {
        this.raw = raw;
        for (software.bernie.geckolib3.geo.render.built.GeoBone bone : raw.topLevelBones) {
            this.topLevelBones.add(wrap(bone, null));
        }
    }

    static BakedGeoModel of(software.bernie.geckolib3.geo.render.built.GeoModel raw) {
        return CACHE.computeIfAbsent(raw, BakedGeoModel::new);
    }

    private GeoBone wrap(software.bernie.geckolib3.geo.render.built.GeoBone raw, GeoBone parent) {
        GeoBone bone = new GeoBone(raw, parent);
        // 重名骨骼按先遇到的算，和按名字递归找的结果一致
        this.byName.putIfAbsent(raw.name, bone);
        for (software.bernie.geckolib3.geo.render.built.GeoBone child : raw.childBones) {
            bone.addChild(wrap(child, bone));
        }
        return bone;
    }

    public software.bernie.geckolib3.geo.render.built.GeoModel raw() {
        return this.raw;
    }

    public List<GeoBone> topLevelBones() {
        return Collections.unmodifiableList(this.topLevelBones);
    }

    public Optional<GeoBone> getBone(String name) {
        return Optional.ofNullable(this.byName.get(name));
    }

    public ModelProperties properties() {
        return this.raw.properties;
    }
}
