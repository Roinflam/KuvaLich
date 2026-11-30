package pers.roinflam.kuvalich.mc112.net;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import pers.roinflam.kuvalich.mc112.text.Component;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.IntFunction;

// 1.20.1 FriendlyByteBuf 的同名方法补在 PacketBuffer 上，字节格式照 1.20.1（物品除外，见 writeItem）。
public class FriendlyByteBuf extends PacketBuffer {

    public static final int MAX_STRING_LENGTH = 32767;
    public static final int MAX_COMPONENT_STRING_LENGTH = 262144;

    public FriendlyByteBuf(ByteBuf wrapped) {
        super(wrapped);
    }

    public static int getMaxEncodedUtfLength(int maxLength) {
        return maxLength * 3;
    }

    @Override
    public FriendlyByteBuf writeVarInt(int value) {
        super.writeVarInt(value);
        return this;
    }

    @Override
    public FriendlyByteBuf writeVarLong(long value) {
        super.writeVarLong(value);
        return this;
    }

    public FriendlyByteBuf writeUtf(String s) {
        return writeUtf(s, MAX_STRING_LENGTH);
    }

    public FriendlyByteBuf writeUtf(String s, int maxLength) {
        if (s.length() > maxLength) {
            throw new EncoderException("String too big (was " + s.length() + " characters, max " + maxLength + ")");
        }
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        int maxBytes = getMaxEncodedUtfLength(maxLength);
        if (bytes.length > maxBytes) {
            throw new EncoderException("String too big (was " + bytes.length + " bytes encoded, max " + maxBytes + ")");
        }
        writeVarInt(bytes.length);
        writeBytes(bytes);
        return this;
    }

    public String readUtf() {
        return readUtf(MAX_STRING_LENGTH);
    }

    public String readUtf(int maxLength) {
        int maxBytes = getMaxEncodedUtfLength(maxLength);
        int len = readVarInt();
        if (len > maxBytes) {
            throw new DecoderException("The received encoded string buffer length is longer than maximum allowed (" + len + " > " + maxBytes + ")");
        }
        if (len < 0) {
            throw new DecoderException("The received encoded string buffer length is less than zero! Weird string!");
        }
        String s = toString(readerIndex(), len, StandardCharsets.UTF_8);
        readerIndex(readerIndex() + len);
        if (s.length() > maxLength) {
            throw new DecoderException("The received string length is longer than maximum allowed (" + s.length() + " > " + maxLength + ")");
        }
        return s;
    }

    // null 写一个 TAG_End，和 1.20.1 一样
    public FriendlyByteBuf writeNbt(@Nullable NBTTagCompound tag) {
        writeCompoundTag(tag);
        return this;
    }

    @Nullable
    public NBTTagCompound readNbt() {
        try {
            return readCompoundTag();
        } catch (IOException e) {
            throw new DecoderException(e);
        }
    }

    // 1.12.2：短整型 id、字节数量、短整型损伤值、分享 tag（getNBTShareTag），和 1.20.1 的格式不同，两端都是本版就对得上
    public FriendlyByteBuf writeItem(ItemStack stack) {
        writeItemStack(stack);
        return this;
    }

    public ItemStack readItem() {
        try {
            return readItemStack();
        } catch (IOException e) {
            throw new DecoderException(e);
        }
    }

    public FriendlyByteBuf writeEnum(Enum<?> value) {
        return writeVarInt(value.ordinal());
    }

    public <T extends Enum<T>> T readEnum(Class<T> type) {
        return type.getEnumConstants()[readVarInt()];
    }

    public FriendlyByteBuf writeUUID(UUID id) {
        writeLong(id.getMostSignificantBits());
        writeLong(id.getLeastSignificantBits());
        return this;
    }

    public UUID readUUID() {
        return new UUID(readLong(), readLong());
    }

    // 1.12.2：PacketBuffer.readLongArray 只在客户端有，专用服上照原版的写法自己读
    public long[] readLongArray() {
        int n = readVarInt();
        int max = readableBytes() / 8;
        if (n > max) {
            throw new DecoderException("LongArray with size " + n + " is bigger than allowed " + max);
        }
        long[] out = new long[n];
        for (int i = 0; i < n; i++) {
            out[i] = readLong();
        }
        return out;
    }

    public FriendlyByteBuf writeBitSet(BitSet bits) {
        writeLongArray(bits.toLongArray());
        return this;
    }

    public BitSet readBitSet() {
        return BitSet.valueOf(readLongArray());
    }

    // 1.12.2：走本模组自己的 JSON，RGB 颜色原样带过去；原版的 ITextComponent 只有 16 色
    public FriendlyByteBuf writeComponent(Component component) {
        return writeUtf(ComponentJson.toJson(component), MAX_COMPONENT_STRING_LENGTH);
    }

    public Component readComponent() {
        return ComponentJson.fromJson(readUtf(MAX_COMPONENT_STRING_LENGTH));
    }

    public <T> FriendlyByteBuf writeCollection(Collection<T> collection, Writer<T> writer) {
        writeVarInt(collection.size());
        for (T t : collection) {
            writer.accept(this, t);
        }
        return this;
    }

    public <T, C extends Collection<T>> C readCollection(IntFunction<C> factory, Reader<T> reader) {
        int n = readVarInt();
        C c = factory.apply(n);
        for (int i = 0; i < n; i++) {
            c.add(reader.apply(this));
        }
        return c;
    }

    public <T> List<T> readList(Reader<T> reader) {
        return readCollection(ArrayList::new, reader);
    }

    public <T> FriendlyByteBuf writeOptional(Optional<T> value, Writer<T> writer) {
        if (value.isPresent()) {
            writeBoolean(true);
            writer.accept(this, value.get());
        } else {
            writeBoolean(false);
        }
        return this;
    }

    public <T> Optional<T> readOptional(Reader<T> reader) {
        return readBoolean() ? Optional.of(reader.apply(this)) : Optional.empty();
    }

    @Nullable
    public <T> T readNullable(Reader<T> reader) {
        return readBoolean() ? reader.apply(this) : null;
    }

    public <T> FriendlyByteBuf writeNullable(@Nullable T value, Writer<T> writer) {
        if (value != null) {
            writeBoolean(true);
            writer.accept(this, value);
        } else {
            writeBoolean(false);
        }
        return this;
    }

    @FunctionalInterface
    public interface Writer<T> extends BiConsumer<FriendlyByteBuf, T> {
    }

    @FunctionalInterface
    public interface Reader<T> extends Function<FriendlyByteBuf, T> {
    }
}
