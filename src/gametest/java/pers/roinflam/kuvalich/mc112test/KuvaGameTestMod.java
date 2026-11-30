package pers.roinflam.kuvalich.mc112test;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;

/**
 * 测试台本身是一个只在 gametest 源码集里的小模组，不进发布 jar。
 * 不带 {@code -Dkuvalich.gametest=true} 启动时什么都不做。
 */
@Mod(modid = KuvaGameTestMod.MODID, name = "KuvaLich GameTest", version = "1.0", acceptableRemoteVersions = "*")
public final class KuvaGameTestMod {
    public static final String MODID = "kuvalichgametest";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (GameTestRunner.ENABLED) {
            GameTestRunner.collectHolders(event.getAsmData());
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        if (GameTestRunner.ENABLED) {
            GameTestRunner.prepareTestWorld();
        }
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        if (GameTestRunner.ENABLED) {
            GameTestRunner.start();
        }
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        if (GameTestRunner.ENABLED) {
            GameTestRunner.stopped();
        }
    }
}
