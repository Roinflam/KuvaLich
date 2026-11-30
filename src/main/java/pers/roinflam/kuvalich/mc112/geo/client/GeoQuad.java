package pers.roinflam.kuvalich.mc112.geo.client;

import net.minecraft.util.EnumFacing;
import pers.roinflam.kuvalich.mc112.math.Vector3f;

/** 1.20.1 GeckoLib 4 {@code GeoQuad}（record）。 */
public final class GeoQuad {

    private final GeoVertex[] vertices;
    private final Vector3f normal;
    private final EnumFacing direction;

    public GeoQuad(GeoVertex[] vertices, Vector3f normal, EnumFacing direction) {
        this.vertices = vertices;
        this.normal = normal;
        this.direction = direction;
    }

    static GeoQuad of(software.bernie.geckolib3.geo.render.built.GeoQuad raw) {
        GeoVertex[] vertices = new GeoVertex[raw.vertices.length];
        for (int i = 0; i < vertices.length; i++) {
            vertices[i] = GeoVertex.of(raw.vertices[i]);
        }
        return new GeoQuad(vertices, new Vector3f(raw.normal.getX(), raw.normal.getY(), raw.normal.getZ()), raw.direction);
    }

    public GeoVertex[] vertices() {
        return this.vertices;
    }

    public Vector3f normal() {
        return this.normal;
    }

    public EnumFacing direction() {
        return this.direction;
    }
}
