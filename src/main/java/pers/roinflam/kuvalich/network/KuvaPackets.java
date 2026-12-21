package pers.roinflam.kuvalich.network;

import pers.roinflam.kuvalich.network.packet.AllyCommandPacket;
import pers.roinflam.kuvalich.network.packet.CodexActionResultPacket;
import pers.roinflam.kuvalich.network.packet.CodexGiveItemPacket;
import pers.roinflam.kuvalich.network.packet.CodexInstallModulePacket;
import pers.roinflam.kuvalich.network.packet.DamagePacket;
import pers.roinflam.kuvalich.network.packet.DecryptionHudPacket;
import pers.roinflam.kuvalich.network.packet.ElementDebuffPacket;
import pers.roinflam.kuvalich.network.packet.EphemeraStatePacket;
import pers.roinflam.kuvalich.network.packet.EphemeraTunePacket;
import pers.roinflam.kuvalich.network.packet.GuideConfigSyncPacket;
import pers.roinflam.kuvalich.network.packet.KuvaCommPacket;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;
import pers.roinflam.kuvalich.network.packet.LichArchivePacket;
import pers.roinflam.kuvalich.network.packet.LichArchiveRequestPacket;
import pers.roinflam.kuvalich.network.packet.LichStatePacket;
import pers.roinflam.kuvalich.network.packet.MeleeSlamPacket;
import pers.roinflam.kuvalich.network.packet.MercyChoiceOpenPacket;
import pers.roinflam.kuvalich.network.packet.MercyChoicePacket;
import pers.roinflam.kuvalich.network.packet.MercyRequestPacket;
import pers.roinflam.kuvalich.network.packet.ModuleDiscoveryPacket;
import pers.roinflam.kuvalich.network.packet.NoticePacket;
import pers.roinflam.kuvalich.network.packet.RequiemGateFillPacket;
import pers.roinflam.kuvalich.network.packet.RivenCyclePacket;
import pers.roinflam.kuvalich.network.packet.RivenCycleStatePacket;
import pers.roinflam.kuvalich.network.packet.WarframeModuleSyncPacket;
import pers.roinflam.kuvalich.platform.PacketTable;

/**
 * 两条通道的包表。
 *
 * <p>表里的先后就是消息 id，和线上的客户端逐个对得上，新包只能加在末尾，插在中间会让后面的 id 全部后移。
 * 每个包都带方向：不带方向时 Forge 允许双向收发，改装客户端能把服务端发的包发回来、让服务端去解码。</p>
 *
 * <p>客户端收的包这里只有编解码，处理函数在 {@code client/network} 里登记。</p>
 */
public final class KuvaPackets {

    /**
     * 主通道协议号，两端不同就在握手时拒绝。
     * <p>1.12.2 独立编号，从 1 起。握手只交换模组版本，协议号本身传不过去，改协议号时把 {@link #PROTOCOL_SINCE}
     * 改成这次发布的版本号，两端按它拒绝旧版。下面是 1.20.1 那边的历次改动，那边提一次这边跟着提一次。</p>
     * <ul>
     * <li>"6"：DamagePacket 改为传拆开的字段（伤害数字合并），字节流格式变更</li>
     * <li>"7"：WarframeModuleSyncPacket 追加武器类击杀叠层数组，字节流格式变更</li>
     * <li>"8"：新增 GuideConfigSyncPacket（冒险指南的服务端配置快照）。旧客户端收到不认识的包 id
     *     并不会断线（Forge 47 的 IndexedMessageCodec 只记一条 error 就丢弃；旧客户端本来也没有这套指南）；
     *     提版本是为了让旧客户端在握手阶段就被拒绝、看到明确的「版本不符」提示，强制所有人更新 jar。
     *     所以「新增 S2C 包」本身不是必须提版本的理由，改了已有包的字节格式才是</li>
     * <li>"9"：新增 KuvaFxPacket（音画效果包：玄骸 / 安魂 / 暴击 / 元素等演出的统一入口）。
     *     客户端要靠它放声音和特效，没有它的旧客户端会少掉整套音画，所以同样提版本强制更新</li>
     * <li>"10"：新增专属玄骸、档案、通讯、怜悯之击的包（LichStatePacket、LichArchiveRequestPacket、LichArchivePacket、
     *     KuvaCommPacket、MercyRequestPacket），DecryptionHudPacket 末尾追加揭示卡号。
     *     DecryptionHudPacket 的字节格式变了，旧客户端按老格式解码会错位，所以必须提版本</li>
     * <li>"11"：处决计划位新增四个套路编号和绕背方向位。字节长度没变，但旧客户端不认识新编号，
     *     会把新套路当成第一套演，和服务端的时间表、目标动作对不上，所以提版本强制更新</li>
     * <li>"12"：LichArchivePacket 的弱点抗性、适应、增幅几项换成整套战斗面板（四类倍率、生命、护甲、一刀、技能档位），
     *     字节格式变了，旧客户端解码会错位</li>
     * <li>"13"：玄骸血条分三段、加护盾：计划位的刀数改成 1~3（第 k 次处决捅 k 刀），怜悯之击多了「起身中」状态，
     *     玄骸多了护盾、段数的同步数据。旧客户端会把少刀数的处决演成三刀、实体同步数据也对不上，所以提版本</li>
     * <li>"14"：新增 NoticePacket（玩家提示改走提示条，聊天 / 动作栏退成客户端的备用显示）。
     *     服务端不再直接发聊天 / 动作栏，旧客户端不认识这个包，所有提示都会丢，所以提版本强制更新</li>
     * <li>"15"：DecryptionHudPacket 的破解（EVENT_COMPLETE）在名字后面追加三张卡扣完剩几次，
     *     字节格式变了，旧客户端解码会少读三个字节，所以提版本</li>
     * <li>"16"：新增 RivenCyclePacket（安魂之融裂罅循环的循环 / 挑选 / 都不要 / 换上请求）和 RivenCycleStatePacket（候选卡和结果码）。
     *     服务端不再在放进裂罅 + 赤毒时自动洗卡，旧客户端没有「循环」按钮、也不认识候选包，洗不了卡，所以提版本</li>
     * <li>"17"：LichArchivePacket 的没收物品从最多 54 件改成整份（最多 1024 件，另有字节预算），档案里能查看全部。
     *     旧客户端解码时按 54 截断，多出来的物品会被当成后面的字段读，整包错位，所以提版本。
     *     同一版还加了处决选择、感化、盟友和幻纹。实体同步数据加在 AbstractKuva 上会让所有子类的序号后移，
     *     新旧 jar 混连时握手管不到这个，只能靠协议号拦下：
     *     AbstractKuva 的 DATA_MERCY_CHOICE、计划位 bit 31、MercyChoicePacket、MercyChoiceOpenPacket；
     *     KuvaMasterEntity 的 ALLY_OF；LichStatePacket 末尾的幻纹款式（档案包里嵌着的那份跟着变），
     *     LichArchivePacket 末尾的盟友名册、名册上限、待领取件数，lastFate 多一个值 3（感化）；AllyCommandPacket；
     *     WarframeModuleSyncPacket 第 9 件（幻纹格）；EphemeraStatePacket；KuvaMasterEntity 的 LICH_EPHEMERA；EphemeraTunePacket</li>
     * <li>"18"：玄骸处决加了 LICH_F / G / H 三套（计划位编号 5～7，计划位格式没变），17 的客户端不认识这几个编号；
     *     感化收尾服务端不再把人拉回站位，离场和交还的 tick 也变了，17 的客户端演出和服务端的时间表对不上。
     *     封包字节格式和实体同步数据都没改，握手管不到这两处，所以提版本</li>
     * <li>"19"：主通道末尾增加下坠重击请求，旧服务端不认识该包。</li>
     * </ul>
     */
    public static final String PROTOCOL_VERSION = "2";

    /** 当前协议从哪个模组版本起用；对方的模组版本低于它就拒绝连接。两条通道共用。 */
    public static final String PROTOCOL_SINCE = "3.0.1";

    public static final PacketTable MAIN = PacketTable.builder("main", PROTOCOL_VERSION, "m")
            .toClient(DamagePacket.class, DamagePacket::encode, DamagePacket::decode)
            .toClient(ModuleDiscoveryPacket.class, ModuleDiscoveryPacket::encode, ModuleDiscoveryPacket::decode)
            .toServer(CodexGiveItemPacket.class, CodexGiveItemPacket::encode, CodexGiveItemPacket::decode,
                    CodexGiveItemPacket::handle)
            .toClient(WarframeModuleSyncPacket.class, WarframeModuleSyncPacket::encode, WarframeModuleSyncPacket::decode)
            .toClient(DecryptionHudPacket.class, DecryptionHudPacket::encode, DecryptionHudPacket::decode)
            .toServer(RequiemGateFillPacket.class, RequiemGateFillPacket::encode, RequiemGateFillPacket::decode,
                    RequiemGateFillPacket::handle)
            .toServer(CodexInstallModulePacket.class, CodexInstallModulePacket::encode, CodexInstallModulePacket::decode,
                    CodexInstallModulePacket::handle)
            .toClient(CodexActionResultPacket.class, CodexActionResultPacket::encode, CodexActionResultPacket::decode)
            .toClient(GuideConfigSyncPacket.class, GuideConfigSyncPacket::encode, GuideConfigSyncPacket::decode)
            .toClient(KuvaFxPacket.class, KuvaFxPacket::encode, KuvaFxPacket::decode)
            .toClient(LichStatePacket.class, LichStatePacket::encode, LichStatePacket::decode)
            .toServer(LichArchiveRequestPacket.class, LichArchiveRequestPacket::encode, LichArchiveRequestPacket::decode,
                    LichArchiveRequestPacket::handle)
            .toClient(LichArchivePacket.class, LichArchivePacket::encode, LichArchivePacket::decode)
            .toClient(KuvaCommPacket.class, KuvaCommPacket::encode, KuvaCommPacket::decode)
            .toServer(MercyRequestPacket.class, MercyRequestPacket::encode, MercyRequestPacket::decode,
                    MercyRequestPacket::handle)
            .toClient(NoticePacket.class, NoticePacket::encode, NoticePacket::decode)
            .toServer(RivenCyclePacket.class, RivenCyclePacket::encode, RivenCyclePacket::decode,
                    RivenCyclePacket::handle)
            .toClient(RivenCycleStatePacket.class, RivenCycleStatePacket::encode, RivenCycleStatePacket::decode)
            .toServer(MercyChoicePacket.class, MercyChoicePacket::encode, MercyChoicePacket::decode,
                    MercyChoicePacket::handle)
            .toClient(MercyChoiceOpenPacket.class, MercyChoiceOpenPacket::encode, MercyChoiceOpenPacket::decode)
            .toServer(AllyCommandPacket.class, AllyCommandPacket::encode, AllyCommandPacket::decode,
                    AllyCommandPacket::handle)
            .toClient(EphemeraStatePacket.class, EphemeraStatePacket::encode, EphemeraStatePacket::decode)
            .toServer(EphemeraTunePacket.class, EphemeraTunePacket::encode, EphemeraTunePacket::decode,
                    EphemeraTunePacket::handle)
            .toServer(MeleeSlamPacket.class, MeleeSlamPacket::encode, MeleeSlamPacket::decode, MeleeSlamPacket::handle)
            .build();

    public static final String ELEMENT_PROTOCOL_VERSION = "1";

    // 1.12.2 通道名最长 20 个字符，kuvalich:element_effect 超了，改叫 kuvalich:element
    public static final PacketTable ELEMENT = PacketTable.builder("element", ELEMENT_PROTOCOL_VERSION, "e")
            .toClient(ElementDebuffPacket.class, ElementDebuffPacket::encode, ElementDebuffPacket::decode)
            .build();

    private KuvaPackets() {
    }
}
