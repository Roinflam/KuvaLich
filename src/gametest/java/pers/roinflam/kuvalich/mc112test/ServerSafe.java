package pers.roinflam.kuvalich.mc112test;

import io.netty.buffer.Unpooled;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.network.play.client.CPacketClickWindow;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.network.play.server.SPacketCustomPayload;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.internal.FMLProxyPacket;
import pers.roinflam.kuvalich.mc112.util.Reflect;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * 原版里标了 {@code @SideOnly(CLIENT)} 的几个小方法的同义写法。测试服是专用服，这些方法在运行期被剥掉，
 * 直接调会 NoSuchMethodError。
 */
public final class ServerSafe {

    private static final Field ITEM_AGE = Reflect.field(EntityItem.class, "age", "field_70292_b");

    private ServerSafe() {
    }

    /** {@code Container.getQuickcraftMask} */
    public static int quickcraftMask(int stage, int type) {
        return stage & 3 | (type & 3) << 2;
    }

    /** {@code EntityItem.getAge} */
    public static int age(EntityItem item) {
        return Reflect.<Integer>get(ITEM_AGE, item);
    }

    /** {@code new AxisAlignedBB(Vec3d, Vec3d)} */
    public static AxisAlignedBB box(Vec3d a, Vec3d b) {
        return new AxisAlignedBB(a.x, a.y, a.z, b.x, b.y, b.z);
    }

    /** {@code AxisAlignedBB.getCenter} */
    public static Vec3d center(AxisAlignedBB box) {
        return new Vec3d(box.minX + (box.maxX - box.minX) * 0.5D, box.minY + (box.maxY - box.minY) * 0.5D,
                box.minZ + (box.maxZ - box.minZ) * 0.5D);
    }

    /** {@code Slot.isEnabled}：原版恒为 true，子类覆写了就调子类的 */
    public static boolean enabled(Slot slot) {
        try {
            Method m = slot.getClass().getMethod("isEnabled");
            return (Boolean) m.invoke(slot);
        } catch (NoSuchMethodException e) {
            return true;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 带参构造只在客户端有：照客户端的写法写进缓冲再读出来 */
    public static CPacketClickWindow clickPacket(int windowId, int slot, int button, ClickType type, ItemStack clicked, short action) {
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        buf.writeByte(windowId);
        buf.writeShort(slot);
        buf.writeByte(button);
        buf.writeShort(action);
        buf.writeEnumValue(type);
        buf.writeItemStack(clicked);
        CPacketClickWindow packet = new CPacketClickWindow();
        try {
            packet.readPacketData(buf);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            buf.release();
        }
        return packet;
    }

    /** {@code FMLProxyPacket.toC17Packet}：它调的两参构造只在客户端有，照同样的字节读进空包 */
    public static CPacketCustomPayload toServerPacket(FMLProxyPacket proxy) {
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        buf.writeString(proxy.channel());
        buf.writeBytes(proxy.payload().duplicate());
        CPacketCustomPayload packet = new CPacketCustomPayload();
        try {
            packet.readPacketData(buf);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            buf.release();
        }
        return packet;
    }

    /** 自定义载荷包的通道名和数据：两个取值方法只在客户端有，从序列化结果里读 */
    public static String channel(SPacketCustomPayload packet) {
        PacketBuffer buf = written(packet);
        try {
            return buf.readString(20);
        } finally {
            buf.release();
        }
    }

    public static PacketBuffer data(SPacketCustomPayload packet) {
        PacketBuffer buf = written(packet);
        try {
            buf.readString(20);
            return new PacketBuffer(buf.readBytes(buf.readableBytes()));
        } finally {
            buf.release();
        }
    }

    /** {@code EntityDataManager.setEntryValues}：照客户端收包那样先过一遍字节，再逐项写进去 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void setEntryValues(EntityDataManager target, List<EntityDataManager.DataEntry<?>> entries) {
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        try {
            EntityDataManager.writeEntries(entries, buf);
            List<EntityDataManager.DataEntry<?>> read = EntityDataManager.readEntries(buf);
            if (read != null) {
                for (EntityDataManager.DataEntry<?> e : read) {
                    target.set((DataParameter) e.getKey(), e.getValue());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            buf.release();
        }
    }

    private static PacketBuffer written(SPacketCustomPayload packet) {
        PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
        try {
            packet.writePacketData(buf);
        } catch (IOException e) {
            buf.release();
            throw new UncheckedIOException(e);
        }
        return buf;
    }
}
