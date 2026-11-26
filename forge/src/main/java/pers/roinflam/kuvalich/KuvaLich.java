package pers.roinflam.kuvalich;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.simple.SimpleChannel;

import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.capability.CapabilityRegistryHandler;
import pers.roinflam.kuvalich.config.ClothConfigScreen;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.config.ModuleConfig;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformRegistry;
import pers.roinflam.kuvalich.forge.platform.ForgeSpawnRules;
import pers.roinflam.kuvalich.init.KuvaAttributes;
import pers.roinflam.kuvalich.init.KuvaLichBiomeModifierSerializers;
import pers.roinflam.kuvalich.init.KuvaLichLootModifiers;
import pers.roinflam.kuvalich.init.KuvaSpawnRules;
import pers.roinflam.kuvalich.network.NetworkRegistryHandler;
import pers.roinflam.kuvalich.scan.KuvaSubscribers;
import pers.roinflam.kuvalich.scan.SubscriberSide;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

/**
 * 赤毒玄骸模组主类
 * Kuva Lich Mod Main Class
 *
 * @author RoinFlam
 */
@Mod(Reference.MOD_ID)
public class KuvaLich {

    /** 模组实例 / Mod instance */
    public static KuvaLich instance;

    /** 网络通道（通过 NetworkRegistryHandler 获取）/ Network channel */
    public static SimpleChannel network;

    public KuvaLich() {
        instance = this;

        // 获取模组事件总线
        // Get mod event bus
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // 转发必须在构造期登记：注解订阅类在构造返回后才由 FML 登记，挪到 setup 会排到别的模组后面
        pers.roinflam.kuvalich.forge.forward.Forwarders.register(modEventBus);
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
            pers.roinflam.kuvalich.forge.forward.client.ClientForwarders.register();
            pers.roinflam.kuvalich.client.network.KuvaClientPackets.register();
        }

        // 叠堆判定要在菜单类型声明之前注入
        pers.roinflam.kuvalich.inventory.KuvaItemHandler.setCapsCompatibility((a, b) -> a.areCapsCompatible(b));
        KuvaLichCommon.init();
        ForgePlatformRegistry.attach(modEventBus);
        KuvaLichLootModifiers.LOOT_MODIFIERS.register(modEventBus);
        KuvaLichBiomeModifierSerializers.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::clientSetup);
        modEventBus.addListener(KuvaLich::onEntityAttributeCreation);
        modEventBus.addListener(KuvaLich::onSpawnPlacementRegister);

        // 注册配置文件
        // Register config files
        ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.COMMON,
                ModConfig.COMMON_CONFIG, "kuvalich-common.toml");
        ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.COMMON,
                ModuleConfig.MODULE_CONFIG, "kuvalich-modules.toml");

        // 面板显示配置：注册为 CLIENT 而不是 COMMON。
        //    这些全是观感项，不该被服务端的 toml 左右，也不该出现在服务端的配置目录里。
        ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.CLIENT,
                pers.roinflam.kuvalich.config.TooltipConfig.CLIENT_CONFIG, "kuvalich-tooltip.toml");

        // 注册配置屏幕
        // Register config screen
        // Cloth Config 是可选依赖：没装时不注册，否则玩家在模组列表点"配置"会直接 NoClassDefFoundError 崩溃
        if (ModList.get().isLoaded("cloth_config")) {
            ModLoadingContext.get().registerExtensionPoint(
                    ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory(
                            (minecraft, screen) -> ClothConfigScreen.createConfigScreen(screen)
                    )
            );
        } else {
            LogUtil.info("未检测到 Cloth Config，跳过配置界面注册（可直接编辑 config/kuvalich-*.toml）");
        }

        modEventBus.addListener(CapabilityRegistryHandler::registerCapabilities);

        // 照构建时生成的订阅清单把订阅类登记到本模组总线：先两端的，客户端再登记仅客户端的。
        // 放在构造函数最后，和 FML 按注解登记订阅类的时机一样（模组实例建好之后）
        int subscribers = KuvaSubscribers.register(SubscriberSide.BOTH, KuvaBus::register).size();
        if (FMLEnvironment.dist.isClient()) {
            subscribers += KuvaSubscribers.register(SubscriberSide.CLIENT, KuvaBus::register).size();
        }
        LogUtil.debug("事件订阅类登记完成，共 " + subscribers + " 个");

        LogUtil.info("赤毒玄骸模组构造函数执行完成");
    }

    /**
     * 通用设置阶段（客户端和服务端均执行）
     * Common setup phase (executed on both sides)
     */
    private void commonSetup(final FMLCommonSetupEvent event) {
        LogUtil.info("赤毒玄骸模组开始通用设置...");

        event.enqueueWork(() -> {
            try {
                KuvaLichCommon.setup();
                network = NetworkRegistryHandler.getChannel();

                // TACZ 不在时不碰兼容处理器的类，免得类加载失败；mixin 那边的配置 defaultRequire=0，缺了静默跳过
                if (ModList.get().isLoaded("tacz")) {
                    MinecraftForge.EVENT_BUS.register(
                            new pers.roinflam.kuvalich.compat.tacz.TaczCompatEventHandler()
                    );
                    LogUtil.info("检测到 TACZ，Warframe 模组兼容层已启用");
                    LogUtil.info("  - 射速修正：MixinGunShootInterval（Mixin 注入）");
                    LogUtil.info("  - 正值多重射击：GunCachePropertyEvent（bullet_amount）");
                    LogUtil.info("  - 负值多重射击：GunFireEvent（概率取消）");
                } else {
                    LogUtil.debug("未检测到 TACZ，跳过兼容层注册");
                }

                // 首次进服发指南。这个监听一直是这时才挂上 Forge 总线的，不进本模组总线
                MinecraftForge.EVENT_BUS.register(
                        new pers.roinflam.kuvalich.event.BookGiveHandler()
                );

                LogUtil.info("赤毒玄骸模组通用设置完成");

            } catch (Exception e) {
                LogUtil.error("赤毒玄骸模组通用设置失败", e);
                throw e;
            }
        });
    }

    private static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        KuvaAttributes.forEach(event::put);
    }

    private static void onSpawnPlacementRegister(SpawnPlacementRegisterEvent event) {
        KuvaSpawnRules.register(ForgeSpawnRules.sink(event));
    }

    /**
     * 客户端设置阶段
     * Client setup phase
     */
    private void clientSetup(final FMLClientSetupEvent event) {
        LogUtil.debug("赤毒玄骸模组客户端设置完成");
    }
}
