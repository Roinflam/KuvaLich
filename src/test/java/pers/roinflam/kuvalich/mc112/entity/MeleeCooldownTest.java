package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntitySenses;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

// 同一串 tick 分别喂给 1.20.1 MeleeAttackGoal 的冷却（抄成纯函数）和 1.12.2 的替身，出手的 tick 要一样。
// 实体不走构造（构造要世界），用 Unsafe 分配，只填判出手要用的那几个字段
class MeleeCooldownTest {

    private static final Unsafe UNSAFE = unsafe();

    // 1.20.1 MeleeAttackGoal：start 清零；tick 里先减一（不低于 0），够得着且冷却到了就出手、冷却设回 20
    // （requiresUpdateEveryTick 为 true，adjustedTickDelay 不折半）
    static final class Reference {
        private int ticksUntilNextAttack;

        void start() {
            this.ticksUntilNextAttack = 0;
        }

        boolean tick(double distSqr, double reachSqr) {
            this.ticksUntilNextAttack = Math.max(this.ticksUntilNextAttack - 1, 0);
            if (distSqr <= reachSqr && this.ticksUntilNextAttack <= 0) {
                this.ticksUntilNextAttack = 20;
                return true;
            }
            return false;
        }
    }

    static class Mob extends EntityCreature {
        List<Integer> attacks;
        int now;
        EntityLivingBase target;
        EntityLookHelper look;
        EntitySenses senses;
        PathNavigate nav;
        AxisAlignedBB box;
        int swings;

        Mob() {
            super(null);
        }

        @Override
        public EntityLivingBase getAttackTarget() {
            return this.target;
        }

        @Override
        public EntityLookHelper getLookHelper() {
            return this.look;
        }

        @Override
        public EntitySenses getEntitySenses() {
            return this.senses;
        }

        @Override
        public PathNavigate getNavigator() {
            return this.nav;
        }

        @Override
        public AxisAlignedBB getEntityBoundingBox() {
            return this.box;
        }

        @Override
        public void swingArm(EnumHand hand) {
            this.swings++;
        }

        @Override
        public boolean attackEntityAsMob(Entity entity) {
            this.attacks.add(this.now);
            return true;
        }
    }

    static class Look extends EntityLookHelper {
        Look() {
            super(null);
        }

        @Override
        public void setLookPositionWithEntity(Entity entity, float deltaYaw, float deltaPitch) {
        }
    }

    static class Blind extends EntitySenses {
        Blind() {
            super(null);
        }

        @Override
        public boolean canSee(Entity entity) {
            return false;
        }
    }

    static class Nav extends PathNavigateGround {
        Nav() {
            super(null, null);
        }

        @Override
        public boolean setPath(Path path, double speed) {
            return true;
        }

        @Override
        public void clearPath() {
        }

        @Override
        public Path getPath() {
            return null;
        }
    }

    @Test
    void attackTicksMatch() throws Exception {
        // 目标的 x 坐标逐 tick 给：近（1.0）、远（5.0）交替成段，中途停一次再开始
        double[] xs = new double[120];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = i < 30 ? 1.0 : i < 37 ? 5.0 : i < 70 ? 1.2 : i < 75 ? 9.0 : 0.8;
        }
        int startAt = 3;
        int stopAt = 50;
        int restartAt = 61;

        Mob mob = alloc(Mob.class);
        Mob target = alloc(Mob.class);
        mob.look = alloc(Look.class);
        mob.senses = alloc(Blind.class);
        mob.nav = alloc(Nav.class);
        mob.width = 0.6F;
        target.width = 0.6F;
        mob.posX = 0.0;
        mob.posY = 64.0;
        mob.posZ = 0.0;
        mob.target = target;
        mob.attacks = new ArrayList<>();

        MeleeAttackGoal goal = new MeleeAttackGoal(mob, 1.0, false);
        Reference ref = new Reference();
        List<Integer> expected = new ArrayList<>();
        double reachSqr = mob.width * 2.0F * mob.width * 2.0F + target.width;

        boolean running = false;
        for (int t = 0; t < xs.length; t++) {
            mob.now = t;
            target.posX = xs[t];
            target.posY = 64.0;
            target.posZ = 0.0;
            target.box = new AxisAlignedBB(xs[t] - 0.3, 64.0, -0.3, xs[t] + 0.3, 65.8, 0.3);
            if (t == stopAt) {
                goal.resetTask();
                running = false;
            }
            if (t == startAt || t == restartAt) {
                goal.startExecuting();
                ref.start();
                running = true;
            }
            if (running) {
                goal.updateTask();
                double dx = target.posX - mob.posX;
                if (ref.tick(dx * dx, reachSqr)) {
                    expected.add(t);
                }
            }
        }

        assertFalse(expected.isEmpty());
        assertEquals(expected, mob.attacks);
        assertEquals(expected.size(), mob.swings);
    }

    // 不要求每 tick 更新的目标：开始那一 tick 跑一次，之后隔一 tick
    @Test
    void plainGoalTicksEveryOtherTick() {
        List<Integer> ticks = new ArrayList<>();
        int[] now = new int[1];
        Goal g = new Goal() {
            @Override
            public boolean canUse() {
                return true;
            }

            @Override
            public void tick() {
                ticks.add(now[0]);
            }
        };
        g.startExecuting();
        for (int t = 0; t < 7; t++) {
            now[0] = t;
            g.updateTask();
        }
        assertEquals(java.util.Arrays.asList(0, 2, 4, 6), ticks);
        assertEquals(10, Goal.reducedTickDelay(20));
        assertEquals(8, Goal.reducedTickDelay(15));
    }

    private static <T> T alloc(Class<T> type) throws InstantiationException {
        return type.cast(UNSAFE.allocateInstance(type));
    }

    private static Unsafe unsafe() {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (Unsafe) f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
