// 改写自 CarianStyle（CC BY-NC-SA 4.0）的 Fabric 登录握手，版本号换成本模组每条通道的协议号。
package pers.roinflam.kuvalich.fabric.net;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import pers.roinflam.kuvalich.fabric.platform.FabricPlatformNetwork;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/**
 * 进服时核对协议号（登录阶段）。
 * <p>
 * Forge 在登录时按每条通道的协议号自动核对，对不上就拒绝连接；Fabric 没有这一步，没装本模组或版本不同的客户端照样进得来，
 * 进来后包解错位、实体同步数据对不上。所以服务端在登录查询阶段往 {@link #CHANNEL} 发自己每条通道的协议号，
 * 客户端原样回自己的，没听懂（没装本模组）或者对不上就断开。装了本模组的客户端进没装的服时服务端不发查询，照常放行。
 * </p>
 */
public final class FabricHandshake {

    public static final ResourceLocation CHANNEL = KuvaIds.of(Reference.MOD_ID, "handshake");

    // 读对面的包时卡上限，畸形包不至于让服务端分配大缓冲
    private static final int MAX_CHANNELS = 16;
    private static final int MAX_NAME_LENGTH = 64;

    private static boolean serverRegistered;

    private FabricHandshake() {
    }

    public record ChannelVersion(String channel, String protocol) {
    }

    public static List<ChannelVersion> current() {
        List<ChannelVersion> versions = new ArrayList<>();
        for (PacketTable table : FabricPlatformNetwork.get().tables()) {
            versions.add(new ChannelVersion(table.channel(), table.protocol()));
        }
        return versions;
    }

    public static FriendlyByteBuf currentVersions() {
        FriendlyByteBuf buf = PacketByteBufs.create();
        List<ChannelVersion> versions = current();
        buf.writeVarInt(versions.size());
        for (ChannelVersion v : versions) {
            buf.writeUtf(v.channel(), MAX_NAME_LENGTH);
            buf.writeUtf(v.protocol(), MAX_NAME_LENGTH);
        }
        return buf;
    }

    private static List<ChannelVersion> read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_CHANNELS) {
            throw new IllegalArgumentException("通道数不对：" + count);
        }
        List<ChannelVersion> versions = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            versions.add(new ChannelVersion(buf.readUtf(MAX_NAME_LENGTH), buf.readUtf(MAX_NAME_LENGTH)));
        }
        return versions;
    }

    /** 服务端：发起查询、核对回包。主入口调一次。 */
    public static synchronized void registerServer() {
        if (serverRegistered) {
            throw new IllegalStateException("登录握手已经挂过了");
        }
        serverRegistered = true;
        ServerLoginConnectionEvents.QUERY_START.register((handler, server, sender, synchronizer) -> {
            // 单人游戏的房主走内存连接，同一个进程，模组一定一样；局域网加入的照常核对
            if (handler.connection.isMemoryConnection()) {
                return;
            }
            sender.sendPacket(CHANNEL, currentVersions());
        });
        ServerLoginNetworking.registerGlobalReceiver(CHANNEL,
                (server, handler, understood, buf, synchronizer, responseSender) -> onReply(handler, understood, buf));
    }

    // 在网络线程上执行，只读回包、不碰服务器状态
    private static void onReply(ServerLoginPacketListenerImpl handler, boolean understood, FriendlyByteBuf buf) {
        if (!understood) {
            LogUtil.info("拒绝连接：" + handler.getUserName() + " 的客户端没有安装赤毒玄骸");
            handler.disconnect(Component.literal(
                    "此服务器需要安装赤毒玄骸（KuvaLich）模组，请安装与服务器相同的版本后重新连接。\n"
                            + "This server requires the KuvaLich mod. Please install the same version as the server and reconnect."));
            return;
        }
        List<ChannelVersion> client;
        try {
            client = read(buf);
        } catch (RuntimeException e) {
            client = List.of();
        }
        List<ChannelVersion> server = current();
        if (client.equals(server)) {
            return;
        }
        String clientText = describe(client);
        String serverText = describe(server);
        LogUtil.info("拒绝连接：" + handler.getUserName() + " 的网络协议为 " + clientText + "，服务器为 " + serverText);
        handler.disconnect(Component.literal(
                "赤毒玄骸（KuvaLich）的版本与服务器不一致，请安装与服务器相同的版本后重新连接。"
                        + "（网络协议：客户端 " + clientText + "，服务器 " + serverText + "）\n"
                        + "KuvaLich version mismatch. Please install the same version as the server and reconnect. "
                        + "(network protocol: client " + clientText + ", server " + serverText + ")"));
    }

    private static String describe(List<ChannelVersion> versions) {
        if (versions.isEmpty()) {
            return "?";
        }
        StringJoiner joiner = new StringJoiner(" / ");
        for (ChannelVersion v : versions) {
            joiner.add(v.channel() + " " + v.protocol());
        }
        return joiner.toString();
    }
}
