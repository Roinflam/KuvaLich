package pers.roinflam.kuvalich.fx;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/** 同一条主爆消息里打包初始角度和三条轨迹的可达距离，客户端不用再次检测方块。 */
public final class KuvaCluster {
    public static final int COUNT = 3;
    public static final float MAIN_RADIUS = 7F;
    public static final float CHILD_RADIUS = 3F;
    private static final int[] DELAYS = {6, 9, 13};
    private static final double[] SPREAD = {3.85, 3.40, 2.10};
    private static final float[] HEIGHT = {1.14F, 1.76F, 2.32F};

    private KuvaCluster() {
    }

    public static int delay(int i) {
        return DELAYS[i];
    }

    public static Vec3 offset(int pattern, int i) {
        return offset(pattern, i, radius(pattern));
    }

    public static double spread(int i, float mainRadius) {
        return SPREAD[i] * mainRadius / MAIN_RADIUS;
    }

    public static Vec3 offset(int pattern, int i, float mainRadius) {
        double direction = pattern < 0 ? (i == 0 ? -0.18 : i == 1 ? 0.18 : 0) : (double) i / COUNT;
        double angle = Math.PI * 2 * ((pattern & 255) / 256.0 + direction);
        double distance = spread(i, mainRadius);
        return new Vec3(Math.cos(angle) * distance, 0.27, Math.sin(angle) * distance);
    }

    // 最高位标出墙面，三枚依次落向两侧和正前。方向仍用低八位，客户端与伤害共用同一组落点。
    public static int wallFan(int pattern, Vec3 normal) {
        int heading = (int) Math.round(Math.atan2(normal.z, normal.x) * 128 / Math.PI);
        int jitter = (pattern & 7) - 4;
        return (pattern & ~255) | Integer.MIN_VALUE | ((heading + jitter) & 255);
    }

    public static float rise(int i, double reach, float mainRadius) {
        double fraction = Mth.clamp(reach / spread(i, mainRadius), 0, 1);
        return HEIGHT[i] * (float) (fraction * Math.sqrt(mainRadius / MAIN_RADIUS));
    }

    public static float childRadius(float main) {
        return childRadius(main, false);
    }

    public static float childRadius(float main, boolean bow) {
        return main * (bow ? 3.5F / 8.3F : CHILD_RADIUS / MAIN_RADIUS);
    }

    // 原作子母弹的子爆约 50～57 点、主爆 673～839 点，按枪包同一换算公式约为主爆的 15%。
    public static float childDamage(float blast) {
        return blast * 0.15F;
    }

    // 半格能精确表示时沿用原包。其余半径写入空闲的负值段，避免大范围和小数卡截断弹道。
    public static int effect(int pattern, float radius) {
        return radius(pattern) == radius ? 0 : -Math.max(1, Math.round(radius * 1000));
    }

    public static float radius(int pattern, int effect) {
        return effect < 0 ? effect / -1000F : radius(pattern);
    }

    public static int withRadius(int pattern, float radius) {
        int halfBlocks = Mth.clamp(Math.round(radius * 2), 1, 31);
        return (pattern & 0x83ffffff) | (halfBlocks << 26);
    }

    public static float radius(int pattern) {
        int halfBlocks = (pattern >>> 26) & 31;
        return halfBlocks == 0 ? MAIN_RADIUS : halfBlocks * 0.5F;
    }

    public static int withReach(int pattern, int i, double fraction) {
        int reach = Mth.floor(Mth.clamp(fraction, 0, 1) * 63);
        return pattern | (reach << (8 + i * 6));
    }

    public static Vec3 destination(Vec3 center, int pattern, int i) {
        return destination(center, pattern, i, radius(pattern));
    }

    public static Vec3 destination(Vec3 center, int pattern, int i, float mainRadius) {
        double reach = ((pattern >>> (8 + i * 6)) & 63) / 63.0;
        return center.add(offset(pattern, i, mainRadius).scale(reach));
    }

    /** TaCZ 紧跟着发原版爆炸包。只认同一世界、同一爆心的下一次粒子请求。 */
    public static final class Flashes {
        private record Flash(int world, long tick, Vec3 point) {}
        private final ArrayDeque<Flash> pending = new ArrayDeque<>();

        public void mark(int world, long tick, Vec3 point) {
            if (pending.size() == 12) pending.removeFirst();
            pending.addLast(new Flash(world, tick, point));
        }

        public boolean take(int world, long tick, Vec3 pos) {
            if (pending.isEmpty()) return false;
            for (var it = pending.iterator(); it.hasNext(); ) {
                Flash f = it.next();
                if (world != f.world || tick < f.tick || tick - f.tick > 1) {
                    it.remove();
                    continue;
                }
                // KuvaFxPacket 的坐标是 float，原版包是 double。
                if ((float) pos.x == f.point.x && (float) pos.y == f.point.y && (float) pos.z == f.point.z) {
                    it.remove();
                    return true;
                }
            }
            return false;
        }
    }
}
