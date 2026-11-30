package pers.roinflam.kuvalich.mc112.math;

import net.minecraft.util.math.Vec3d;

/** 1.20.1 {@code Vec3} 上有、1.12.2 {@link Vec3d} 上没有的构造。 */
public final class Vec3s {

    private Vec3s() {
    }

    /** 1.20.1 {@code new Vec3(Vector3f)} */
    public static Vec3d of(Vector3f v) {
        return new Vec3d(v.x(), v.y(), v.z());
    }
}
