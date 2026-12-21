package pers.roinflam.kuvalich.compat.tacz;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.fx.ServerFxQueue;
import pers.roinflam.kuvalich.nemesis.KuvaGun;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 赤毒枪自己的爆炸不击退射手和他骑着的坐骑，伤害照算。 */
public final class KuvaBlastGuard {
    private record Spared(Level level, long time, List<Entity> riders, double push) {
    }

    // TaCZ 击退力度 = 爆炸伤害 × 半径，伤害一放大（卡牌、服务端数据包）就能把人炸上天。
    // 这里记各枪自带枪包里的伤害 × 半径，结算时按比例压回去，击退只跟枪走。
    private static final Map<KuvaGun, Double> BASE_PUSH = Map.of(
            KuvaGun.ZARR, 112.6 * 7,
            KuvaGun.BRAMMA, 131.4 * 8.3,
            KuvaGun.OGRIS, 114.2 * 7.9,
            KuvaGun.TONKOR, 112.8 * 7,
            KuvaGun.AYANGA, 30.4 * 6,
            KuvaGun.GRATTLER, 27.0 * 9);

    // 各维度可能并行 tick，每条线程各记各的
    private static final ThreadLocal<Spared> CURRENT = new ThreadLocal<>();

    private KuvaBlastGuard() {
    }

    static void arm(ServerPlayer shooter, KuvaGun gun, float damage, float radius) {
        Double base = BASE_PUSH.get(gun);
        double actual = (double) damage * radius;
        double push = base != null && actual > 0 && Double.isFinite(actual) ? base / actual : 1.0D;
        List<Entity> riders = new ArrayList<>();
        riders.add(shooter);
        for (Entity v = shooter.getVehicle(); v != null && !riders.contains(v); v = v.getVehicle()) {
            riders.add(v);
            if (!(v instanceof LivingEntity)) {
                // 船、矿车不走附魔减免那一步，爆炸结算完再把速度放回去
                Entity boat = v;
                Vec3 keep = v.getDeltaMovement();
                ServerFxQueue.schedule(1, null, () -> {
                    if (boat.isAlive() && boat.level() == shooter.level()) boat.setDeltaMovement(keep);
                });
            }
        }
        CURRENT.set(new Spared(shooter.level(), shooter.level().getGameTime(), riders, push));
    }

    static void clear() {
        CURRENT.remove();
    }

    public static boolean spared(Entity entity) {
        Spared s = current(entity);
        return s != null && s.riders().contains(entity);
    }

    public static double push(Entity entity) {
        Spared s = current(entity);
        return s == null ? 1.0D : s.push();
    }

    private static Spared current(Entity entity) {
        Spared s = CURRENT.get();
        return s != null && entity.level() == s.level() && entity.level().getGameTime() == s.time() ? s : null;
    }
}
