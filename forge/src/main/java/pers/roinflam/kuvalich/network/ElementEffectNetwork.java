package pers.roinflam.kuvalich.network;

import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.simple.SimpleChannel;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformNetwork;
import pers.roinflam.kuvalich.network.packet.ElementDebuffPacket;
import pers.roinflam.kuvalich.platform.KuvaNet;
import pers.roinflam.kuvalich.platform.Services;

/**
 * 元素特效专用网络通道 {@code kuvalich:element_effect}，把元素 debuff 的视觉标记推给追踪该实体的客户端。
 * 和主通道分开是历史原因，通道名和协议号线上在用，不能并进主通道。包表在 {@link KuvaPackets#ELEMENT}。
 *
 * @author RoinFlam
 */
public final class ElementEffectNetwork {

    /** 只给比对包字节的测试用，登记后才有值 */
    public static SimpleChannel CHANNEL;

    public static void registerPackets() {
        Services.network().register(KuvaPackets.ELEMENT);
        CHANNEL = ForgePlatformNetwork.channel(KuvaPackets.ELEMENT.channel());
    }

    /** 发给追踪这个实体的玩家，不含实体自己。 */
    public static void sendToTrackers(Entity entity, ElementDebuffPacket packet) {
        KuvaNet.toTracking(entity, packet);
    }

    private ElementEffectNetwork() {
    }
}
