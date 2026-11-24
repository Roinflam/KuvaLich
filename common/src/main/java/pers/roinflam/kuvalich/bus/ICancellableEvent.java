package pers.roinflam.kuvalich.bus;

/**
 * 可取消的事件，语义照 Forge 的总线：某个监听取消之后，后面 {@code receiveCanceled = false} 的监听跳过，
 * {@code receiveCanceled = true} 的照常收到、读得到取消，也能撤销。
 * <p>
 * 默认实现记在 {@link Event} 的字段上；Forge 的直通包装覆写这两个方法，读写 Forge 事件本身的取消状态，
 * 本模组和别的模组互相看得见。只能由 {@link Event} 的子类实现。
 * </p>
 */
public interface ICancellableEvent {

    default boolean isCanceled() {
        return ((Event) this).canceled;
    }

    default void setCanceled(boolean canceled) {
        ((Event) this).canceled = canceled;
    }
}
