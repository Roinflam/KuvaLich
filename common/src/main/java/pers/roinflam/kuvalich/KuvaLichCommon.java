package pers.roinflam.kuvalich;

import pers.roinflam.kuvalich.base.item.AbstractModule;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.config.custom.CustomModuleManager;
import pers.roinflam.kuvalich.init.*;
import pers.roinflam.kuvalich.nemesis.LichComms;
import pers.roinflam.kuvalich.network.ElementEffectNetwork;
import pers.roinflam.kuvalich.network.NetworkRegistryHandler;
import pers.roinflam.kuvalich.utils.LogUtil;

import java.util.Timer;
import java.util.TimerTask;

/**
 * 两个加载器共用的启动步骤，平台入口按各自的时机调。
 */
public final class KuvaLichCommon {

    private KuvaLichCommon() {
    }

    /**
     * 构造期调，在平台注册器挂上之前。逐个加载注册类，让它们把内容声明进平台注册器。
     * 先后照旧：声音、粒子的原始 id 会进网络包，同一注册表里的先后不能变。
     */
    public static void init() {
        KuvaLichBlocks.init();
        KuvaLichSounds.init();
        KuvaLichParticles.init();
        KuvaLichItems.init();
        KuvaLichEnchantments.init();
        KuvaLichEntities.init();
        KuvaLichMenuTypes.init();
        KuvaLichCreativeTabs.init();
        // 换身事件由 common 的 restoreFrom 注入发，两个加载器自己的都不转
        KuvaBus.provide(PlayerEvent.Clone.class);
    }

    /** 通用设置，在主线程上调一次。 */
    public static void setup() {
        NetworkRegistryHandler.register();
        LogUtil.debug("网络系统初始化成功");

        CustomModuleManager.getInstance().initialize();

        Timer cacheCleanerTimer = new Timer("KuvaLich-Cache-Cleaner", true);
        cacheCleanerTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                try {
                    AbstractModule.cleanExpiredCache();
                    LogUtil.debug("缓存清理完成");
                } catch (Exception e) {
                    LogUtil.error("缓存清理失败", e);
                }
            }
        }, 300000, 300000);

        ElementEffectNetwork.registerPackets();
        LichComms.installTransportResolver();
    }
}
