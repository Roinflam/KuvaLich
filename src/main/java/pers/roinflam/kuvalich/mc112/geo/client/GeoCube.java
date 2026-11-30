package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.util.math.Vec3d;

/**
 * 1.20.1 GeckoLib 4 {@code GeoCube}（record）。模型里没给贴图的面在 {@link #quads()} 里是 null，
 * 和 4 一样，遍历时要跳过（GeckoLib 3 自带的画法不跳，画到就空指针）。
 */
public final class GeoCube {

    private final GeoQuad[] quads;
    private final Vec3d pivot;
    private final Vec3d rotation;
    private final Vec3d size;
    private final double inflate;
    private final boolean mirror;

    public GeoCube(GeoQuad[] quads, Vec3d pivot, Vec3d rotation, Vec3d size, double inflate, boolean mirror) {
        this.quads = quads;
        this.pivot = pivot;
        this.rotation = rotation;
        this.size = size;
        this.inflate = inflate;
        this.mirror = mirror;
    }

    static GeoCube of(software.bernie.geckolib3.geo.render.built.GeoCube raw) {
        GeoQuad[] quads = new GeoQuad[raw.quads.length];
        for (int i = 0; i < quads.length; i++) {
            quads[i] = raw.quads[i] == null ? null : GeoQuad.of(raw.quads[i]);
        }
        return new GeoCube(quads,
                new Vec3d(raw.pivot.getX(), raw.pivot.getY(), raw.pivot.getZ()),
                new Vec3d(raw.rotation.getX(), raw.rotation.getY(), raw.rotation.getZ()),
                new Vec3d(raw.size.getX(), raw.size.getY(), raw.size.getZ()),
                raw.inflate, Boolean.TRUE.equals(raw.mirror));
    }

    public GeoQuad[] quads() {
        return this.quads;
    }

    public Vec3d pivot() {
        return this.pivot;
    }

    public Vec3d rotation() {
        return this.rotation;
    }

    public Vec3d size() {
        return this.size;
    }

    public double inflate() {
        return this.inflate;
    }

    public boolean mirror() {
        return this.mirror;
    }
}
