package pers.roinflam.kuvalich.fabric;

import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeModConfigEvents;
import net.neoforged.fml.config.ModConfig;
import pers.roinflam.kuvalich.config.KuvaConfigType;
import pers.roinflam.kuvalich.config.KuvaConfigs;
import pers.roinflam.kuvalich.config.ModuleConfig;
import pers.roinflam.kuvalich.config.TooltipConfig;
import pers.roinflam.kuvalich.utils.Reference;

/**
 * 三份配置，文件名、类型和 NeoForge 主类里登记的一样。
 * <p>
 * 回调必须先挂再登记：Forge Config API Port 登记时当场读文件，挂晚了第一次加载就收不到。
 * 客户端那段监听要等客户端入口才设上，所以它收不到这第一次加载（只清图鉴缓存，开局本来就是空的）。
 * </p>
 */
final class FabricConfigs {

    private FabricConfigs() {
    }

    static void register() {
        NeoForgeModConfigEvents.loading(Reference.MOD_ID).register(config -> forward(KuvaConfigs.Kind.LOADING, config));
        NeoForgeModConfigEvents.reloading(Reference.MOD_ID).register(config -> forward(KuvaConfigs.Kind.RELOADING, config));
        NeoForgeModConfigEvents.unloading(Reference.MOD_ID).register(config -> forward(KuvaConfigs.Kind.UNLOADING, config));

        NeoForgeConfigRegistry registry = NeoForgeConfigRegistry.INSTANCE;
        registry.register(Reference.MOD_ID, ModConfig.Type.COMMON,
                pers.roinflam.kuvalich.config.ModConfig.COMMON_CONFIG, "kuvalich-common.toml");
        registry.register(Reference.MOD_ID, ModConfig.Type.COMMON, ModuleConfig.MODULE_CONFIG, "kuvalich-modules.toml");
        registry.register(Reference.MOD_ID, ModConfig.Type.CLIENT, TooltipConfig.CLIENT_CONFIG, "kuvalich-tooltip.toml");
    }

    private static void forward(KuvaConfigs.Kind kind, ModConfig config) {
        KuvaConfigs.onConfigEvent(kind, config.getFileName(), KuvaConfigType.valueOf(config.getType().name()));
    }
}
