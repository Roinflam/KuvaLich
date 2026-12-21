package pers.roinflam.kuvalich;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityTickEvent;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.event.LivingIncomingDamageEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.config.ModuleConfig;
import pers.roinflam.kuvalich.forge.ForgeConfigEvents;
import pers.roinflam.kuvalich.forge.ForgeConfigScreen;
import pers.roinflam.kuvalich.forge.ForgeWeaponAttributes;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformNetwork;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformRegistry;
import pers.roinflam.kuvalich.forge.platform.ForgeSpawnRules;
import pers.roinflam.kuvalich.init.KuvaAttributes;
import pers.roinflam.kuvalich.init.KuvaLichBiomeModifierSerializers;
import pers.roinflam.kuvalich.init.KuvaLichLootModifiers;
import pers.roinflam.kuvalich.init.KuvaSpawnRules;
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

    public KuvaLich(IEventBus modEventBus, ModContainer container) {
        instance = this;

        // 转发必须在构造期登记：要和别的模组的监听一样在构造期进 NeoForge 的监听表，挪到 setup 会排到别的模组后面
        pers.roinflam.kuvalich.forge.forward.Forwarders.register(modEventBus);
        if (FMLEnvironment.dist.isClient()) {
            pers.roinflam.kuvalich.forge.forward.client.ClientForwarders.register();
            pers.roinflam.kuvalich.forge.ForgeClientEntry.register(modEventBus);
        }

        // 引用 TACZ / Curios 类型的类留在这边，没装对应模组时不注入，那几个类连加载都不会发生
        if (ModList.get().isLoaded("tacz")) {
            // 枪包要赶在 TaCZ 第一次扫描之前放好
            if (pers.roinflam.kuvalich.compat.tacz.KuvaPackInstaller.install()) {
                pers.roinflam.kuvalich.nemesis.KuvaArmory.bind(
                        pers.roinflam.kuvalich.compat.tacz.KuvaGunItems::loaded);
                NeoForge.EVENT_BUS.register(new pers.roinflam.kuvalich.compat.tacz.KuvaEnergyEvents());
                modEventBus.addListener(pers.roinflam.kuvalich.compat.tacz.KuvaGunItems::hideAmmo);
                if (FMLEnvironment.dist.isClient()) {
                    pers.roinflam.kuvalich.compat.tacz.client.KuvaBeamOrigin.register();
                }
            }
            pers.roinflam.kuvalich.compat.tacz.TaczGunEnhanceUtil.setGunProbe(
                    pers.roinflam.kuvalich.compat.tacz.TaczTypeProbe::isGun);
        }
        if (ModList.get().isLoaded("curios")) {
            pers.roinflam.kuvalich.compat.curios.CuriosCompat.setAccessor(
                    pers.roinflam.kuvalich.compat.curios.CuriosAccessor::getEquippedCurios);
        }
        KuvaLichCommon.init();
        ForgePlatformRegistry.attach(modEventBus);
        ForgePlatformNetwork.attach(modEventBus);
        ForgeWeaponAttributes.register();
        KuvaLichLootModifiers.LOOT_MODIFIERS.register(modEventBus);
        KuvaLichBiomeModifierSerializers.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(KuvaLich::onEntityAttributeCreation);
        modEventBus.addListener(KuvaLich::onSpawnPlacementRegister);
        modEventBus.register(ForgeConfigEvents.class);

        // 注册配置文件
        // Register config files
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON,
                ModConfig.COMMON_CONFIG, "kuvalich-common.toml");
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON,
                ModuleConfig.MODULE_CONFIG, "kuvalich-modules.toml");

        // 面板显示配置：注册为 CLIENT 而不是 COMMON。
        //    这些全是观感项，不该被服务端的 toml 左右，也不该出现在服务端的配置目录里。
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT,
                pers.roinflam.kuvalich.config.TooltipConfig.CLIENT_CONFIG, "kuvalich-tooltip.toml");

        // 注册配置屏幕
        // Register config screen
        // Cloth Config 是可选依赖：没装时不注册，否则玩家在模组列表点"配置"会直接 NoClassDefFoundError 崩溃
        if (FMLEnvironment.dist.isClient()) {
            if (ModList.get().isLoaded("cloth_config")) {
                ForgeConfigScreen.register(container);
            } else {
                LogUtil.info("未检测到 Cloth Config，跳过配置界面注册（可直接编辑 config/kuvalich-*.toml）");
            }
        }

        // 这几种由 mixin 在 1.20.1 的原位置直接发，不经转发，要在加载完成的核对之前声明
        KuvaBus.provide(LivingIncomingDamageEvent.class, LivingHurtEvent.class, LivingDamageEvent.Pre.class,
                EntityTickEvent.Pre.class);

        // 照构建时生成的订阅清单把订阅类登记到本模组总线：先两端的，客户端再登记仅客户端的。
        // 放在构造函数最后，和平台按注解登记订阅类的时机一样（模组实例建好之后）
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

                // TACZ 不在时不碰兼容处理器的类，免得类加载失败；mixin 那边的配置 defaultRequire=0，缺了静默跳过
                if (ModList.get().isLoaded("tacz")) {
                    pers.roinflam.kuvalich.compat.tacz.TaczCompatEventHandler tacz =
                            new pers.roinflam.kuvalich.compat.tacz.TaczCompatEventHandler();
                    NeoForge.EVENT_BUS.register(tacz);
                    KuvaBus.register(tacz);
                    LogUtil.info("检测到 TACZ，Warframe 模组兼容层已启用");
                    LogUtil.info("  - 射速修正：MixinGunShootInterval（Mixin 注入）");
                    LogUtil.info("  - 正值多重射击：GunCachePropertyEvent（bullet_amount）");
                    LogUtil.info("  - 负值多重射击：GunFireEvent（概率取消）");
                } else {
                    LogUtil.debug("未检测到 TACZ，跳过兼容层注册");
                }

                // 首次进服发指南。这个监听一直是这时才挂上 NeoForge 总线的，不进本模组总线
                NeoForge.EVENT_BUS.register(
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

    private static void onSpawnPlacementRegister(RegisterSpawnPlacementsEvent event) {
        KuvaSpawnRules.register(ForgeSpawnRules.sink(event));
    }
}
