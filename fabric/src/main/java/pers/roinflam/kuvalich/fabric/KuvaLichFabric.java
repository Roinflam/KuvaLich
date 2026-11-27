package pers.roinflam.kuvalich.fabric;

import net.fabricmc.api.ModInitializer;
import pers.roinflam.kuvalich.KuvaLichCommon;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.fabric.event.logic.FabricLogicEvents;
import pers.roinflam.kuvalich.fabric.event.logic.InteractEvents;
import pers.roinflam.kuvalich.fabric.net.FabricHandshake;
import pers.roinflam.kuvalich.fabric.platform.FabricAttributes;
import pers.roinflam.kuvalich.fabric.platform.FabricPlatform;
import pers.roinflam.kuvalich.inventory.KuvaItemHandler;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.scan.KuvaSubscribers;
import pers.roinflam.kuvalich.scan.SubscriberSide;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 主入口，客户端和专用服都会调。
 * <p>
 * 先后照 Forge 主类的构造函数，差别在于 Fabric 当场注册：配置要在声明内容之前登记好（物品、方块建出来时可能读配置，
 * Forge 上注册事件本来就在配置加载之后），通用设置也不用等阶段、放在最后直接调（入口本来就在主线程上）。
 * Fabric 没有「加载完成」，专用服在这里末尾核转发表；客户端还要声明客户端事件，放到客户端入口末尾核。
 * </p>
 */
public final class KuvaLichFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        FabricPlatform.trackServerLifecycle();
        FabricAttributes.register();

        // 逻辑事件的转发（Fabric 回调和 mixin 发进本模组总线）要早于任何订阅类登记
        FabricLogicEvents.init();
        InteractEvents.register();

        // Fabric 的物品没有附加能力，只按物品和 NBT 判能不能叠
        KuvaItemHandler.setCapsCompatibility((a, b) -> true);

        FabricConfigs.register();

        KuvaLichCommon.init();
        // 实体要先注册好，属性和刷怪规则才登记得上；玩家数据和战利品倍率在 mixin 里，不用登记
        pers.roinflam.kuvalich.fabric.platform.FabricWorldSetup.install();
        pers.roinflam.kuvalich.fabric.event.logic.CloneHandler.register();
        pers.roinflam.kuvalich.fabric.event.logic.BlockBreakEvents.register();

        FabricHandshake.registerServer();

        // 照构建时生成的订阅清单登记：先两端的，客户端再登记仅客户端的（同 Forge，都在主入口里做）
        int subscribers = KuvaSubscribers.register(SubscriberSide.BOTH, KuvaBus::register).size();
        if (Services.platform().isClient()) {
            subscribers += KuvaSubscribers.register(SubscriberSide.CLIENT, KuvaBus::register).size();
        }
        LogUtil.debug("事件订阅类登记完成，共 " + subscribers + " 个");

        KuvaLichCommon.setup();

        if (!Services.platform().isClient()) {
            KuvaBus.verifyProvided();
        }
        LogUtil.info("赤毒玄骸模组初始化完成");
    }
}
