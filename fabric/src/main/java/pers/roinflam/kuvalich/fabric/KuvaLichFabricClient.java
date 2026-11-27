package pers.roinflam.kuvalich.fabric;

import net.fabricmc.api.ClientModInitializer;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.client.KuvaClient;
import pers.roinflam.kuvalich.client.network.KuvaClientPackets;
import pers.roinflam.kuvalich.config.KuvaConfigs;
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
        KuvaConfigs.setClientListener((fileName, type) -> KuvaClient.onConfigEvent());

        FabricClientEvents.register();
        FabricHud.init();
        FabricScreens.init();
        FabricTooltips.init();

        KuvaClientPackets.register();
        FabricClientNetwork.register();

        // 粒子、物品颜色、按键、HUD 层、着色器、提示框组件、资源重载监听、玩家渲染层的登记在这里接

        KuvaClient.setup();

        KuvaBus.verifyProvided();
        LogUtil.info("赤毒玄骸模组客户端初始化完成");
    }
}
