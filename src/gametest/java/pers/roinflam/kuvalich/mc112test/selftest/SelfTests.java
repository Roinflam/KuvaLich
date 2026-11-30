package pers.roinflam.kuvalich.mc112test.selftest;

import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import pers.roinflam.kuvalich.mc112test.GameTest;
import pers.roinflam.kuvalich.mc112test.GameTestHelper;
import pers.roinflam.kuvalich.mc112test.GameTestHolder;
import pers.roinflam.kuvalich.mc112test.PrefixGameTestTemplate;

/**
 * 测试台自己的三条用例：一条必过、一条必败、一条必超时。只在过滤条件写了 {@code mc112test_} 时跑，
 * 预期报告里 3 条、失败 2 条、退出码 2
 */
@GameTestHolder("kuvalich")
@PrefixGameTestTemplate(false)
public final class SelfTests {
    static final String BATCH = "mc112test_selftest";

    private SelfTests() {
    }

    /** 放方块、读方块、定时任务、序列都走一遍，全对才过 */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void selftestPasses(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, Blocks.STONE);
        h.assertBlock(rel, b -> b == Blocks.STONE, "刚放的方块读不回来");
        h.assertTrue(h.relativePos(h.absolutePos(rel)).equals(rel), "相对 / 绝对坐标换算不自洽");
        int[] count = {0};
        h.forEveryBlockInStructure(p -> count[0]++);
        h.assertTrue(count[0] == 5 * 4 * 5, "空模板应当遍历 100 格，实际 " + count[0]);
        h.assertTrue(h.getTick() == 0L, "用例应当在第 0 tick 开跑，实际 " + h.getTick());
        long[] ranAt = {-1L};
        h.runAfterDelay(5, () -> ranAt[0] = h.getTick());
        h.startSequence()
                .thenIdle(10)
                .thenExecute(() -> h.assertTrue(ranAt[0] == 5L, "runAfterDelay(5) 应当在第 5 tick 跑，实际 " + ranAt[0]))
                .thenWaitUntil(() -> h.assertTrue(h.getTick() >= 20L, "还没到 20 tick"))
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 60)
    public static void selftestFails(GameTestHelper h) {
        h.runAfterDelay(3, () -> h.assertTrue(false, "这条用例本来就该失败"));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 20)
    public static void selftestTimesOut(GameTestHelper h) {
        h.runAfterDelay(1, () -> {
        });
    }
}
