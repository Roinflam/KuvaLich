package pers.roinflam.kuvalich.base.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LichBlastTest {
    @Test
    void hostileBlastSparesMonsters() {
        assertTrue(LichBlast.splashes(true, false, false, true));
        assertTrue(LichBlast.splashes(false, false, false, true));
        assertFalse(LichBlast.splashes(false, false, true, false));
    }

    @Test
    void allyBlastSparesPlayers() {
        assertTrue(LichBlast.splashes(true, true, true, false));
        assertTrue(LichBlast.splashes(false, true, true, false));
        assertFalse(LichBlast.splashes(false, true, false, true));
    }
}
