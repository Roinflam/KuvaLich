package pers.roinflam.kuvalich.mc112.math;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/** 1.20.1 {@code Vec3} 上有、1.12.2 {@link Vec3d} 上没有的构造。 */
public final class Vec3s {

    private Vec3s() {
    }

    /** 1.20.1 {@code new Vec3(Vector3f)} */
    public static Vec3d of(Vector3f v) {
        return new Vec3d(v.x(), v.y(), v.z());
    }

    /** {@code AxisAlignedBB.getCenter} 只在客户端有，专用服上调会崩 */
    public static Vec3d center(AxisAlignedBB box) {
        return new Vec3d((box.minX + box.maxX) * 0.5D, (box.minY + box.maxY) * 0.5D, (box.minZ + box.maxZ) * 0.5D);
    }

    /** 1.20.1 {@code AABB.distanceToSqr(Vec3)}：点到盒子最近处的距离平方，点在里面是 0 */
    public static double distanceToSqr(AxisAlignedBB box, Vec3d p) {
        double x = Math.max(Math.max(box.minX - p.x, p.x - box.maxX), 0.0D);
        double y = Math.max(Math.max(box.minY - p.y, p.y - box.maxY), 0.0D);
        double z = Math.max(Math.max(box.minZ - p.z, p.z - box.maxZ), 0.0D);
        return x * x + y * y + z * z;
    }
}
