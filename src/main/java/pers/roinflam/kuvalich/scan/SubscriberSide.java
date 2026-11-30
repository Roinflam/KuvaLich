package pers.roinflam.kuvalich.scan;

/**
 * 订阅类在哪一端登记，对应订阅注解上的 {@code side}。清单里按常量名原样写，改名会让旧清单读不出来，只许追加。
 */
public enum SubscriberSide {
    /** 两端都登记 */
    BOTH,
    /** 只在客户端登记：监听里用到客户端类，专用服上不能加载 */
    CLIENT
}
