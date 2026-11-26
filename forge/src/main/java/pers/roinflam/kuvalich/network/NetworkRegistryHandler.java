package pers.roinflam.kuvalich.network;

import net.minecraftforge.network.simple.SimpleChannel;
import pers.roinflam.kuvalich.forge.platform.ForgePlatformNetwork;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.LogUtil;

/**
 * 登记主通道。包表和协议号在 {@link KuvaPackets}。
 */
public class NetworkRegistryHandler {

    public static void register() {
        LogUtil.info("开始注册网络通道...");
        Services.network().register(KuvaPackets.MAIN);
        LogUtil.info("网络通道注册成功,共注册 " + KuvaPackets.MAIN.entries().size() + " 个消息包");
    }

    /**
     * 主通道的 Forge 对象。还没改走 {@link pers.roinflam.kuvalich.platform.KuvaNet} 的发包点和比对包字节的测试在用，
     * 发包点都改完后只剩测试用。
     */
    public static SimpleChannel getChannel() {
        SimpleChannel channel = ForgePlatformNetwork.channel(KuvaPackets.MAIN.channel());
        if (channel == null) {
            throw new IllegalStateException("网络通道未初始化！请先调用register()方法。");
        }
        return channel;
    }
}
