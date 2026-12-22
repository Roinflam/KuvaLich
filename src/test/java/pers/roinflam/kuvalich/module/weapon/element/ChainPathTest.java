package pers.roinflam.kuvalich.module.weapon.element;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

class ChainPathTest {

    private static double[][] line(double... xs) {
        double[][] out = new double[xs.length][];
        for (int i = 0; i < xs.length; i++) out[i] = new double[]{xs[i], 0, 0};
        return out;
    }

    @Test
    void nearestFirst() {
        assertEquals(Compat.listOf(2, 3, 1), ChainPath.pick(line(0, 3, 1, 2), 3, 8, i -> true));
    }

    @Test
    void stopsAtTheTargetLimit() {
        assertEquals(Compat.listOf(1, 2), ChainPath.pick(line(0, 1, 2, 3, 4), 10, 2, i -> true));
        assertTrue(ChainPath.pick(line(0, 1), 10, 0, i -> true).isEmpty());
        assertTrue(ChainPath.pick(line(0), 10, 4, i -> true).isEmpty());
    }

    @Test
    void neverRelaysPastTheRadius() {
        // 3.5 离 2.5 只有一格，但离主目标超了
        assertEquals(Compat.listOf(1), ChainPath.pick(line(0, 2.5, 3.5), 3, 8, i -> true));
        assertTrue(ChainPath.pick(line(0, 1), 0, 8, i -> true).isEmpty());
    }

    @Test
    void blockedTargetsAreSkippedAndDoNotUseUpTheLimit() {
        assertEquals(Compat.listOf(2, 3), ChainPath.pick(line(0, 1, 2, 2.5), 3, 2, i -> i != 1));
        assertTrue(ChainPath.pick(line(0, 1, 2), 3, 8, i -> false).isEmpty());
    }

    @Test
    void cooldownIsPerAttackerAndTarget() {
        ChainPath.Cooldown cd = new ChainPath.Cooldown(10);
        assertTrue(cd.ready(1, 7, 100));
        cd.mark(1, 7, 100);
        assertFalse(cd.ready(1, 7, 109));
        assertTrue(cd.ready(1, 7, 110));
        assertTrue(cd.ready(2, 7, 100));
        assertTrue(cd.ready(1, 8, 100));
        assertTrue(cd.ready(1, 7, 3), "刻数倒退当过期");
    }

    @Test
    void cooldownDropsExpiredEntries() {
        ChainPath.Cooldown cd = new ChainPath.Cooldown(10);
        for (int i = 0; i < 5000; i++) cd.mark(1, i, i);
        assertTrue(cd.size() <= 512);
    }
}
