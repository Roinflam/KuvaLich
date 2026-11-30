package pers.roinflam.kuvalich.mc112.entity;

import net.minecraft.entity.ai.EntityAIBase;

import java.util.EnumSet;

// 1.20.1 的 Goal 套在 EntityAIBase 上，子类照 1.20.1 的方法名写，1.12.2 的五个入口在这里转过去、不许再覆写。
// 1.20.1 不要求每 tick 更新的目标隔一 tick 才跑一次 tick()，1.12.2 每 tick 都调 updateTask，这里照 1.20.1 隔一次，
// adjustedTickDelay 折半的延迟才对得上
public abstract class Goal extends EntityAIBase {

    private final EnumSet<Flag> flags = EnumSet.noneOf(Flag.class);
    private int updates;

    public abstract boolean canUse();

    public boolean canContinueToUse() {
        return this.canUse();
    }

    public boolean isInterruptable() {
        return true;
    }

    public void start() {
    }

    public void stop() {
    }

    public boolean requiresUpdateEveryTick() {
        return false;
    }

    public void tick() {
    }

    public void setFlags(EnumSet<Flag> flags) {
        this.flags.clear();
        this.flags.addAll(flags);
        this.setMutexBits(Flag.mutexBits(flags));
    }

    public EnumSet<Flag> getFlags() {
        return this.flags;
    }

    protected int adjustedTickDelay(int ticks) {
        return this.requiresUpdateEveryTick() ? ticks : reducedTickDelay(ticks);
    }

    protected static int reducedTickDelay(int ticks) {
        return -Math.floorDiv(-ticks, 2);
    }

    @Override
    public final boolean shouldExecute() {
        return this.canUse();
    }

    @Override
    public final boolean shouldContinueExecuting() {
        return this.canContinueToUse();
    }

    @Override
    public final boolean isInterruptible() {
        return this.isInterruptable();
    }

    @Override
    public final void startExecuting() {
        this.updates = 0;
        this.start();
    }

    @Override
    public final void resetTask() {
        this.stop();
    }

    @Override
    public final void updateTask() {
        // 开始的那一 tick 就跑一次（1.20.1 也是开始后当场 tick），之后隔一 tick
        if (this.requiresUpdateEveryTick() || (this.updates++ & 1) == 0) {
            this.tick();
        }
    }

    @Override
    public String toString() {
        return this.getClass().getSimpleName();
    }

    // 1.12.2 原版：1 移动、2 转头、4 跳 / 游泳；目标 AI 在单独的选择器里，原版的目标任务都用 1，
    // TARGET 也落到 1，才会和原版的「回头砍」「找最近的」互斥
    public enum Flag {
        MOVE(1),
        LOOK(2),
        JUMP(4),
        TARGET(1);

        private final int bit;

        Flag(int bit) {
            this.bit = bit;
        }

        public int bit() {
            return this.bit;
        }

        public static int mutexBits(Iterable<Flag> flags) {
            int bits = 0;
            for (Flag f : flags) {
                bits |= f.bit;
            }
            return bits;
        }
    }
}
