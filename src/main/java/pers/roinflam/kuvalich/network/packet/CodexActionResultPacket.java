package pers.roinflam.kuvalich.network.packet;

import pers.roinflam.kuvalich.mc112.net.FriendlyByteBuf;
import pers.roinflam.kuvalich.event.ModuleDiscoveryHandler;

/**
 * 图鉴操作结果包（服务器 → 客户端）
 *
 * <p>回应玩家在图鉴里的两种点击：左键拿到背包（{@link CodexGiveItemPacket}）、
 * Shift+左键装到空槽（{@link CodexInstallModulePacket}）。</p>
 *
 * <p><b>为什么需要它。</b>这两条路径在服务端都是「做完就 return」，客户端完全不知道
 * 结果 —— 装不上、背包满了掉在脚下，玩家看到的都是「点了没反应」。
 * 有了结果回包，界面上才有得画。</p>
 *
 * <p>结果用一个字节的序号传，对应客户端 {@code CodexFeedback.Kind} 里的动画类型。
 * 不传失败原因：界面上「装不上」一种动画就够了，把原因细分成没空位 / 冲突 /
 * 没放武器只会让客户端多几条它并不需要区分的状态；真要查原因服务端日志里有。</p>
 *
 * @author RoinFlam
 */
public class CodexActionResultPacket {

    // ==================== 结果类型（与客户端 CodexFeedback.Kind 对应） ====================

    /** 装配成功 */
    public static final byte INSTALLED = 0;
    /** 装不上（没空位 / 冲突 / 没打开军械库） */
    public static final byte REJECTED = 1;
    /** 已放进背包 */
    public static final byte TAKEN = 2;

    /** 模组的发现键（{@code type:rarityOrder}），客户端用它定位是哪个格子 */
    private final String discoveryKey;
    /** 结果类型 */
    private final byte result;

    public CodexActionResultPacket(String discoveryKey, byte result) {
        this.discoveryKey = discoveryKey;
        this.result = result;
    }

    public String discoveryKey() {
        return discoveryKey;
    }

    public byte result() {
        return result;
    }

    /**
     * 用 type + 品质序号拼出发现键再构造。
     *
     * @param moduleType  模组 type
     * @param rarityOrder 品质序号
     * @param result      结果类型
     * @return 结果包
     */
    public static CodexActionResultPacket of(String moduleType, int rarityOrder, byte result) {
        return new CodexActionResultPacket(
                ModuleDiscoveryHandler.buildDiscoveryKey(moduleType, rarityOrder), result);
    }

    // ==================== 编解码 ====================

    public static void encode(CodexActionResultPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.discoveryKey);
        buf.writeByte(msg.result);
    }

    public static CodexActionResultPacket decode(FriendlyByteBuf buf) {
        return new CodexActionResultPacket(buf.readUtf(256), buf.readByte());
    }
}
