package pers.roinflam.kuvalich.forge;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import pers.roinflam.kuvalich.config.KuvaConfigs;
import pers.roinflam.kuvalich.config.ModuleConfig;
import pers.roinflam.kuvalich.config.TooltipConfig;
import pers.roinflam.kuvalich.mc112.config.ConfigTracker;
import pers.roinflam.kuvalich.mc112.config.ModConfig;
import pers.roinflam.kuvalich.mc112.config.ModConfigEvent;
import pers.roinflam.kuvalich.mc112.migration.ConfigMigration;
import pers.roinflam.kuvalich.mc112.util.ServerLifecycle;
import pers.roinflam.kuvalich.mc112.util.Sides;

/**
 * 登记三份配置文件，把读、重读原样转给 {@link KuvaConfigs}。
 * <p>
 * 1.12.2：没有文件监视，服务端 tick 每 2 秒看一次 common 和 modules 两份，客户端 tick 看 tooltip 那份；
 * 客户端没开内置服（主菜单、连着远程服）时 common 和 modules 也由客户端看。
 */
public final class ForgeConfigEvents {

    private static final int POLL_TICKS = 40;

    private static int serverTicks;
    private static int clientTicks;

    private ForgeConfigEvents() {
    }

    public static void registerConfigs() {
        ConfigTracker.setListener(ForgeConfigEvents::onModConfigEvent);
        ConfigTracker.register(new ModConfig(ModConfig.Type.COMMON,
                pers.roinflam.kuvalich.config.ModConfig.COMMON_CONFIG, "kuvalich-common.cfg", ConfigMigration.COMMON));
        ConfigTracker.register(new ModConfig(ModConfig.Type.COMMON,
                ModuleConfig.MODULE_CONFIG, "kuvalich-modules.cfg", ConfigMigration.MODULES));
        // 面板显示配置是 CLIENT：专用服上不登记、不生成文件，取值一律是默认值
        if (Sides.isPhysicalClient()) {
            ConfigTracker.register(new ModConfig(ModConfig.Type.CLIENT, TooltipConfig.CLIENT_CONFIG, "kuvalich-tooltip.cfg"));
        }
        MinecraftForge.EVENT_BUS.register(ForgeConfigEvents.class);
        // 1.20.1 的配置在模组构造完才读，客户端入口那时已经挂好监听；这里同样等预初始化全部跑完再读
        ServerLifecycle.listen(FMLPreInitializationEvent.class,
                event -> ConfigTracker.loadAll(Loader.instance().getConfigDir()));
    }

    /** 不等轮询，立刻把三份都重读一遍 */
    public static void reloadNow() {
        ConfigTracker.reloadAll();
    }

    public static void onModConfigEvent(ModConfigEvent event) {
        KuvaConfigs.Kind kind;
        if (event instanceof ModConfigEvent.Loading) {
            kind = KuvaConfigs.Kind.LOADING;
        } else if (event instanceof ModConfigEvent.Reloading) {
            kind = KuvaConfigs.Kind.RELOADING;
        } else {
            kind = KuvaConfigs.Kind.UNLOADING;
        }
        ModConfig config = event.getConfig();
        KuvaConfigs.onConfigEvent(kind, config.getFileName(), config.getType());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ++serverTicks >= POLL_TICKS) {
            serverTicks = 0;
            ConfigTracker.poll(ModConfig.Type.COMMON);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ++clientTicks >= POLL_TICKS) {
            clientTicks = 0;
            ConfigTracker.poll(ModConfig.Type.CLIENT);
            if (FMLCommonHandler.instance().getMinecraftServerInstance() == null) {
                ConfigTracker.poll(ModConfig.Type.COMMON);
            }
        }
    }
}
