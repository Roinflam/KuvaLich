package pers.roinflam.kuvalich.client.motion;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

final class Boxes {
    private Boxes() {}

    /** 点到包围盒的距离平方，点在盒内为 0。 */
    static double distanceToSqr(AxisAlignedBB box, Vec3d at) {
        double dx = Math.max(Math.max(box.minX - at.x, at.x - box.maxX), 0);
        double dy = Math.max(Math.max(box.minY - at.y, at.y - box.maxY), 0);
        double dz = Math.max(Math.max(box.minZ - at.z, at.z - box.maxZ), 0);
        return dx * dx + dy * dy + dz * dz;
    }
}
