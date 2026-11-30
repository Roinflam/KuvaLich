package pers.roinflam.kuvalich.mc112.migration;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pers.roinflam.kuvalich.mc112.config.ModConfig;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 2.0.0 的旧配置带到新文件：新文件第一次生成、旧文件还在时跑一次。
 * <p>
 * 两边同名的键里，旧值和 2.0.0 的默认值不同（玩家改过）才带过来，没改过的用新默认；带过来的值由
 * {@link ModConfig} 按新范围再判一次，不合格的丢掉、记日志。新版没有的键不管。新文件写好后旧文件改名留底。
 * <p>
 * 2.0.0 的默认值照它生成的 {@code kuvalich.cfg} 原样抄（float 字段写出来带尾数，比较时按 float 比）。
 */
public final class ConfigMigration implements ModConfig.LegacyImport {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");

    public static final String BACKUP_SUFFIX = ".2.0.0.bak";

    public static final ConfigMigration COMMON = new ConfigMigration("kuvalich.cfg", Arrays.asList(
            row("general.kuva lich system", "baseMaximumLevel", 'I', "25", "kuva_lich.baseMaximumLevel"),
            row("general.kuva lich system", "baseMinimumLevel", 'I', "5", "kuva_lich.baseMinimumLevel"),
            row("general.kuva lich system", "battleBoost", 'F', "0.07500000298023224", "kuva_lich.battleBoost"),
            row("general.kuva lich system", "benchmarkLevel", 'I', "45", "kuva_lich.benchmarkLevel"),
            row("general.kuva lich system", "confiscationChance", 'D', "1.0", "kuva_lich.confiscationChance"),
            row("general.kuva lich system", "damageDisplay", 'B', "false", "kuva_lich.damageDisplay"),
            row("general.kuva lich system", "enableDetailedLogging", 'B', "false", "kuva_lich.enableDetailedLogging"),
            row("general.kuva lich system", "firstStage", 'I', "60", "kuva_lich.firstStage"),
            row("general.kuva lich system", "increaseDamage", 'F', "0.25", "kuva_lich.increaseDamage"),
            row("general.kuva lich system", "kuvaLichMaxSpawnCount", 'I', "1", "kuva_lich.kuvaLichMaxSpawnCount"),
            row("general.kuva lich system", "kuvaLichMinSpawnCount", 'I', "1", "kuva_lich.kuvaLichMinSpawnCount"),
            row("general.kuva lich system", "kuvaLichSpawnWeight", 'I', "5", "kuva_lich.kuvaLichSpawnWeight"),
            row("general.kuva lich system", "kuvaSlaveMaxSpawnCount", 'I', "3", "kuva_lich.kuvaSlaveMaxSpawnCount"),
            row("general.kuva lich system", "kuvaSlaveMinSpawnCount", 'I', "1", "kuva_lich.kuvaSlaveMinSpawnCount"),
            row("general.kuva lich system", "kuvaSlaveSpawnWeight", 'I', "10", "kuva_lich.kuvaSlaveSpawnWeight"),
            row("general.kuva lich system", "masterPotionMultiplier", 'D', "5.0", "kuva_lich.masterPotionMultiplier"),
            row("general.kuva lich system", "maxDecryptionProgress", 'I', "5", "kuva_lich.maxDecryptionProgress"),
            row("general.kuva lich system", "maxStacksArmor", 'I', "20", "kuva_lich.maxStacksArmor"),
            row("general.kuva lich system", "maxStacksAttackRange", 'I', "5", "kuva_lich.maxStacksAttackRange"),
            row("general.kuva lich system", "maxStacksAttackSpeed", 'I', "5", "kuva_lich.maxStacksAttackSpeed"),
            row("general.kuva lich system", "maxStacksBaseDamage", 'I', "20", "kuva_lich.maxStacksBaseDamage"),
            row("general.kuva lich system", "maxStacksBurstingRadius", 'I', "5", "kuva_lich.maxStacksBurstingRadius"),
            row("general.kuva lich system", "maxStacksDiggingSpeed", 'I', "20", "kuva_lich.maxStacksDiggingSpeed"),
            row("general.kuva lich system", "maxStacksElectricProtection", 'I', "20", "kuva_lich.maxStacksElectricProtection"),
            row("general.kuva lich system", "maxStacksFireProtection", 'I', "20", "kuva_lich.maxStacksFireProtection"),
            row("general.kuva lich system", "maxStacksFiringRate", 'I', "10", "kuva_lich.maxStacksFiringRate"),
            row("general.kuva lich system", "maxStacksHealth", 'I', "20", "kuva_lich.maxStacksHealth"),
            row("general.kuva lich system", "maxStacksHomologousProtection", 'I', "20", "kuva_lich.maxStacksHomologousProtection"),
            row("general.kuva lich system", "maxStacksItemDropMultiplier", 'I', "20", "kuva_lich.maxStacksItemDropMultiplier"),
            row("general.kuva lich system", "maxStacksMeleeCritMult", 'I', "4", "kuva_lich.maxStacksMeleeCritMult"),
            row("general.kuva lich system", "maxStacksMultishot", 'I', "5", "kuva_lich.maxStacksMultishot"),
            row("general.kuva lich system", "maxStacksResponseRate", 'I', "20", "kuva_lich.maxStacksResponseRate"),
            row("general.kuva lich system", "maxStacksShield", 'I', "20", "kuva_lich.maxStacksShield"),
            row("general.kuva lich system", "maxStacksShieldRecoveryDelay", 'I', "20", "kuva_lich.maxStacksShieldRecoveryDelay"),
            row("general.kuva lich system", "maxStacksShieldRecoveryRate", 'I', "20", "kuva_lich.maxStacksShieldRecoveryRate"),
            row("general.kuva lich system", "maxStacksSprintSpeed", 'I', "20", "kuva_lich.maxStacksSprintSpeed"),
            row("general.kuva lich system", "maxStacksTriggerChance", 'I', "4", "kuva_lich.maxStacksTriggerChance"),
            row("general.kuva lich system", "maximumLevel", 'I', "60", "kuva_lich.maximumLevel"),
            row("general.kuva lich system", "maximumLevelCapIncrease", 'I', "6", "kuva_lich.maximumLevelCapIncrease"),
            row("general.kuva lich system", "minDecryptionProgress", 'I', "3", "kuva_lich.minDecryptionProgress"),
            row("general.kuva lich system", "minimumLevel", 'I', "25", "kuva_lich.minimumLevel"),
            row("general.kuva lich system", "minimumLevelCapIncrease", 'I', "3", "kuva_lich.minimumLevelCapIncrease"),
            row("general.kuva lich system", "reducedDamage", 'F', "0.10000000149011612", "kuva_lich.reducedDamage"),
            row("general.kuva lich system", "requiemUltimatumDropChance", 'D', "25.0", "kuva_lich.requiemUltimatumDropChance"),
            row("general.kuva lich system", "secondStage", 'I', "84", "kuva_lich.secondStage"),
            row("general.kuva lich system", "thirdStage", 'I', "120", "kuva_lich.thirdStage"),
            row("general.kuva lich system", "upgradeLimit", 'I', "60", "kuva_lich.upgradeLimit"),
            row("general.kuva lich system", "upgradeMultiplier", 'D', "0.1", "kuva_lich.upgradeMultiplier"),
            row("general.kuva lich system", "warframeStackDecayTicks", 'I', "400", "kuva_lich.warframeStackDecayTicks"),
            row("general.kuva lich system", "weaponStackDecayTicks", 'I', "200", "kuva_lich.weaponStackDecayTicks"),
            row("general.kuva weapon attributes", "attackDamageArcaTitron", 'D', "38.0", "kuva_weapon.attackDamageArcaTitron"),
            row("general.kuva weapon attributes", "attackDamageCaustacyst", 'D', "28.0", "kuva_weapon.attackDamageCaustacyst"),
            row("general.kuva weapon attributes", "attackDamageDestrezaPrime", 'D', "24.0", "kuva_weapon.attackDamageDestrezaPrime"),
            row("general.kuva weapon attributes", "attackDamageGramPrime", 'D', "46.0", "kuva_weapon.attackDamageGramPrime"),
            row("general.kuva weapon attributes", "attackDamageGuandaoPrime", 'D', "16.0", "kuva_weapon.attackDamageGuandaoPrime"),
            row("general.kuva weapon attributes", "attackDamageKuvaShildeg", 'D', "44.0", "kuva_weapon.attackDamageKuvaShildeg"),
            row("general.kuva weapon attributes", "attackDamageMachete", 'D', "32.0", "kuva_weapon.attackDamageMachete"),
            row("general.kuva weapon attributes", "attackDamageParacesis", 'D', "34.0", "kuva_weapon.attackDamageParacesis"),
            row("general.kuva weapon attributes", "attackDamagePennant", 'D', "28.0", "kuva_weapon.attackDamagePennant"),
            row("general.kuva weapon attributes", "attackDamagePrismaVeritux", 'D', "100.0", "kuva_weapon.attackDamagePrismaVeritux"),
            row("general.kuva weapon attributes", "attackDamageReaperPrime", 'D', "18.0", "kuva_weapon.attackDamageReaperPrime"),
            row("general.kuva weapon attributes", "attackDamageSanctiMagistar", 'D', "36.0", "kuva_weapon.attackDamageSanctiMagistar"),
            row("general.kuva weapon attributes", "attackDamageVitrica", 'D', "50.0", "kuva_weapon.attackDamageVitrica"),
            row("general.kuva weapon attributes", "attackSpeedArcaTitron", 'D', "0.75", "kuva_weapon.attackSpeedArcaTitron"),
            row("general.kuva weapon attributes", "attackSpeedCaustacyst", 'D', "1.3", "kuva_weapon.attackSpeedCaustacyst"),
            row("general.kuva weapon attributes", "attackSpeedDestrezaPrime", 'D', "1.4", "kuva_weapon.attackSpeedDestrezaPrime"),
            row("general.kuva weapon attributes", "attackSpeedGramPrime", 'D', "0.7", "kuva_weapon.attackSpeedGramPrime"),
            row("general.kuva weapon attributes", "attackSpeedGuandaoPrime", 'D', "2.0", "kuva_weapon.attackSpeedGuandaoPrime"),
            row("general.kuva weapon attributes", "attackSpeedKuvaShildeg", 'D', "0.7", "kuva_weapon.attackSpeedKuvaShildeg"),
            row("general.kuva weapon attributes", "attackSpeedMachete", 'D', "1.55", "kuva_weapon.attackSpeedMachete"),
            row("general.kuva weapon attributes", "attackSpeedParacesis", 'D', "0.9", "kuva_weapon.attackSpeedParacesis"),
            row("general.kuva weapon attributes", "attackSpeedPennant", 'D', "1.1", "kuva_weapon.attackSpeedPennant"),
            row("general.kuva weapon attributes", "attackSpeedPrismaVeritux", 'D', "0.45", "kuva_weapon.attackSpeedPrismaVeritux"),
            row("general.kuva weapon attributes", "attackSpeedReaperPrime", 'D', "1.75", "kuva_weapon.attackSpeedReaperPrime"),
            row("general.kuva weapon attributes", "attackSpeedSanctiMagistar", 'D', "0.85", "kuva_weapon.attackSpeedSanctiMagistar"),
            row("general.kuva weapon attributes", "attackSpeedVitrica", 'D', "0.65", "kuva_weapon.attackSpeedVitrica"),
            row("general.kuva weapon attributes", "attributeMultiplier", 'D', "1.5", "kuva_weapon.attributeMultiplier"),
            row("general.kuva weapon attributes", "movementSpeedArcaTitron", 'D', "-0.15", "kuva_weapon.movementSpeedArcaTitron"),
            row("general.kuva weapon attributes", "movementSpeedCaustacyst", 'D', "0.125", "kuva_weapon.movementSpeedCaustacyst"),
            row("general.kuva weapon attributes", "movementSpeedDestrezaPrime", 'D', "0.125", "kuva_weapon.movementSpeedDestrezaPrime"),
            row("general.kuva weapon attributes", "movementSpeedGramPrime", 'D', "-0.15", "kuva_weapon.movementSpeedGramPrime"),
            row("general.kuva weapon attributes", "movementSpeedGuandaoPrime", 'D', "0.075", "kuva_weapon.movementSpeedGuandaoPrime"),
            row("general.kuva weapon attributes", "movementSpeedKuvaShildeg", 'D', "-0.2", "kuva_weapon.movementSpeedKuvaShildeg"),
            row("general.kuva weapon attributes", "movementSpeedMachete", 'D', "0.025", "kuva_weapon.movementSpeedMachete"),
            row("general.kuva weapon attributes", "movementSpeedParacesis", 'D', "-0.1", "kuva_weapon.movementSpeedParacesis"),
            row("general.kuva weapon attributes", "movementSpeedPennant", 'D', "0.025", "kuva_weapon.movementSpeedPennant"),
            row("general.kuva weapon attributes", "movementSpeedPrismaVeritux", 'D', "-0.6", "kuva_weapon.movementSpeedPrismaVeritux"),
            row("general.kuva weapon attributes", "movementSpeedReaperPrime", 'D', "0.05", "kuva_weapon.movementSpeedReaperPrime"),
            row("general.kuva weapon attributes", "movementSpeedSanctiMagistar", 'D', "-0.075", "kuva_weapon.movementSpeedSanctiMagistar"),
            row("general.kuva weapon attributes", "movementSpeedVitrica", 'D', "-0.2", "kuva_weapon.movementSpeedVitrica")
    ));

    public static final ConfigMigration MODULES = new ConfigMigration("kuvalich/modules.cfg", Arrays.asList(
            row("general", "disabledModuleTypes", 'S', new String[]{}, "modules.disabledModuleTypes")
    ));

    private final String oldFile;
    private final List<Row> rows;

    private ConfigMigration(String oldFile, List<Row> rows) {
        this.oldFile = oldFile;
        this.rows = Collections.unmodifiableList(rows);
    }

    public String oldFile() {
        return oldFile;
    }

    public List<Row> rows() {
        return rows;
    }

    @Nullable
    @Override
    public Map<List<String>, Object> read(File configDir) throws IOException {
        File file = new File(configDir, oldFile);
        if (!file.isFile()) {
            return null;
        }
        Map<String, Object> old = parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        Map<List<String>, Object> out = new LinkedHashMap<>();
        for (Row row : rows) {
            Object value = old.get(row.oldCategory + "/" + row.key);
            if (value != null && row.changed(value)) {
                out.put(row.newPath, row.carry(value));
            }
        }
        LOGGER.info("读到 2.0.0 的旧配置 {}：{} 项改过，沿用；其余用新默认值", file, out.size());
        return out;
    }

    @Override
    public void done(File configDir) {
        File file = new File(configDir, oldFile);
        if (!file.isFile()) {
            return;
        }
        File target = new File(file.getPath() + BACKUP_SUFFIX);
        for (int i = 1; target.exists(); i++) {
            target = new File(file.getPath() + BACKUP_SUFFIX + "." + i);
        }
        if (file.renameTo(target)) {
            LOGGER.info("旧配置 {} 已改名为 {}", file.getName(), target.getName());
        } else {
            LOGGER.warn("旧配置 {} 改名失败，下次启动不会再迁移（新文件已存在）", file);
        }
    }

    /**
     * 读 Forge 1.12.2 {@code Configuration} 的文件格式，只读不写；读坏了直接抛，旧文件原样留着。
     * 键是「小写的限定分类名/键名」，值是标量的字符串或列表的 String[]。
     */
    static Map<String, Object> parse(String text) throws IOException {
        Map<String, Object> out = new HashMap<>();
        List<String> cats = new ArrayList<>();
        String[] lines = text.split("\r?\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String s = lines[i].trim();
            if (s.isEmpty() || s.startsWith("#")) {
                continue;
            }
            if (s.endsWith("{")) {
                cats.add(unquote(s.substring(0, s.length() - 1).trim()).toLowerCase(Locale.ENGLISH));
                continue;
            }
            if (s.equals("}")) {
                if (cats.isEmpty()) {
                    throw new IOException("多余的 } 在第 " + (i + 1) + " 行");
                }
                cats.remove(cats.size() - 1);
                continue;
            }
            int colon = s.indexOf(':');
            if (colon != 1) {
                throw new IOException("看不懂第 " + (i + 1) + " 行: " + s);
            }
            String rest = s.substring(2);
            String cat = String.join(".", cats);
            if (rest.endsWith("<")) {
                String key = unquote(rest.substring(0, rest.length() - 1).trim());
                List<String> values = new ArrayList<>();
                for (i++; i < lines.length && !lines[i].trim().equals(">"); i++) {
                    values.add(lines[i].trim());
                }
                if (i >= lines.length) {
                    throw new IOException("列表 " + key + " 没有结尾");
                }
                out.put(cat + "/" + key, values.toArray(new String[0]));
            } else {
                int eq = rest.indexOf('=');
                if (eq < 0) {
                    throw new IOException("看不懂第 " + (i + 1) + " 行: " + s);
                }
                out.put(cat + "/" + unquote(rest.substring(0, eq).trim()), rest.substring(eq + 1));
            }
        }
        return out;
    }

    private static String unquote(String s) {
        return s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
    }

    private static Row row(String oldCategory, String key, char type, Object oldDefault, String newPath) {
        return new Row(oldCategory, key, type, oldDefault, newPath);
    }

    public static final class Row {
        public final String oldCategory;
        public final String key;
        /** B / I / D / S（列表）；F 是 2.0.0 里的 float 字段 */
        public final char type;
        public final Object oldDefault;
        public final List<String> newPath;

        Row(String oldCategory, String key, char type, Object oldDefault, String newPath) {
            this.oldCategory = oldCategory;
            this.key = key;
            this.type = type;
            this.oldDefault = oldDefault;
            this.newPath = Collections.unmodifiableList(Arrays.asList(newPath.split("\\.")));
        }

        boolean changed(Object value) {
            if (oldDefault instanceof String[]) {
                if (!(value instanceof String[])) {
                    return true;
                }
                return !Arrays.equals(trim((String[]) value), trim((String[]) oldDefault));
            }
            if (!(value instanceof String)) {
                return true;
            }
            String v = ((String) value).trim();
            String d = (String) oldDefault;
            try {
                switch (type) {
                    case 'B':
                        return Boolean.parseBoolean(v) != Boolean.parseBoolean(d) || !(v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false"));
                    case 'I':
                        return Long.parseLong(v) != Long.parseLong(d);
                    case 'F':
                        return (float) Double.parseDouble(v) != (float) Double.parseDouble(d);
                    case 'D':
                        return Double.parseDouble(v) != Double.parseDouble(d);
                    default:
                        return !v.equals(d);
                }
            } catch (NumberFormatException e) {
                // 写坏了的值也当改过，交给新范围去判（判不过就用新默认）
                return true;
            }
        }

        Object carry(Object value) {
            if (value instanceof String[]) {
                return trim((String[]) value);
            }
            String v = ((String) value).trim();
            if (type == 'F') {
                try {
                    // 2.0.0 实际用的是 float，写回文件时带出来的尾数不要
                    return Float.toString((float) Double.parseDouble(v));
                } catch (NumberFormatException ignored) {
                }
            }
            return v;
        }

        private static String[] trim(String[] values) {
            String[] out = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                out[i] = values[i].trim();
            }
            return out;
        }
    }
}
