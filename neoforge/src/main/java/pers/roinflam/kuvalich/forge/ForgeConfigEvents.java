package pers.roinflam.kuvalich.forge;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import pers.roinflam.kuvalich.config.KuvaConfigType;
import pers.roinflam.kuvalich.config.KuvaConfigs;

/**
 * 配置事件挂在本模组的 MOD 总线上。订的是父类：加载、重载、卸载三种、三份文件都进来，原样转给 {@link KuvaConfigs}。
 */
public final class ForgeConfigEvents {

    private ForgeConfigEvents() {
    }

    @SubscribeEvent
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
        KuvaConfigs.onConfigEvent(kind, config.getFileName(),
                KuvaConfigType.valueOf(config.getType().name()));
    }
}
