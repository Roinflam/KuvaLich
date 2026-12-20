package pers.roinflam.kuvalich.compat.tacz;

import net.minecraftforge.fml.loading.FMLPaths;
import pers.roinflam.kuvalich.utils.LogUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Properties;

public final class KuvaPackInstaller {
    private static final String FILE = "kuvalich-bundled.zip";
    private static final String KEY = "enableBundledGunPack";

    private KuvaPackInstaller() {
    }

    public static boolean install() {
        try {
            return sync(FMLPaths.CONFIGDIR.get(), FMLPaths.GAMEDIR.get().resolve("tacz"));
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            LogUtil.error("Could not prepare the Kuva Lich gun pack", e);
            return false;
        }
    }

    static boolean sync(Path config, Path packs) throws IOException {
        Path options = config.resolve("kuvalich-tacz.properties");
        Files.createDirectories(config);
        if (Files.notExists(options)) {
            Files.writeString(options, """
                    # Set to false on both client and server to disable the bundled pack. Restart to apply.
                    # 两端设为 false 后重启，停用自带枪包。自定义过的文件不会自动覆盖或停用。
                    enableBundledGunPack=true
                    """, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        }
        Properties settings = new Properties();
        try (Reader reader = Files.newBufferedReader(options, StandardCharsets.UTF_8)) {
            settings.load(reader);
        }
        boolean enabled = Boolean.parseBoolean(settings.getProperty(KEY, "true").trim());
        Path active = packs.resolve(FILE);
        Path stamp = packs.resolve("." + FILE + ".sha256");
        String previous = regular(stamp) ? Files.readString(stamp).trim() : "";

        // 只管理上一次原样释放的包。改过的同名文件交给玩家自行处理。
        if (Files.exists(active, LinkOption.NOFOLLOW_LINKS)) {
            if (!regular(active) || !digest(active).equals(previous)) {
                LogUtil.warn("Leaving a custom gun pack untouched: " + active);
                return enabled;
            }
            if (!enabled) {
                // 同名备份可能已被改过，单独保留，不阻止本次停用。
                Path saved = backupPath(packs, 0);
                for (int n = 1; Files.exists(saved, LinkOption.NOFOLLOW_LINKS); n++) {
                    saved = backupPath(packs, n);
                }
                Files.move(active, saved);
                return false;
            }
        }
        if (!enabled) {
            return false;
        }
        try (InputStream resource = KuvaPackInstaller.class.getResourceAsStream("/kuvalich-tacz.pack")) {
            if (resource == null) {
                throw new IOException("Missing bundled TaCZ resources");
            }
            byte[] data = resource.readAllBytes();
            String expected = HexFormat.of().formatHex(sha256().digest(data));
            if (regular(active) && previous.equals(expected)) {
                return true;
            }
            Files.createDirectories(packs);
            if (Files.exists(stamp, LinkOption.NOFOLLOW_LINKS) && !regular(stamp)) {
                throw new IOException("Invalid gun pack tracking file");
            }
            if (Files.notExists(active, LinkOption.NOFOLLOW_LINKS) && !previous.isEmpty()) {
                Path backup = managedBackup(packs, previous);
                if (backup != null) {
                    Files.move(backup, active);
                    if (previous.equals(expected)) return true;
                }
            }
            replace(active, data);
            replace(stamp, expected.getBytes(StandardCharsets.US_ASCII));
            return true;
        }
    }

    private static Path backupPath(Path packs, int n) {
        return packs.resolve(FILE + (n == 0 ? "" : "." + n) + ".disabled");
    }

    private static Path managedBackup(Path packs, String previous) throws IOException {
        for (int n = 0; ; n++) {
            Path backup = backupPath(packs, n);
            if (!Files.exists(backup, LinkOption.NOFOLLOW_LINKS)) return null;
            if (regular(backup) && digest(backup).equals(previous)) return backup;
        }
    }

    private static void replace(Path file, byte[] bytes) throws IOException {
        Path tmp = Files.createTempFile(file.getParent(), ".kuvalich-", ".tmp");
        try {
            Files.write(tmp, bytes);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static boolean regular(Path path) {
        return Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS);
    }

    private static String digest(Path path) throws IOException {
        MessageDigest digest = sha256();
        try (InputStream in = Files.newInputStream(path)) {
            byte[] block = new byte[8192];
            int count;
            while ((count = in.read(block)) != -1) {
                digest.update(block, 0, count);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
