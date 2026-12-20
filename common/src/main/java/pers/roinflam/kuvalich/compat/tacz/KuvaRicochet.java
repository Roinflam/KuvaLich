package pers.roinflam.kuvalich.compat.tacz;

import net.minecraft.world.phys.Vec3;

/** 龙骑兵的弹片照原作碰到地形反弹一次，反弹后不减速。 */
public final class KuvaRicochet {
    public static final String TAG = "kuvalich_ricochet";
    // 落点沿法线抬出一点，下一刻的射线不会从方块里面起算
    private static final double LIFT = 0.05;

    private KuvaRicochet() {
    }

    public static Vec3 velocity(Vec3 velocity, Vec3 normal) {
        return velocity.subtract(normal.scale(2 * velocity.dot(normal)));
    }

    public static Vec3 position(Vec3 hit, Vec3 normal) {
        return hit.add(normal.scale(LIFT));
    }
}
