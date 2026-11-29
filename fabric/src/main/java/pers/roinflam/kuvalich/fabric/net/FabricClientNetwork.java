package pers.roinflam.kuvalich.fabric.net;

import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import pers.roinflam.kuvalich.fabric.platform.FabricPlatformNetwork;
import pers.roinflam.kuvalich.platform.ClientPacketRoutes;
import pers.roinflam.kuvalich.platform.PacketTable;

/**
 * 客户端这半：配置阶段握手的回包、服务端发来的各个包、往服务端发包的通路。只由客户端入口加载。
 * 负载类型主入口已经两端都登记过，这里只挂处理器。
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

        // 不挂这个，服务端的握手任务一直等不到回包，连接停在配置阶段。只回协议号，核对由服务端做
        ClientConfigurationNetworking.registerGlobalReceiver(FabricHandshake.Hello.TYPE,
                (hello, context) -> context.responseSender().sendPacket(new FabricHandshake.Reply(FabricHandshake.current())));

        FabricPlatformNetwork network = FabricPlatformNetwork.get();
        network.setServerSender(ClientPlayNetworking::send);
        network.forEachTable(FabricClientNetwork::registerTable);
    }

    private static void registerTable(PacketTable table) {
        for (PacketTable.Entry<?> entry : table.entries()) {
            if (entry.direction() == PacketTable.Direction.TO_CLIENT) {
                registerPlay(entry);
            }
        }
    }

    // Fabric 在客户端主线程上调处理器
    private static <T> void registerPlay(PacketTable.Entry<T> entry) {
        ClientPlayNetworking.registerGlobalReceiver(entry.payloadType(),
                (payload, context) -> ClientPacketRoutes.dispatch(payload.body()));
    }
}
