package pers.roinflam.kuvalich.platform;

import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 一条通道的包表。表里的先后就是包的序号（Forge 上是 {@code SimpleChannel} 的消息 id），
 * 线上协议靠它不变，加包只往末尾加。
 * <p>
 * 服务端收的包在表里带处理函数，调的时候已经切到服务端主线程；客户端收的包表里只有编解码，
 * 处理函数由客户端入口登记进 {@link ClientPacketRoutes}，服务端永远不加载客户端类。
 * </p>
 */
public final class PacketTable {

    public enum Direction {
        TO_CLIENT,
        TO_SERVER
    }

    /**
     * @param handler 只有 {@link Direction#TO_SERVER} 的有；第二个参数是发包的玩家，取不到时为 null
     */
    public @Desugar record Entry<T>(int index, Class<T> type, Direction direction,
                           BiConsumer<T, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, T> decoder,
                           @Nullable BiConsumer<T, EntityPlayerMP> handler) {
    }

    private final String channel;
    private final String protocol;
    private final String shortName;
    private final List<Entry<?>> entries;

    private PacketTable(String channel, String protocol, String shortName, List<Entry<?>> entries) {
        this.channel = channel;
        this.protocol = protocol;
        this.shortName = shortName;
        this.entries = Compat.listCopyOf(entries);
    }

    /**
     * @param channel   通道名的路径部分（命名空间是本模组），如 {@code main}
     * @param protocol  协议号，两端不同就拒绝连接
     * @param shortName Fabric 上每个包单开一个频道，频道名用它加序号（{@code m0}、{@code m1}…）
     */
    public static Builder builder(String channel, String protocol, String shortName) {
        return new Builder(channel, protocol, shortName);
    }

    public String channel() {
        return channel;
    }

    public String protocol() {
        return protocol;
    }

    public String shortName() {
        return shortName;
    }

    public List<Entry<?>> entries() {
        return entries;
    }

    public static final class Builder {
        private final String channel;
        private final String protocol;
        private final String shortName;
        private final List<Entry<?>> entries = new ArrayList<>();
        private final Set<Class<?>> types = new HashSet<>();

        private Builder(String channel, String protocol, String shortName) {
            this.channel = Objects.requireNonNull(channel);
            this.protocol = Objects.requireNonNull(protocol);
            this.shortName = Objects.requireNonNull(shortName);
        }

        public <T> Builder toClient(Class<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
                                    Function<FriendlyByteBuf, T> decoder) {
            return add(type, Direction.TO_CLIENT, encoder, decoder, null);
        }

        public <T> Builder toServer(Class<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
                                    Function<FriendlyByteBuf, T> decoder, BiConsumer<T, EntityPlayerMP> handler) {
            return add(type, Direction.TO_SERVER, encoder, decoder, Objects.requireNonNull(handler));
        }

        private <T> Builder add(Class<T> type, Direction direction, BiConsumer<T, FriendlyByteBuf> encoder,
                                Function<FriendlyByteBuf, T> decoder, @Nullable BiConsumer<T, EntityPlayerMP> handler) {
            // 发包按类找通道和序号，同一个类登记两次就分不清了
            if (!types.add(type)) {
                throw new IllegalArgumentException("包类登记了两次：" + type.getName());
            }
            entries.add(new Entry<>(entries.size(), type, direction,
                    Objects.requireNonNull(encoder), Objects.requireNonNull(decoder), handler));
            return this;
        }

        public PacketTable build() {
            return new PacketTable(channel, protocol, shortName, entries);
        }
    }
}
