package pers.roinflam.kuvalich.module.weapon.element;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 电击连锁挑目标的规则。只认坐标和编号，不碰实体，单元测试能直接跑。 */
public final class ChainPath {

    /** 主目标和这个点之间有没有被方块挡住 */
    @FunctionalInterface
    public interface Sight {
        boolean clear(int to);
    }

    private ChainPath() {
    }

    /**
     * 全都从主目标直接连，近的先占名额，被挡住的跳过，不从旁边绕。
     *
     * @param at     各点坐标，第 0 个是主目标
     * @param radius 离主目标超过这个距离的不连
     * @param limit  最多连几个
     * @return 连到的编号，由近到远
     */
    public static List<Integer> pick(double[][] at, double radius, int limit, Sight sight) {
        List<Integer> near = new ArrayList<>(), out = new ArrayList<>();
        if (limit <= 0 || !(radius > 0)) return out;
        for (int i = 1; i < at.length; i++) {
            if (gap(at[0], at[i]) <= radius * radius) near.add(i);
        }
        near.sort(Comparator.comparingDouble(i -> gap(at[0], at[i])));
        for (int i : near) {
            if (out.size() >= limit) break;
            if (sight.clear(i)) out.add(i);
        }
        return out;
    }

    private static double gap(double[] a, double[] b) {
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return x * x + y * y + z * z;
    }

    /** 按「攻击者 + 目标」记间隔。维度可能并行跑，读写都锁住。 */
    public static final class Cooldown {
        private final int ticks;
        private final Map<Long, Long> last = new HashMap<>();

        public Cooldown(int ticks) {
            this.ticks = ticks;
        }

        public synchronized boolean ready(int attacker, int target, long now) {
            Long at = last.get(key(attacker, target));
            // 单人换存档时服务器刻数从头数，比记录还早就当过期
            return at == null || now < at || now - at >= ticks;
        }

        public synchronized void mark(int attacker, int target, long now) {
            if (last.size() >= 512) last.values().removeIf(at -> now < at || now - at >= ticks);
            last.put(key(attacker, target), now);
        }

        synchronized int size() {
            return last.size();
        }

        private static long key(int attacker, int target) {
            return (long) attacker << 32 | target & 0xFFFFFFFFL;
        }
    }
}
