package pers.roinflam.kuvalich.mc112.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * 每条通道只登记这一种消息，内容是「包序号 + 包体」，包序号就是包表里的序号。
 * 发的一侧在建消息时就编好（编码出错当场在发包的地方抛，同 1.20.1），一个消息发给多个人也只编一次；
 * 收的一侧把字节拷下来再交给通道按包表解码，原缓冲区在处理器返回后会被回收。
 */
public class KuvaMessage implements IMessage {

    private ByteBuf bytes;

    // SimpleNetworkWrapper 收包时用无参构造建空消息再调 fromBytes
    public KuvaMessage() {
        this.bytes = Unpooled.EMPTY_BUFFER;
    }

    public KuvaMessage(ByteBuf bytes) {
        this.bytes = bytes;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        bytes = Unpooled.copiedBuffer(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBytes(bytes, bytes.readerIndex(), bytes.readableBytes());
    }

    /** 从头读的视图，不动消息本身的读指针。 */
    public FriendlyByteBuf read() {
        return new FriendlyByteBuf(bytes.duplicate());
    }
}
