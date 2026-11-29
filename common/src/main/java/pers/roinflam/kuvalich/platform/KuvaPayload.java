package pers.roinflam.kuvalich.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 包表里的一项在原版自定义负载里的样子：包类本身不实现 {@link CustomPacketPayload}，两个平台都用这一层包一下，
 * 编解码由 {@link PacketTable.Entry#codec()} 给。
 */
public record KuvaPayload<T>(CustomPacketPayload.Type<KuvaPayload<T>> type, T body) implements CustomPacketPayload {
}
