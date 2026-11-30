package pers.roinflam.kuvalich.network.packet;

import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import pers.roinflam.kuvalich.platform.KuvaNet;

/**
 * 选择窗口开了（服务器 → 处决者本人），开窗那一刻发一次。窗口开没开、结果是什么看目标身上的同步数据，
 * 这里只带选择牌要画的东西。
 *
 * <pre>
 *  VarInt  entityId        被处决的那只
 *  boolean allowConvert    这一场能不能选感化（开窗那一刻的配置）
 *  VarInt  remainingTicks  到截止还有几 tick（不含收包宽限）
 *  String  releaseName     名册已满时感化会挤掉的那只，≤ 24，没有为空
 * </pre>
 */
public class MercyChoiceOpenPacket {

    public final int entityId;
    public final boolean allowConvert;
    public final int remainingTicks;
    public final String releaseName;

    public MercyChoiceOpenPacket(int entityId, boolean allowConvert, int remainingTicks, String releaseName) {
        this.entityId = entityId;
        this.allowConvert = allowConvert;
        this.remainingTicks = remainingTicks;
        this.releaseName = releaseName == null ? "" : releaseName;
    }

    public static void encode(MercyChoiceOpenPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeBoolean(msg.allowConvert);
        buf.writeVarInt(Math.max(0, msg.remainingTicks));
        String name = msg.releaseName;
        buf.writeUtf(name.length() > LichStatePacket.MAX_NAME ? name.substring(0, LichStatePacket.MAX_NAME) : name,
                LichStatePacket.MAX_NAME);
    }

    public static MercyChoiceOpenPacket decode(FriendlyByteBuf buf) {
        return new MercyChoiceOpenPacket(buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
                buf.readUtf(LichStatePacket.MAX_NAME));
    }

    public static void send(EntityPlayerMP to, MercyChoiceOpenPacket msg) {
        if (to == null || !KuvaNet.ready() || to.hasDisconnected()) {
            return;
        }
        KuvaNet.toPlayer(to, msg);
    }
}
