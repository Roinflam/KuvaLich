package pers.roinflam.kuvalich.item.weapon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChargedHeavyTest {
    @Test
    void theRapierChargesForHalfASecondAndTheScytheForOne() {
        assertEquals(10, DestrezaPrime.WINDUP);
        assertEquals(20, Caustacyst.WINDUP);
    }

    @Test
    void theCorrosiveWaveLosesAFifthForEveryEnemyItPassesThrough() {
        assertEquals(1.8F, Caustacyst.Wave.power(0), 1e-4F);
        for (int struck = 1; struck < Caustacyst.Wave.PIERCE; struck++) {
            assertEquals(.8F, Caustacyst.Wave.power(struck) / Caustacyst.Wave.power(struck - 1), 1e-4F);
            assertTrue(Caustacyst.Wave.power(struck) > 0);
        }
        assertEquals(Caustacyst.Wave.power(0), Caustacyst.Wave.power(-1));
    }
}
