package pers.roinflam.kuvalich.gametest;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

// 测试玩家的连接挂在 EmbeddedChannel 上，没走过配置阶段的协商，NeoForge 会拒绝往上面发模组负载
// （Payload ... may not be sent to the client）。placeNewPlayer 里第一个带玩家的事件就是这个，
// 在它最前面把连接配成「两端都是 NeoForge、通道全有」，登录时各处发的包就都能进出站队列
@EventBusSubscriber(modid = "kuvalich")
public final class MockConnections {
    private MockConnections() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        ServerPlayer player = event.getPlayer();
        if (player == null || player.connection == null) {
            return;
        }
        Connection connection = player.connection.getConnection();
        if (connection.channel() instanceof EmbeddedChannel) {
            NetworkRegistry.configureMockConnection(connection);
        }
    }
}
