package pers.roinflam.kuvalich.mc112.migration;

import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.datafix.DataFixesManager;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.SaveHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyWorldTest {

    @BeforeAll
    static void boot() {
        Bootstrap.register();
    }

    private static MapStorage open(File saves) {
        return new MapStorage(new SaveHandler(saves, "world", false, DataFixesManager.createFixer()));
    }

    @Test
    void decideByTotalTime() {
        assertFalse(LegacyWorld.decide(0L));
        assertTrue(LegacyWorld.decide(1L));
    }

    @Test
    void s0WorldIsLegacy() throws IOException {
        NBTTagCompound level;
        try (InputStream in = getClass().getResourceAsStream("/pers/roinflam/kuvalich/legacy/level-2.0.0.dat")) {
            assertNotNull(in);
            level = CompressedStreamTools.readCompressed(in);
        }
        long time = level.getCompoundTag("Data").getLong("Time");
        assertEquals(756L, time);
        assertTrue(LegacyWorld.resolve(new MapStorage(null), time));
    }

    @Test
    void markerSticksAcrossReopen() throws IOException {
        File saves = Files.createTempDirectory("kuvalich-legacyworld").toFile();
        try {
            MapStorage storage = open(saves);
            assertTrue(LegacyWorld.resolve(storage, 756L));
            // 同一次运行里再问一遍、时长变了也不改
            assertTrue(LegacyWorld.resolve(storage, 0L));
            storage.saveAllData();
            assertTrue(new File(saves, "world/data/" + LegacyWorld.DATA_NAME + ".dat").isFile());

            assertTrue(LegacyWorld.resolve(open(saves), 0L));
            assertTrue(LegacyWorld.resolve(open(saves), 99999L));
        } finally {
            deleteTree(saves);
        }
    }

    @Test
    void newWorldStaysNew() throws IOException {
        File saves = Files.createTempDirectory("kuvalich-newworld").toFile();
        try {
            MapStorage storage = open(saves);
            assertFalse(LegacyWorld.resolve(storage, 0L));
            storage.saveAllData();
            // 玩了一阵再开，已经有标记，不会被当成旧档
            assertFalse(LegacyWorld.resolve(open(saves), 24000L));
        } finally {
            deleteTree(saves);
        }
    }

    @Test
    void dataRoundTrip() {
        LegacyWorld.Data data = new LegacyWorld.Data(LegacyWorld.DATA_NAME);
        data.legacy = true;
        NBTTagCompound tag = data.writeToNBT(new NBTTagCompound());
        LegacyWorld.Data read = new LegacyWorld.Data(LegacyWorld.DATA_NAME);
        read.readFromNBT(tag);
        assertTrue(read.isLegacy());
    }

    private static void deleteTree(File f) {
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteTree(c);
            }
        }
        f.delete();
    }
}
