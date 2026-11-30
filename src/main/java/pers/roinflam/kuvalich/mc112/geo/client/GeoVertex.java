package pers.roinflam.kuvalich.mc112.geo.client;

import pers.roinflam.kuvalich.mc112.math.Vector3f;

/** 1.20.1 GeckoLib 4 {@code GeoVertex}（record）。烘焙时从 GeckoLib 3 的顶点拷一份，之后不变。 */
public final class GeoVertex {

    private final Vector3f position;
    private final float texU;
    private final float texV;

    public GeoVertex(Vector3f position, float texU, float texV) {
        this.position = position;
        this.texU = texU;
        this.texV = texV;
    }

    static GeoVertex of(software.bernie.geckolib3.geo.render.built.GeoVertex raw) {
        return new GeoVertex(new Vector3f(raw.position.getX(), raw.position.getY(), raw.position.getZ()),
                raw.textureU, raw.textureV);
    }

    public Vector3f position() {
        return this.position;
    }

    public float texU() {
        return this.texU;
    }

    public float texV() {
        return this.texV;
    }
}
