package pers.roinflam.kuvalich.platform;

/**
 * 平台能力：common 里要问平台的事都经这里，实现在两个平台模块里，经 {@link Services#platform()} 取。
 */
public interface Platform {

    /** 当前进程是不是客户端（含单人游戏）。专用服上为 false。 */
    boolean isClient();

    /** 是不是开发环境（Gradle 起的运行、测试服），正式安装的 jar 里为 false。 */
    boolean isDevEnv();
}
