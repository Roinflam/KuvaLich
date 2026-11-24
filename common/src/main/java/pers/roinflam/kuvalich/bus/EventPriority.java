package pers.roinflam.kuvalich.bus;

/**
 * 监听优先级，五档，先 HIGHEST 后 LOWEST；同一档内按 {@link SubscribeEvent#order()} 从小到大，再按登记先后。
 * <p>
 * 和 Forge 的同名枚举按常量名对应（{@code valueOf(name())}），不按序号：Mohist 系混合端的事件总线多一档 MONITOR，
 * 按序号取会越界，启动即崩。注解里也不用 Forge 的枚举。
 * </p>
 */
public enum EventPriority {
    HIGHEST,
    HIGH,
    NORMAL,
    LOW,
    LOWEST
}
