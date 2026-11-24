package pers.roinflam.kuvalich.bus;

/**
 * 本模组自带事件总线上所有事件的基类。事件类都是本模组自己的，Forge / Fabric 共用：
 * Forge 侧是直通包装（读写落在 Forge 事件上），Fabric 侧是字段型实现，监听代码只认这里的类。
 * <p>
 * {@link #canceled} 是 {@link ICancellableEvent} 默认实现的取消标记；直通包装覆写 {@code isCanceled / setCanceled}，
 * 取消状态直接落在平台事件上。
 * </p>
 */
public abstract class Event {

    boolean canceled;

    protected Event() {
    }
}
