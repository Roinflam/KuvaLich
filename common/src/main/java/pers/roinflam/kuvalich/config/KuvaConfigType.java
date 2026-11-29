package pers.roinflam.kuvalich.config;

/**
 * 配置文件的类型。common 的编译类路径上没有加载器的 ModConfig.Type（Forge Config API Port 给 common 用的构件里没有），
 * 平台入口收到配置事件时按名字换成这个：{@code KuvaConfigType.valueOf(type.name())}。
 */
public enum KuvaConfigType {
    COMMON,
    CLIENT,
    SERVER,
    STARTUP
}
