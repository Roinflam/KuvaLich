package pers.roinflam.kuvalich.mc112test;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 一条用例的运行状态，逐 tick 的推进照 1.20.1 {@code GameTestInfo#tickInternal} 抄：
 * 到点的定时任务先跑，再判超时，没超时就推各个序列。
 */
public final class GameTestInfo {
    private final TestFunction function;
    private final WorldServer world;
    private final BlockPos structureBlockPos;
    private final int[] size;
    private final int timeoutTicks;
    private final Collection<GameTestSequence> sequences = new CopyOnWriteArrayList<>();
    // 1.20.1 用的是按 Runnable 取哈希的表，同一 tick 到点的几件事先后不定；这里按登记顺序跑
    private final Map<Runnable, Long> runAtTickTime = new LinkedHashMap<>();
    private long startTick;
    private long tickCount;
    private boolean started;
    private boolean done;
    private Throwable error;
    private long startNanos;
    private long runNanos;

    GameTestInfo(TestFunction function, WorldServer world, BlockPos structureBlockPos, int[] size) {
        this.function = function;
        this.world = world;
        this.structureBlockPos = structureBlockPos;
        this.size = size;
        this.timeoutTicks = function.getMaxTicks();
    }

    void startExecution() {
        startTick = world.getTotalWorldTime() + 1L + function.getSetupTicks();
        startNanos = System.nanoTime();
    }

    /** 返回 true 表示这一 tick 里刚结束 */
    boolean tick() {
        if (done) {
            return false;
        }
        try {
            tickInternal();
        } catch (Throwable t) {
            // 1.20.1 这里不接，序列里抛出的非断言异常会把整个服带崩；这里只判这一条失败
            fail(t);
        }
        return done;
    }

    private void tickInternal() {
        tickCount = world.getTotalWorldTime() - startTick;
        if (tickCount < 0L) {
            return;
        }
        if (tickCount == 0L) {
            startTest();
        }
        List<Map.Entry<Runnable, Long>> due = new ArrayList<>();
        for (Map.Entry<Runnable, Long> e : runAtTickTime.entrySet()) {
            if (e.getValue() <= tickCount) {
                due.add(e);
            }
        }
        for (Map.Entry<Runnable, Long> e : due) {
            runAtTickTime.remove(e.getKey());
            try {
                e.getKey().run();
            } catch (Exception ex) {
                fail(ex);
            }
        }
        if (tickCount > (long) timeoutTicks) {
            if (sequences.isEmpty()) {
                fail(new TimeoutException("Didn't succeed or fail within " + function.getMaxTicks() + " ticks"));
            } else {
                for (GameTestSequence s : sequences) {
                    s.tickAndFailIfNotComplete(tickCount);
                }
                if (error == null) {
                    fail(new TimeoutException("No sequences finished"));
                }
            }
        } else {
            for (GameTestSequence s : sequences) {
                s.tickAndContinue(tickCount);
            }
        }
    }

    private void startTest() {
        if (started) {
            throw new IllegalStateException("Test already started");
        }
        started = true;
        try {
            function.run(new GameTestHelper(this));
        } catch (Throwable t) {
            fail(t);
        }
    }

    void setRunAtTickTime(long tick, Runnable r) {
        runAtTickTime.put(r, tick);
    }

    GameTestSequence createSequence() {
        GameTestSequence s = new GameTestSequence(this);
        sequences.add(s);
        return s;
    }

    private void finish() {
        if (!done) {
            done = true;
            runNanos = System.nanoTime() - startNanos;
        }
    }

    public void succeed() {
        if (error == null) {
            finish();
        }
    }

    public void fail(Throwable t) {
        error = t;
        finish();
    }

    public String getTestName() {
        return function.getTestName();
    }

    public TestFunction getTestFunction() {
        return function;
    }

    public WorldServer getLevel() {
        return world;
    }

    public BlockPos getStructureBlockPos() {
        return structureBlockPos;
    }

    /** 模板尺寸 {x, y, z}（格数） */
    int[] getStructureSize() {
        return size;
    }

    long getTick() {
        return tickCount;
    }

    public int getTimeoutTicks() {
        return timeoutTicks;
    }

    public boolean hasStarted() {
        return started;
    }

    public boolean isDone() {
        return done;
    }

    public boolean hasFailed() {
        return error != null;
    }

    public boolean isRequired() {
        return function.isRequired();
    }

    public Throwable getError() {
        return error;
    }

    public long getRunTimeMillis() {
        if (startNanos == 0L) {
            return 0L;
        }
        return (done ? runNanos : System.nanoTime() - startNanos) / 1_000_000L;
    }

    @Override
    public String toString() {
        return getTestName();
    }

    public static final class TimeoutException extends RuntimeException {
        TimeoutException(String message) {
            super(message);
        }
    }
}
