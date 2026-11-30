package pers.roinflam.kuvalich.mc112.config;

import net.minecraftforge.fml.relauncher.FMLInjectionData;
import pers.roinflam.kuvalich.config.ModuleConfig;
import pers.roinflam.kuvalich.config.TooltipConfig;
import pers.roinflam.kuvalich.mc112.migration.ConfigMigration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * 三份真配置各登记一次（一份 spec 只能有一个 ModConfig），各条用例拿不同的临时目录调 load。
 */
public final class ConfigTestSupport {

    static final ModConfig COMMON;
    static final ModConfig MODULES;
    static final ModConfig TOOLTIP;

    static {
        try {
            // Configuration 的构造要拿游戏目录算相对路径，测试里没有 FML，自己填一个
            Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
            home.setAccessible(true);
            home.set(null, Files.createTempDirectory("kuvalich-cfg-home").toFile());
        } catch (ReflectiveOperationException | IOException e) {
            throw new ExceptionInInitializerError(e);
        }
        COMMON = new ModConfig(ModConfig.Type.COMMON, pers.roinflam.kuvalich.config.ModConfig.COMMON_CONFIG,
                "kuvalich-common.cfg", ConfigMigration.COMMON);
        MODULES = new ModConfig(ModConfig.Type.COMMON, ModuleConfig.MODULE_CONFIG, "kuvalich-modules.cfg", ConfigMigration.MODULES);
        TOOLTIP = new ModConfig(ModConfig.Type.CLIENT, TooltipConfig.CLIENT_CONFIG, "kuvalich-tooltip.cfg");
    }

    private ConfigTestSupport() {
    }

    static File newDir() throws IOException {
        return Files.createTempDirectory("kuvalich-cfg").toFile();
    }

    static void loadAll(File dir) {
        COMMON.load(dir);
        MODULES.load(dir);
        TOOLTIP.load(dir);
    }

    /** 别的包的测试要改配置值（ConfigValue.set 要求已经绑上文件）时，用默认值载一份临时的 */
    public static void loadDefaults() throws IOException {
        loadAll(newDir());
    }

    /** 测试资源 legacy/&lt;样本&gt;/ 下的 kuvalich.cfg 和 kuvalich/modules.cfg 拷进配置目录 */
    static void copyLegacy(String sample, File dir) throws IOException {
        copy("legacy/" + sample + "/kuvalich.cfg", new File(dir, "kuvalich.cfg"));
        copy("legacy/" + sample + "/kuvalich/modules.cfg", new File(dir, "kuvalich/modules.cfg"));
    }

    static void copy(String resource, File target) throws IOException {
        target.getParentFile().mkdirs();
        try (InputStream in = ConfigTestSupport.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("缺测试资源 " + resource);
            }
            Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    static void write(File file, String text) throws IOException {
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }
}
