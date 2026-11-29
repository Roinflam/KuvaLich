// 改写自 CarianStyle（CC BY-NC-SA 4.0）的 Fabric 配置阶段握手，版本号换成本模组每条通道的协议号。
package pers.roinflam.kuvalich.fabric.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import pers.roinflam.kuvalich.fabric.platform.FabricPlatformNetwork;
import pers.roinflam.kuvalich.platform.PacketTable;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import java.util.function.Consumer;

/**
 * 进服时核对协议号（配置阶段）。
 * <p>
 * NeoForge 在配置阶段按每个包登记的协议号自动核对，对不上就拒绝连接；Fabric 没有这一步，没装本模组的客户端照样进得来
 * （注册表同步对它直接跳过），进来后碰到本模组的方块、物品、包就出错。所以服务端在配置阶段排一个任务，发 {@link Hello}
 * 带上自己每条通道的协议号，客户端回 {@link Reply} 带自己的，一致才完成任务、放行进世界。
 * </p>
 */
public final class FabricHandshake {

    // 读对面的包时卡上限，畸形包不至于让服务端分配大缓冲
    private static final int MAX_CHANNELS = 16;
    private static final int MAX_NAME_LENGTH = 64;

    private static final StreamCodec<FriendlyByteBuf, List<ChannelVersion>> VERSIONS_CODEC =
            StreamCodec.of(FabricHandshake::write, FabricHandshake::read);

    private static boolean registered;

    private FabricHandshake() {
    }

    public record ChannelVersion(String channel, String protocol) {
    }

    /** 服务端发给客户端：服务端每条通道的协议号。 */
    public record Hello(List<ChannelVersion> versions) implements CustomPacketPayload {

        public static final Type<Hello> TYPE = new Type<>(KuvaIds.of(Reference.MOD_ID, "handshake"));
        public static final StreamCodec<FriendlyByteBuf, Hello> STREAM_CODEC = VERSIONS_CODEC.map(Hello::new, Hello::versions);

        @Override
        public Type<Hello> type() {
            return TYPE;
        }
    }

    /** 客户端回给服务端：客户端每条通道的协议号。 */
    public record Reply(List<ChannelVersion> versions) implements CustomPacketPayload {

        public static final Type<Reply> TYPE = new Type<>(KuvaIds.of(Reference.MOD_ID, "handshake_reply"));
        public static final StreamCodec<FriendlyByteBuf, Reply> STREAM_CODEC = VERSIONS_CODEC.map(Reply::new, Reply::versions);

        @Override
        public Type<Reply> type() {
            return TYPE;
        }
    }

    /** 开始时发 {@link Hello}，收到一致的 {@link Reply} 才完成；没完成之前客户端停在配置阶段，进不了世界。 */
    private record Task() implements ConfigurationTask {

        static final ConfigurationTask.Type TYPE = new ConfigurationTask.Type(Reference.MOD_ID + ":handshake");

        @Override
        public void start(Consumer<Packet<?>> sender) {
            sender.accept(ServerConfigurationNetworking.createS2CPacket(new Hello(current())));
        }

        @Override
        public ConfigurationTask.Type type() {
            return TYPE;
        }
    }

    public static List<ChannelVersion> current() {
        List<ChannelVersion> versions = new ArrayList<>();
        for (PacketTable table : FabricPlatformNetwork.get().tables()) {
            versions.add(new ChannelVersion(table.channel(), table.protocol()));
        }
        return versions;
    }

    private static void write(FriendlyByteBuf buf, List<ChannelVersion> versions) {
        buf.writeVarInt(versions.size());
        for (ChannelVersion v : versions) {
            buf.writeUtf(v.channel(), MAX_NAME_LENGTH);
            buf.writeUtf(v.protocol(), MAX_NAME_LENGTH);
        }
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

    /** 两端的握手包类型，和服务端的发起、核对。主入口调一次（客户端回包的处理器由客户端入口挂）。 */
    public static synchronized void register() {
        if (registered) {
            throw new IllegalStateException("握手已经登记过了");
        }
        registered = true;
        PayloadTypeRegistry.configurationS2C().register(Hello.TYPE, Hello.STREAM_CODEC);
        PayloadTypeRegistry.configurationC2S().register(Reply.TYPE, Reply.STREAM_CODEC);
        ServerConfigurationConnectionEvents.CONFIGURE.register(FabricHandshake::onConfigure);
        ServerConfigurationNetworking.registerGlobalReceiver(Reply.TYPE,
                (reply, context) -> onReply(reply, context.networkHandler()));
    }

    // 在网络线程上执行，不碰服务器状态
    private static void onConfigure(ServerConfigurationPacketListenerImpl handler, MinecraftServer server) {
        // 单人游戏的房主同一个进程，模组一定一样；局域网加入的照常核对
        if (server.isSingleplayerOwner(handler.getOwner())) {
            return;
        }
        if (!ServerConfigurationNetworking.canSend(handler, Hello.TYPE)) {
            LogUtil.info("拒绝连接：" + handler.getOwner().getName() + " 的客户端没有安装赤毒玄骸");
            handler.disconnect(Component.literal(
                    "此服务器需要安装赤毒玄骸（KuvaLich）模组，请安装与服务器相同的版本后重新连接。\n"
                            + "This server requires the KuvaLich mod. Please install the same version as the server and reconnect."));
            return;
        }
        handler.addTask(new Task());
    }

    private static void onReply(Reply reply, ServerConfigurationPacketListenerImpl handler) {
        List<ChannelVersion> server = current();
        if (reply.versions().equals(server)) {
            handler.completeTask(Task.TYPE);
            return;
        }
        String clientText = describe(reply.versions());
        String serverText = describe(server);
        LogUtil.info("拒绝连接：" + handler.getOwner().getName() + " 的网络协议为 " + clientText + "，服务器为 " + serverText);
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
