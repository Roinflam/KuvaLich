package pers.roinflam.kuvalich.mc112.config;

import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.config.ModConfig.KuvaLichConfig;
import pers.roinflam.kuvalich.config.ModConfig.KuvaWeaponConfig;
import pers.roinflam.kuvalich.config.ModuleConfig;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec.ConfigValue;
import pers.roinflam.kuvalich.mc112.migration.ConfigMigration;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 2.0.0 旧配置迁移的四种情形，输入是 2.0.0 实际生成的两份配置（没改过的、改过 5 项加禁用一种卡的）。
 */
class ConfigMigrationTest {

    private static final KuvaLichConfig LICH = pers.roinflam.kuvalich.config.ModConfig.KUVA_LICH;
    private static final KuvaWeaponConfig WEAPON = pers.roinflam.kuvalich.config.ModConfig.KUVA_WEAPON;

    @Test
    void noLegacyFile() throws Exception {
        File dir = ConfigTestSupport.newDir();
        ConfigTestSupport.loadAll(dir);
        assertAllDefault(ConfigTestSupport.COMMON.getSpec());
        assertAllDefault(ConfigTestSupport.MODULES.getSpec());
        assertFalse(new File(dir, "kuvalich.cfg" + ConfigMigration.BACKUP_SUFFIX).exists());
    }

    /** 旧文件全是默认值：一项都不带，2.0.0 和 2.9.0 默认值不同的那几项也换成新默认 */
    @Test
    void legacyAllDefault() throws Exception {
        File dir = ConfigTestSupport.newDir();
        ConfigTestSupport.copyLegacy("default", dir);
        ConfigTestSupport.loadAll(dir);
        assertAllDefault(ConfigTestSupport.COMMON.getSpec());
        assertAllDefault(ConfigTestSupport.MODULES.getSpec());
        assertEquals(9999, LICH.upgradeLimit.get());
        assertEquals(10, LICH.baseMinimumLevel.get());
        assertEquals(0.075, LICH.battleBoost.get());
        assertMovedToBackup(dir);
    }

    /** 改过的 5 项里 4 项带过来；新版删掉了的 shieldBaseMultiplier 不管；禁用列表带过来 */
    @Test
    void legacyModified() throws Exception {
        File dir = ConfigTestSupport.newDir();
        ConfigTestSupport.copyLegacy("modified", dir);
        ConfigTestSupport.loadAll(dir);
        assertEquals(75, LICH.upgradeLimit.get());
        assertEquals(30, LICH.baseMaximumLevel.get());
        assertEquals(0.0, LICH.confiscationChance.get());
        assertEquals(50.0, WEAPON.attackDamageGramPrime.get());
        assertEquals(Collections.singletonList("treasure_hunter"), ModuleConfig.DISABLED_MODULE_TYPES.get());
        // 没改过的照新默认
        assertEquals(6, LICH.minDecryptionProgress.get());
        assertEquals(10, LICH.baseMinimumLevel.get());
        String text = ConfigTestSupport.read(new File(dir, "kuvalich-common.cfg"));
        assertTrue(text.contains("I:upgradeLimit=75"));
        assertTrue(text.contains("D:attackDamageGramPrime=50.0"));
        assertMovedToBackup(dir);

        // 再启动一次不会再迁移，也不会把值改回去
        ConfigTestSupport.loadAll(dir);
        assertEquals(75, LICH.upgradeLimit.get());
    }

    /** 改过的键里有新版已删除的、有超出新范围的：前者丢掉，后者丢掉用新默认，别的照带 */
    @Test
    void legacyModifiedRemovedAndOutOfRange() throws Exception {
        File dir = ConfigTestSupport.newDir();
        ConfigTestSupport.copyLegacy("modified", dir);
        File old = new File(dir, "kuvalich.cfg");
        String text = ConfigTestSupport.read(old)
                .replace("D:shieldBaseMultiplier=0.75", "D:shieldBaseMultiplier=0.9")
                .replace("I:baseMaximumLevel=30", "I:baseMaximumLevel=-4")
                .replace("D:battleBoost=0.07500000298023224", "D:battleBoost=0.10000000149011612");
        // 2.0.0 在 Windows 上写出来是 CRLF
        ConfigTestSupport.write(old, text.replace("\r\n", "\n").replace("\n", "\r\n"));
        ConfigTestSupport.loadAll(dir);
        String common = ConfigTestSupport.read(new File(dir, "kuvalich-common.cfg"));
        assertFalse(common.contains("shieldBaseMultiplier"));
        assertEquals(LICH.baseMaximumLevel.getDefault(), LICH.baseMaximumLevel.get());
        // 2.0.0 里是 float，带过来不要尾数
        assertEquals(0.1, LICH.battleBoost.get());
        assertEquals(75, LICH.upgradeLimit.get());
        assertMovedToBackup(dir);
        String backup = ConfigTestSupport.read(new File(dir, "kuvalich.cfg" + ConfigMigration.BACKUP_SUFFIX));
        assertTrue(backup.contains("D:shieldBaseMultiplier=0.9"), "留底的旧文件要原样");
    }

    @Test
    void tableCoversSharedKeys() {
        assertEquals(90, ConfigMigration.COMMON.rows().size());
        assertEquals(1, ConfigMigration.MODULES.rows().size());
        for (ConfigMigration.Row row : ConfigMigration.COMMON.rows()) {
            assertTrue(ConfigTestSupport.COMMON.getSpec().find(row.newPath) != null, row.key);
        }
        for (ConfigMigration.Row row : ConfigMigration.MODULES.rows()) {
            assertTrue(ConfigTestSupport.MODULES.getSpec().find(row.newPath) != null, row.key);
        }
    }

    private static void assertMovedToBackup(File dir) {
        assertFalse(new File(dir, "kuvalich.cfg").exists());
        assertTrue(new File(dir, "kuvalich.cfg" + ConfigMigration.BACKUP_SUFFIX).isFile());
        assertFalse(new File(dir, "kuvalich/modules.cfg").exists());
        assertTrue(new File(dir, "kuvalich/modules.cfg" + ConfigMigration.BACKUP_SUFFIX).isFile());
    }

    private static void assertAllDefault(ForgeConfigSpec spec) {
        for (ConfigValue<?> v : spec.allValues()) {
            List<String> path = v.getPath();
            assertTrue(Objects.equals(v.get(), v.getDefault()), String.join(".", path) + " = " + v.get());
        }
    }
}
