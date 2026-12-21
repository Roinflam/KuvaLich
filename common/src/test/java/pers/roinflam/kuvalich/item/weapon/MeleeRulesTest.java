package pers.roinflam.kuvalich.item.weapon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MeleeRulesTest {
    @Test
    void pennantHasteGrowsWithSpinKills() {
        assertEquals(0, MeleeRules.pennantHasteTicks(0));
        assertEquals(120, MeleeRules.pennantHasteTicks(1));
        assertEquals(200, MeleeRules.pennantHasteTicks(2));
        assertEquals(680, MeleeRules.pennantHasteTicks(8));
    }

    @Test
    void macheteNeverOverstacks() {
        assertEquals(6, MeleeRules.macheteCount(2, 3, 64));
        assertEquals(64, MeleeRules.macheteCount(40, 3, 64));
        assertEquals(64, MeleeRules.macheteCount(64, 3, 64));
        assertEquals(1, MeleeRules.macheteCount(1, 3, 1));
        assertEquals(16, MeleeRules.macheteCount(16, 2, 16));
    }
}
