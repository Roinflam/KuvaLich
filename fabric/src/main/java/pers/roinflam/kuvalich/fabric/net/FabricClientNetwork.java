package pers.roinflam.kuvalich.fabric.net;

import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import pers.roinflam.kuvalich.fabric.platform.FabricPlatformNetwork;
import pers.roinflam.kuvalich.platform.ClientPacketRoutes;
import pers.roinflam.kuvalich.platform.PacketTable;

import java.util.concurrent.CompletableFuture;

/**
 * 客户端这半：登录握手的回包、服务端发来的各个包、往服务端发包的通路。只由客户端入口加载。
 */
public final class FabricClientNetwork {

    private static boolean registered;

    private FabricClientNetwork() {
    }

    public static synchronized void register() {
        if (registered) {
            throw new IllegalStateException("客户端收包处理器已经挂过了");
        }
        registered = true;

        // 不挂这个，服务端的登录查询得到「没听懂」，会当成没装本模组断开。只回协议号，核对由服务端做
        ClientLoginNetworking.registerGlobalReceiver(FabricHandshake.CHANNEL,
                (client, handler, buf, listenerAdder) -> CompletableFuture.completedFuture(FabricHandshake.currentVersions()));

        FabricPlatformNetwork network = FabricPlatformNetwork.get();
        network.setServerSender(ClientPlayNetworking::send);
        network.forEachTable(FabricClientNetwork::registerTable);
    }

    private static void registerTable(PacketTable table) {
        for (PacketTable.Entry<?> entry : table.entries()) {
            if (entry.direction() == PacketTable.Direction.TO_CLIENT) {
                registerPlay(table, entry);
            }
        }
    }

    // 包体在网络线程上解完（回调返回后缓冲就释放了），处理转到客户端主线程
    private static <T> void registerPlay(PacketTable table, PacketTable.Entry<T> entry) {
        ClientPlayNetworking.registerGlobalReceiver(FabricPlatformNetwork.channelId(table, entry),
                (client, handler, buf, responseSender) -> {
                    T packet = entry.decoder().apply(buf);
                    client.execute(() -> ClientPacketRoutes.dispatch(packet));
                });
    }
}
