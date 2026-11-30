package pers.roinflam.kuvalich.network;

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
}
