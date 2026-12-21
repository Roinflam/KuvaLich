package pers.roinflam.kuvalich.client.model;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.mc112.geo.client.BakedGeoModel;
import pers.roinflam.kuvalich.mc112.geo.client.GeoBone;
import pers.roinflam.kuvalich.mc112.geo.client.GeoCube;
import pers.roinflam.kuvalich.mc112.geo.client.GeoModel;
import pers.roinflam.kuvalich.mc112.geo.client.GeoQuad;
import pers.roinflam.kuvalich.mc112.geo.client.GeoVertex;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.nemesis.KuvaAppearance;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 只在资源初次烘焙时收圆大块板甲的棱角，几何、描边与发光层共用同一份顶点。 */
abstract class KuvaArmourModel<T extends AbstractKuva> extends GeoModel<T> {
    private final Map<ResourceLocation, BakedGeoModel> prepared = new HashMap<>();

    @Override
    public ResourceLocation getModelResource(T entity) {
        return KuvaAppearance.of(entity).geometry;
    }

    @Override
    public ResourceLocation getTextureResource(T entity) {
        return KuvaAppearance.of(entity).texture;
    }

    @Override
    public ResourceLocation getAnimationResource(T entity) {
        return KuvaAppearance.of(entity).animation;
    }

    @Override
    public BakedGeoModel getBakedModel(ResourceLocation location) {
        BakedGeoModel model = super.getBakedModel(location);
        if (prepared.get(location) != model) {
            String id = model.properties().getIdentifier();
            if (id != null && id.startsWith("geometry.kuva_") && id.endsWith(".cast")) {
                model.topLevelBones().forEach(KuvaArmourModel::shape);
            }
            prepared.put(location, model);
        }
        return model;
    }

    private static void shape(GeoBone bone) {
        if (!"fieldKit".equals(bone.getName())) {
            float roundness = switch (bone.getName()) {
                case "Body", "body", "belt", "neck", "pauldronL", "pauldronR", "skirtF", "skirtB", "tasset" ->
                        0.30F;
                default -> 0.41F;
            };
            List<GeoCube> cubes = bone.getCubes();
            for (int i = 0; i < cubes.size(); i++) {
                GeoCube cube = cubes.get(i);
                // 同一烘焙模型也会给通讯肖像与指南使用，已经分过面的方块不能再分。
                if (cube.quads().length != 6) continue;
                Vec3d size = cube.size();
                double min = Math.min(size.x, Math.min(size.y, size.z));
                // .cast 中只有弧面甲壳带正的 inflate，给它们留更密的采样点。
                boolean oval = cube.inflate() > 0;
                if (!oval && (min < 1.6 || Math.max(size.x, Math.max(size.y, size.z)) < 3.15)) continue;
                cubes.set(i, round(cube, (float) (min / 16.0) * roundness, oval));
            }
        }
        bone.getChildBones().forEach(KuvaArmourModel::shape);
    }

    private static GeoCube round(GeoCube cube, float radius, boolean oval) {
        Vector3f center = new Vector3f();
        for (GeoQuad face : cube.quads()) {
            if (face == null || face.vertices().length != 4) return cube;
            for (GeoVertex v : face.vertices()) center.add(v.position());
        }
        center.div(24);
        Vector3f half = cube.quads()[0].vertices()[0].position().sub(center, new Vector3f()).absolute();
        if (half.x <= 0 || half.y <= 0 || half.z <= 0) return cube;
        int steps = oval ? 4 : 2;
        int row = steps + 1;
        GeoQuad[] result = new GeoQuad[6 * steps * steps];
        int i = 0;
        for (GeoQuad face : cube.quads()) {
            GeoVertex[] v = face.vertices();
            GeoVertex[] grid = new GeoVertex[row * row];
            for (int y = 0; y <= steps; y++) {
                for (int x = 0; x <= steps; x++) {
                    GeoVertex a = lerp(v[0], v[1], (float) x / steps);
                    GeoVertex b = lerp(v[3], v[2], (float) x / steps);
                    GeoVertex p = lerp(a, b, (float) y / steps);
                    Vector3f delta = p.position().sub(center, new Vector3f());
                    if (oval) {
                        // 投影到椭球面并保留一点平面，沿用原来六面各自的 UV 和磨损边缘。
                        float d = new Vector3f(delta.x / half.x, delta.y / half.y, delta.z / half.z).lengthSquared();
                        p.position().set(center).fma((float) (1 / Math.sqrt(0.20 + 0.80 * d)), delta);
                    } else {
                        Vector3f sign = new Vector3f(side(delta.x), side(delta.y), side(delta.z));
                        p.position().fma(radius * (1F / sign.length() - 1F), sign);
                    }
                    grid[y * row + x] = p;
                }
            }
            for (int n = 0; n < steps * steps; n++) {
                int start = n + n / steps;
                GeoVertex[] patch = {grid[start], grid[start + 1], grid[start + row + 1], grid[start + row]};
                Vector3f diagonal = patch[2].position().sub(patch[0].position(), new Vector3f());
                Vector3f normal = diagonal.cross(patch[3].position().sub(patch[1].position(), new Vector3f())).normalize();
                if (normal.dot(face.normal()) < 0) normal.negate();
                result[i++] = new GeoQuad(patch, normal, face.direction());
            }
        }
        return new GeoCube(result, cube.pivot(), cube.rotation(), cube.size(), cube.inflate(), cube.mirror());
    }

    private static float side(float value) {
        return Math.abs(value) < 0.00001F ? 0 : Math.signum(value);
    }

    private static GeoVertex lerp(GeoVertex a, GeoVertex b, float t) {
        return new GeoVertex(a.position().lerp(b.position(), t, new Vector3f()),
                a.texU() + t * (b.texU() - a.texU()), a.texV() + t * (b.texV() - a.texV()));
    }
}
