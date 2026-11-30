package pers.roinflam.kuvalich.mc112.net;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.text.TextFormatting;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.MutableComponent;
import pers.roinflam.kuvalich.mc112.text.TextColor;
import pers.roinflam.kuvalich.mc112.text.TranslatableContents;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FriendlyByteBufTest {

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    private static FriendlyByteBuf buf() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    @Test
    void utfRoundTrip() {
        FriendlyByteBuf b = buf();
        b.writeUtf("");
        b.writeUtf("赤毒玄骸 Kuva Lich");
        b.writeUtf("abc", 3);
        assertEquals("", b.readUtf());
        assertEquals("赤毒玄骸 Kuva Lich", b.readUtf(64));
        assertEquals("abc", b.readUtf(3));
        assertEquals(0, b.readableBytes());
    }

    @Test
    void utfBytesMatchVarIntPlusUtf8() {
        FriendlyByteBuf b = buf();
        b.writeUtf("玄");
        byte[] utf8 = "玄".getBytes(StandardCharsets.UTF_8);
        assertEquals(utf8.length, b.readVarInt());
        byte[] got = new byte[utf8.length];
        b.readBytes(got);
        assertArrayEquals(utf8, got);
    }

    @Test
    void utfWriteLimit() {
        assertThrows(EncoderException.class, () -> buf().writeUtf("abcd", 3));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < FriendlyByteBuf.MAX_STRING_LENGTH + 1; i++) {
            sb.append('a');
        }
        assertThrows(EncoderException.class, () -> buf().writeUtf(sb.toString()));
    }

    @Test
    void utfReadLimit() {
        FriendlyByteBuf b = buf();
        b.writeUtf("abcd");
        assertThrows(DecoderException.class, () -> b.readUtf(3));

        // 字节数超过上限 ×3 时不读内容就拒绝
        FriendlyByteBuf c = buf();
        c.writeUtf("abcdefghijklmnop");
        assertThrows(DecoderException.class, () -> c.readUtf(5));

        FriendlyByteBuf d = buf();
        d.writeVarInt(-1);
        assertThrows(DecoderException.class, () -> d.readUtf(10));
    }

    @Test
    void nbtRoundTripAndNull() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("level", 7);
        tag.setString("name", "安魂");
        NBTTagList list = new NBTTagList();
        list.appendTag(new NBTTagString("a"));
        tag.setTag("list", list);

        FriendlyByteBuf b = buf();
        b.writeNbt(tag);
        b.writeNbt(null);
        b.writeNbt(new NBTTagCompound());
        assertEquals(tag, b.readNbt());
        assertNull(b.readNbt());
        assertEquals(new NBTTagCompound(), b.readNbt());
        assertEquals(0, b.readableBytes());
    }

    @Test
    void nullNbtIsSingleEndByte() {
        FriendlyByteBuf b = buf();
        b.writeNbt(null);
        assertEquals(1, b.readableBytes());
        assertEquals(0, b.readByte());
    }

    @Test
    void itemRoundTrip() {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD, 1, 17);
        sword.setStackDisplayName("赤毒之刃");
        sword.getTagCompound().setInteger("kuvalich_level", 30);
        ItemStack stack = new ItemStack(Items.DIAMOND, 64);

        FriendlyByteBuf b = buf();
        b.writeItem(sword);
        b.writeItem(ItemStack.EMPTY);
        b.writeItem(stack);

        ItemStack s1 = b.readItem();
        assertTrue(ItemStack.areItemStacksEqual(sword, s1));
        assertEquals(17, s1.getItemDamage());
        assertEquals(30, s1.getTagCompound().getInteger("kuvalich_level"));
        assertTrue(b.readItem().isEmpty());
        ItemStack s3 = b.readItem();
        assertTrue(ItemStack.areItemStacksEqual(stack, s3));
        assertFalse(s3.hasTagCompound());
        assertEquals(0, b.readableBytes());
    }

    @Test
    void readItemDoesNotShareTagWithOriginal() {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setTagCompound(new NBTTagCompound());
        sword.getTagCompound().setInteger("x", 1);
        FriendlyByteBuf b = buf();
        b.writeItem(sword);
        ItemStack back = b.readItem();
        back.getTagCompound().setInteger("x", 2);
        assertEquals(1, sword.getTagCompound().getInteger("x"));
    }

    @Test
    void enumUuidBitSetRoundTrip() {
        UUID id = UUID.fromString("a1b2c3d4-1111-2222-3333-444455556666");
        BitSet bits = new BitSet();
        bits.set(0);
        bits.set(5);
        bits.set(130);
        FriendlyByteBuf b = buf();
        b.writeEnum(EnumFacing.WEST);
        b.writeUUID(id);
        b.writeBitSet(bits);
        b.writeBitSet(new BitSet());
        assertEquals(EnumFacing.WEST, b.readEnum(EnumFacing.class));
        assertEquals(id, b.readUUID());
        assertEquals(bits, b.readBitSet());
        assertEquals(new BitSet(), b.readBitSet());
        assertEquals(0, b.readableBytes());
    }

    @Test
    void enumIsVarIntOrdinalAndUuidIsTwoLongs() {
        FriendlyByteBuf b = buf();
        b.writeEnum(EnumFacing.WEST);
        assertEquals(EnumFacing.WEST.ordinal(), b.readVarInt());
        UUID id = UUID.randomUUID();
        b.writeUUID(id);
        assertEquals(id.getMostSignificantBits(), b.readLong());
        assertEquals(id.getLeastSignificantBits(), b.readLong());
    }

    @Test
    void varIntChainsAndRoundTrips() {
        FriendlyByteBuf b = buf();
        b.writeVarInt(0).writeVarInt(-1).writeVarInt(Integer.MAX_VALUE).writeVarLong(Long.MIN_VALUE);
        assertEquals(0, b.readVarInt());
        assertEquals(-1, b.readVarInt());
        assertEquals(Integer.MAX_VALUE, b.readVarInt());
        assertEquals(Long.MIN_VALUE, b.readVarLong());
    }

    @Test
    void collectionAndOptionalRoundTrip() {
        List<String> names = Arrays.asList("甲", "乙", "");
        FriendlyByteBuf b = buf();
        b.writeCollection(names, FriendlyByteBuf::writeUtf);
        b.writeCollection(Collections.<Integer>emptyList(), FriendlyByteBuf::writeVarInt);
        b.writeOptional(Optional.of(42), FriendlyByteBuf::writeVarInt);
        b.writeOptional(Optional.<Integer>empty(), FriendlyByteBuf::writeVarInt);
        b.writeNullable("x", FriendlyByteBuf::writeUtf);
        b.<String>writeNullable(null, FriendlyByteBuf::writeUtf);

        assertEquals(names, b.readList(FriendlyByteBuf::readUtf));
        assertEquals(new ArrayList<Integer>(), b.readCollection(ArrayList::new, FriendlyByteBuf::readVarInt));
        assertEquals(Optional.of(42), b.readOptional(FriendlyByteBuf::readVarInt));
        assertEquals(Optional.empty(), b.readOptional(FriendlyByteBuf::readVarInt));
        assertEquals("x", b.readNullable(FriendlyByteBuf::readUtf));
        assertNull(b.readNullable(FriendlyByteBuf::readUtf));
        assertEquals(0, b.readableBytes());
    }

    @Test
    void componentKeepsRgbStyleArgsAndSiblings() {
        MutableComponent name = Component.literal("赤毒玄骸").withStyle(s -> s.withColor(0xC0392B).withBold(true));
        MutableComponent line = Component.translatable("kuvalich.comm.taunt", name, 3, "plain")
                .withStyle(TextFormatting.ITALIC);
        line.append(Component.literal(" 尾").withStyle(s -> s.withColor(TextColor.fromRgb(0x123456)).withUnderlined(true)));

        FriendlyByteBuf b = buf();
        b.writeComponent(line);
        Component back = b.readComponent();

        assertInstanceOf(TranslatableContents.class, back.getContents());
        TranslatableContents t = (TranslatableContents) back.getContents();
        assertEquals("kuvalich.comm.taunt", t.getKey());
        Object[] args = t.getArgs();
        assertEquals(3, args.length);
        Component arg0 = (Component) args[0];
        assertEquals("赤毒玄骸", arg0.getString());
        assertEquals(0xC0392B, arg0.getStyle().getColor().getValue());
        assertTrue(arg0.getStyle().isBold());
        // 不带样式的参数还原成字符串，同 1.20.1
        assertEquals("3", args[1]);
        assertEquals("plain", args[2]);
        assertTrue(back.getStyle().isItalic());
        assertEquals(1, back.getSiblings().size());
        Component tail = back.getSiblings().get(0);
        assertEquals(" 尾", tail.getString());
        assertEquals(0x123456, tail.getStyle().getColor().getValue());
        assertTrue(tail.getStyle().isUnderlined());
        assertEquals(line.getStyle(), back.getStyle());
    }

    @Test
    void componentPlainLiteralAndFallback() {
        FriendlyByteBuf b = buf();
        b.writeComponent(Component.literal("hello"));
        b.writeComponent(Component.translatableWithFallback("a.b", "默认"));
        b.writeComponent(Component.empty());
        Component lit = b.readComponent();
        assertEquals("hello", lit.getString());
        assertTrue(lit.getStyle().isEmpty());
        TranslatableContents t = (TranslatableContents) b.readComponent().getContents();
        assertEquals("a.b", t.getKey());
        assertEquals("默认", t.getFallback());
        assertEquals("", b.readComponent().getString());
        assertEquals(0, b.readableBytes());
    }

    @Test
    void componentRejectsGarbage() {
        FriendlyByteBuf b = buf();
        b.writeUtf("{not json", FriendlyByteBuf.MAX_COMPONENT_STRING_LENGTH);
        assertThrows(DecoderException.class, b::readComponent);
    }
}
