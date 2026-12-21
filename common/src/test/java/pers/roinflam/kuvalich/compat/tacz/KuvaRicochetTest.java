package pers.roinflam.kuvalich.compat.tacz;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KuvaRicochetTest {
    @Test
    void floorFlipsVerticalAndKeepsSpeed() {
        Vec3 in = new Vec3(3, -4, 1);
        Vec3 out = KuvaRicochet.velocity(in, new Vec3(0, 1, 0));
        assertEquals(new Vec3(3, 4, 1), out);
        assertEquals(in.length(), out.length(), 1e-9);
    }

    @Test
    void wallFlipsOnlyItsAxis() {
        Vec3 out = KuvaRicochet.velocity(new Vec3(5, 0.5, -2), new Vec3(-1, 0, 0));
        assertEquals(new Vec3(-5, 0.5, -2), out);
    }

    @Test
    void restartsOutsideTheBlock() {
        Vec3 normal = new Vec3(0, 0, 1);
        Vec3 start = KuvaRicochet.position(new Vec3(2, 64, 10), normal);
        assertTrue(start.z > 10 && start.z < 10.1);
        assertEquals(2, start.x, 1e-9);
    }
}
