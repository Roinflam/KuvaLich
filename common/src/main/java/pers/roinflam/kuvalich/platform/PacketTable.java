package pers.roinflam.kuvalich.platform;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 一条通道的包表。每个包一个负载 id {@code kuvalich:<表的短名><序号>}（{@code m0}…、{@code e0}），
 * 加包只往末尾加，已有包的 id 就不会变。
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
     * @param id      负载 id，也是 Fabric 上的频道名
     * @param handler 只有 {@link Direction#TO_SERVER} 的有；第二个参数是发包的玩家，取不到时为 null
     * @param codec   包成 {@link KuvaPayload} 以后的编解码，两个平台登记负载都用它
     */
    public record Entry<T>(int index, ResourceLocation id, Class<T> type, Direction direction,
                           BiConsumer<T, RegistryFriendlyByteBuf> encoder,
                           Function<RegistryFriendlyByteBuf, T> decoder,
                           @Nullable BiConsumer<T, ServerPlayer> handler,
                           CustomPacketPayload.Type<KuvaPayload<T>> payloadType,
                           StreamCodec<RegistryFriendlyByteBuf, KuvaPayload<T>> codec) {

        private static <T> Entry<T> create(int index, ResourceLocation id, Class<T> type, Direction direction,
                                           BiConsumer<T, RegistryFriendlyByteBuf> encoder,
                                           Function<RegistryFriendlyByteBuf, T> decoder,
                                           @Nullable BiConsumer<T, ServerPlayer> handler) {
            CustomPacketPayload.Type<KuvaPayload<T>> payloadType = new CustomPacketPayload.Type<>(id);
            StreamCodec<RegistryFriendlyByteBuf, KuvaPayload<T>> codec = StreamCodec.of(
                    (buf, payload) -> encoder.accept(payload.body(), buf),
                    buf -> new KuvaPayload<>(payloadType, decoder.apply(buf)));
            return new Entry<>(index, id, type, direction, encoder, decoder, handler, payloadType, codec);
        }

        /** {@code packet} 必须是这一项的包类 */
        public KuvaPayload<T> wrap(Object packet) {
            return new KuvaPayload<>(payloadType, type.cast(packet));
        }
    }

    private final String channel;
    private final String protocol;
    private final String shortName;
    private final List<Entry<?>> entries;

    private PacketTable(String channel, String protocol, String shortName, List<Entry<?>> entries) {
        this.channel = channel;
        this.protocol = protocol;
        this.shortName = shortName;
        this.entries = List.copyOf(entries);
    }

    /**
     * @param channel   通道名的路径部分（命名空间是本模组），如 {@code main}
     * @param protocol  协议号，两端不同就拒绝连接
     * @param shortName 负载 id 用它加序号（{@code m0}、{@code m1}…），两条通道不能相同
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

        public <T> Builder toClient(Class<T> type, BiConsumer<T, RegistryFriendlyByteBuf> encoder,
                                    Function<RegistryFriendlyByteBuf, T> decoder) {
            return add(type, Direction.TO_CLIENT, encoder, decoder, null);
        }

        public <T> Builder toServer(Class<T> type, BiConsumer<T, RegistryFriendlyByteBuf> encoder,
                                    Function<RegistryFriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler) {
            return add(type, Direction.TO_SERVER, encoder, decoder, Objects.requireNonNull(handler));
        }

        private <T> Builder add(Class<T> type, Direction direction, BiConsumer<T, RegistryFriendlyByteBuf> encoder,
                                Function<RegistryFriendlyByteBuf, T> decoder, @Nullable BiConsumer<T, ServerPlayer> handler) {
            // 发包按类找通道和序号，同一个类登记两次就分不清了
            if (!types.add(type)) {
                throw new IllegalArgumentException("包类登记了两次：" + type.getName());
            }
            int index = entries.size();
            entries.add(Entry.create(index, KuvaIds.of(Reference.MOD_ID, shortName + index), type, direction,
                    Objects.requireNonNull(encoder), Objects.requireNonNull(decoder), handler));
            return this;
        }

        public PacketTable build() {
            return new PacketTable(channel, protocol, shortName, entries);
        }
    }
}
