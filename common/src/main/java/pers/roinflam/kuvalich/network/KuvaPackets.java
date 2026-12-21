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
 * <p>表里的先后决定负载 id（{@code kuvalich:m0}…），新包只能加在末尾，插在中间会让后面的 id 全部后移。
 * 每个包都带方向，只按方向登记，改装客户端没法把服务端发的包发回来让服务端去解码。</p>
 *
 * <p>客户端收的包这里只有编解码，处理函数在 {@code client/network} 里登记。</p>
 */
public final class KuvaPackets {

    /**
     * 主通道协议号，两端不同就在握手时拒绝。1.21.1 版单独编号，从 "1" 起，和 1.20.1 版的号不相干
     * （两个版本本来就连不上）。改了已有包的字节格式、实体同步数据，或者旧客户端没有新包就少一块功能时才提；
     * 新加的包旧客户端用不上的不必提。
     * <ul>
     * <li>"1"：1.21.1 版第一版，包表和各包的字段同 1.20.1 版的 "18"，文字和物品改用 1.21.1 原版的编码</li>
     * <li>"2"：主通道末尾增加下坠重击请求，旧服务端不认识该包（同 1.20.1 版的 "19"）。</li>
     * </ul>
     */
    public static final String PROTOCOL_VERSION = "2";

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

    public static final PacketTable ELEMENT = PacketTable.builder("element_effect", ELEMENT_PROTOCOL_VERSION, "e")
            .toClient(ElementDebuffPacket.class, ElementDebuffPacket::encode, ElementDebuffPacket::decode)
            .build();

    private KuvaPackets() {
    }
}
