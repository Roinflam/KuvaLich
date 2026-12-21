package pers.roinflam.kuvalich.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import pers.roinflam.kuvalich.client.gui.WeaponIcons;
import pers.roinflam.kuvalich.client.renderer.MeleeParts;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.client.KuvaClient;
import pers.roinflam.kuvalich.client.network.KuvaClientPackets;
import pers.roinflam.kuvalich.client.renderer.damage.DamageRenderer;
import pers.roinflam.kuvalich.config.KuvaConfigs;
import pers.roinflam.kuvalich.fabric.client.FabricClientSetup;
import pers.roinflam.kuvalich.fabric.client.dev.FabricDevClientCommands;
import pers.roinflam.kuvalich.fabric.event.client.FabricClientEvents;
import pers.roinflam.kuvalich.fabric.event.client.FabricHud;
import pers.roinflam.kuvalich.fabric.event.client.FabricScreens;
import pers.roinflam.kuvalich.fabric.event.client.FabricTooltips;
import pers.roinflam.kuvalich.fabric.net.FabricClientNetwork;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 客户端入口，专用服不会调。Loader 先跑完所有模组的主入口才跑这里，网络包表、注册内容、配置和订阅类都已登记好。
 * 转发表放到最后才核：主入口在客户端上特意不核，要等这里把客户端事件也接上，不然客户端监听会被误报没人发。
 */
public final class KuvaLichFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(context -> {
            WeaponIcons.registerModels(id -> context.addModels(id));
            MeleeParts.registerModels(id -> context.addModels(id));
        });
        KuvaConfigs.setClientListener((fileName, type) -> KuvaClient.onConfigEvent());

        FabricClientEvents.register();
        FabricHud.init();
        FabricScreens.init();
        FabricTooltips.init();

        KuvaClientPackets.register();
        FabricClientNetwork.register();

        FabricClientSetup.register();
        FabricDevClientCommands.register();
        // NeoForge 上是第一次出伤害数字时才挂；这边挂点早就在处理器末尾了，启动时接上就行
        DamageRenderer.getInstance();

        KuvaClient.setup();

        KuvaBus.verifyProvided();
        LogUtil.info("赤毒玄骸模组客户端初始化完成");
    }
}
