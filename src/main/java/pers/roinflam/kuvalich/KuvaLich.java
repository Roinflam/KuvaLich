package pers.roinflam.kuvalich;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkCheckHandler;
import net.minecraftforge.fml.relauncher.Side;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.forge.ForgeConfigEvents;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformRegistry;
import pers.roinflam.kuvalich.forge.platform.ForgeSpawnRules;
import pers.roinflam.kuvalich.init.KuvaSpawnRules;
import pers.roinflam.kuvalich.mc112.command.CommandBuildContext;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.mc112.util.ServerLifecycle;
import pers.roinflam.kuvalich.scan.KuvaSubscribers;
import pers.roinflam.kuvalich.scan.SubscriberSide;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;
import software.bernie.geckolib3.GeckoLib;

import java.util.Map;

/**
 * 赤毒玄骸模组主类
 * Kuva Lich Mod Main Class
 *
 * @author RoinFlam
 */
@Mod(modid = Reference.MOD_ID, name = Reference.NAME, useMetadata = true,
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:mixinbooter@[11.18,);required-after:geckolib3;after:baubles",
        guiFactory = "pers.roinflam.kuvalich.mc112.config.ConfigGuiFactory")
@Mod.EventBusSubscriber(modid = Reference.MOD_ID)
public class KuvaLich {

    /** 模组实例 / Mod instance */
    @Mod.Instance(Reference.MOD_ID)
    public static KuvaLich instance;

    // 各个生命周期事件处理完自己的，最后都转给 ServerLifecycle，别的地方要挂这些时刻就去那里登记
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        GeckoLib.initialize();
        ForgeConfigEvents.registerConfigs();

        // 转发要赶在别的模组之前登记到 Forge 总线；客户端那份由客户端入口自己先登记
        pers.roinflam.kuvalich.forge.forward.Forwarders.register(MinecraftForge.EVENT_BUS);
        if (isClient()) {
            pers.roinflam.kuvalich.forge.ForgeClientEntry.init();
        }

        // 叠堆判定要在菜单类型声明之前注入
        pers.roinflam.kuvalich.inventory.KuvaItemHandler.setCapsCompatibility((a, b) -> a.areCapsCompatible(b));
        // 引用 Baubles 类型的类留在这边，没装时不注入，那个类连加载都不会发生
        if (Loader.isModLoaded("baubles")) {
            pers.roinflam.kuvalich.compat.curios.CuriosCompat.setAccessor(
                    pers.roinflam.kuvalich.compat.baubles.BaublesAccessor::getEquippedCurios);
        }

        CapabilityRegistryHandler.registerCapabilities();
        pers.roinflam.kuvalich.mc112.menu.KuvaGuiHandler.register(this);
        KuvaLichCommon.init();
        ForgePlatformRegistry.attach(MinecraftForge.EVENT_BUS);

        // 照构建时生成的订阅清单把订阅类登记到本模组总线：先两端的，客户端再登记仅客户端的
        int subscribers = KuvaSubscribers.register(SubscriberSide.BOTH, KuvaBus::register).size();
        if (isClient()) {
            subscribers += KuvaSubscribers.register(SubscriberSide.CLIENT, KuvaBus::register).size();
        }
        // 留在这边的订阅类不在 common 的清单里，自己登记；同一档里的先后看 order，不看登记先后
        KuvaBus.register(CapabilityRegistryHandler.class);
        subscribers++;
        LogUtil.debug("事件订阅类登记完成，共 " + subscribers + " 个");

        ServerLifecycle.post(event);
        LogUtil.info("赤毒玄骸模组预初始化完成");
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        LogUtil.info("赤毒玄骸模组开始通用设置...");
        try {
            KuvaLichCommon.setup();
            // 实体此时已经注册完
            KuvaSpawnRules.register(ForgeSpawnRules.sink());
            // 首次进服发指南。这个监听一直是这时才挂上 Forge 总线的，不进本模组总线
            MinecraftForge.EVENT_BUS.register(new pers.roinflam.kuvalich.event.BookGiveHandler());
        } catch (RuntimeException e) {
            LogUtil.error("赤毒玄骸模组通用设置失败", e);
            throw e;
        }
        ServerLifecycle.post(event);
        LogUtil.info("赤毒玄骸模组通用设置完成");
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        ServerLifecycle.post(event);
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        ServerLifecycle.post(event);
    }

    @Mod.EventHandler
    public void serverAboutToStart(FMLServerAboutToStartEvent event) {
        ServerLifecycle.post(event);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        Commands commands = new Commands(Commands.CommandSelection.of(event.getServer().isDedicatedServer()));
        KuvaBus.post(new RegisterCommandsEvent(commands.getDispatcher(), commands.getSelection(),
                CommandBuildContext.INSTANCE));
        commands.registerTo(event);
        ServerLifecycle.post(event);
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        ServerLifecycle.post(event);
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        ServerLifecycle.post(event);
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        ServerLifecycle.post(event);
    }

    // 握手时比对方的版本，规则在 ForgePlatformNetwork.acceptsRemote
    @NetworkCheckHandler
    public boolean checkRemote(Map<String, String> mods, Side remoteSide) {
        return pers.roinflam.kuvalich.forge.platform.ForgePlatformNetwork.acceptsRemote(mods, remoteSide);
    }

    // 本模组的注册名一个都没删过；万一缺了只记日志，不让专用服停在控制台等确认
    @SubscribeEvent
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void onMissingMappings(RegistryEvent.MissingMappings event) {
        for (Object o : event.getAllMappings()) {
            RegistryEvent.MissingMappings.Mapping mapping = (RegistryEvent.MissingMappings.Mapping) o;
            if (Reference.MOD_ID.equals(mapping.key.getResourceDomain())) {
                LogUtil.warn("存档里有本模组已不存在的注册项：" + event.getName() + " / " + mapping.key);
                mapping.warn();
            }
        }
    }

    private static boolean isClient() {
        return FMLCommonHandler.instance().getSide().isClient();
    }
}
