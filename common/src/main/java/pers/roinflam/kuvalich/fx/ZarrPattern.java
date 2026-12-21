package pers.roinflam.kuvalich.fx;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** 一枚主炮的三条弹道。地面高度和障碍距离由服务端取样，发给客户端的两个整数也用于结算。 */
public record ZarrPattern(int ground, int fan) {
    // 内圈给高一格的目标留出垂直距离，落地后仍在三格子爆半径内。
    private static final double[] SPREAD = {6.15, 4.65, 2.25};
    private static final int[][] TICKS = {{11, 16, 21}, {13, 17, 19}, {12, 15, 20}, {14, 18, 21}};

    public static double spread(int i, float radius) {
        return SPREAD[i] * radius / KuvaCluster.MAIN_RADIUS;
    }

    public static ZarrPattern start(float radius, int seed, int index, int count, Vec3 wall) {
        // 每枚主炮占一组交错的方向。轮换远近弧，避免同一侧同时落下。
        double lane = (index + 0.5) / count;
        // 三炮以上反向排扇区：三炮的内圈最小夹角 80°，四炮相隔 90°。
        if (count >= 3) lane = 1 - lane;
        double turns = wall == null ? (seed & 255) / 256.0 + lane / 3
                : Math.atan2(wall.z, wall.x) / (2 * Math.PI) + (lane - 0.5) * 0.14;
        int angle = (int) Math.round(turns * 256) & 255;
        int fan = angle | ((index & 3) << 29) | (wall == null ? 0 : Integer.MIN_VALUE);
        return new ZarrPattern(Mth.clamp(Math.round(radius * 1000), 1, 65535), fan);
    }

    public float radius() {
        return (ground & 65535) / 1000F;
    }

    private int phase() {
        return (fan >>> 29) & 3;
    }

    public int ticks(int i) {
        return TICKS[phase()][i];
    }

    public Vec3 offset(int i) {
        int ray = (i + phase()) % 3;
        double direction = fan < 0 ? (ray - 1) * 0.14 : ray / 3.0;
        double angle = Math.PI * 2 * ((fan & 255) / 256.0 + direction);
        double range = spread(i, radius());
        return new Vec3(Math.cos(angle) * range, 0.27, Math.sin(angle) * range);
    }

    public ZarrPattern withReach(int i, double fraction) {
        int reach = Mth.floor(Mth.clamp(fraction, 0, 1) * 127);
        return new ZarrPattern(ground, fan | (reach << (8 + i * 7)));
    }

    private double reach(int i) {
        return ((fan >>> (8 + i * 7)) & 127) / 127.0;
    }

    public float rise(int i) {
        double time = ticks(i) / 20.0;
        return (float) ((0.86 + 3.44 * time * time) * Math.sqrt(radius() / KuvaCluster.MAIN_RADIUS * reach(i)));
    }

    // 以四分之一格记录落差，零表示下方没有可落地的方块，保留空爆。
    public ZarrPattern withFloor(int i, double centerY, double floorY) {
        int drop = Mth.ceil(centerY * 4) - Mth.ceil(floorY * 4) + 1;
        if (drop < 1 || drop > 31) return this;
        return new ZarrPattern(ground | (drop << (16 + i * 5)), fan);
    }

    public Vec3 destination(Vec3 center, int i) {
        Vec3 point = center.add(offset(i).scale(reach(i)));
        int drop = (ground >>> (16 + i * 5)) & 31;
        if (drop == 0) return point;
        return new Vec3(point.x, (Mth.ceil(center.y * 4) - drop + 1) * 0.25 + 0.0625, point.z);
    }
}
