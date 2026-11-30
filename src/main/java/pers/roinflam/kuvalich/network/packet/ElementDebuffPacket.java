package pers.roinflam.kuvalich.network.packet;

import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;

/**
 * 元素 debuff 视觉同步 Packet（S2C）
 * Element Debuff Visual Sync Packet (Server → Client)
 *
 * <p>服务端在 {@code DynamicAttributeManager.apply} 的同时立即发送本包，
 * 携带目标实体 ID、元素类型、持续 tick 数和等级。客户端收到后立即写入
 * {@code ElementDebuffTracker}，实现无延迟的染色和装饰渲染。</p>
 *
 * <p>与依赖 {@code AttributeModifier} 自动同步相比，本包的优势：
 * <ol>
 *     <li>延迟不超过 1 tick（仅网络 RTT），AttributeModifier 同步通常 2-5 tick。</li>
 *     <li>不需要在 DynamicAttribute 上添加哑 MAX_HEALTH(0) 修改器作标记，
 *         架构更干净，不会出现在任何 tooltip 或调试面板。</li>
 *     <li>可携带任意元信息（比如剩余持续时间），便于未来扩展。</li>
 * </ol></p>
 *
 * @author RoinFlam
 */
public class ElementDebuffPacket {

    /** 目标实体 ID / Target entity ID */
    private final int entityId;

    /** 元素类型名（ice/fire/poison/...）/ Element type name */
    private final String element;

    /** 剩余持续时间（tick 数）/ Remaining duration in ticks */
    private final int durationTicks;

    /** 元素等级（amplifier）/ Element amplifier */
    private final int amplifier;

    /**
     * 构造函数
     *
     * @param entityId      目标实体 ID
     * @param element       元素类型名
     * @param durationTicks 持续 tick 数
     * @param amplifier     元素等级
     */
    public ElementDebuffPacket(int entityId, String element, int durationTicks, int amplifier) {
        this.entityId = entityId;
        this.element = element;
        this.durationTicks = durationTicks;
        this.amplifier = amplifier;
    }

    public int entityId() {
        return entityId;
    }

    public String element() {
        return element;
    }

    public int durationTicks() {
        return durationTicks;
    }

    public int amplifier() {
        return amplifier;
    }

    /**
     * 将 packet 编码到字节缓冲区
     *
     * @param msg 要编码的 packet 实例
     * @param buf 字节缓冲区
     */
    public static void encode(ElementDebuffPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeUtf(msg.element, 32);
        buf.writeVarInt(msg.durationTicks);
        buf.writeVarInt(msg.amplifier);
    }

    /**
     * 从字节缓冲区解码 packet
     *
     * @param buf 字节缓冲区
     * @return 解码得到的 packet 实例
     */
    public static ElementDebuffPacket decode(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        String element = buf.readUtf(32);
        int durationTicks = buf.readVarInt();
        int amplifier = buf.readVarInt();
        return new ElementDebuffPacket(entityId, element, durationTicks, amplifier);
    }
}
