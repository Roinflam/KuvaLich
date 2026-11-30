package pers.roinflam.kuvalich.bus;

import java.lang.ref.WeakReference;

/**
 * 直通包装对平台事件的引用。只能弱引用：包装对象是 {@link PhasedForwarder} 弱键表里的值，值强引用键的话键永远回收不了。
 * <p>
 * 分发期间平台事件由平台总线的调用栈拴着，读写正常；分发结束后再读会抛 {@link IllegalStateException}。
 * 所以监听不能把事件对象留到分发之外再读，要的值当场取出来。
 * </p>
 */
public final class WeakEventRef<P> {

    private final WeakReference<P> ref;

    public WeakEventRef(P platformEvent) {
        this.ref = new WeakReference<>(platformEvent);
    }

    public P get() {
        P p = ref.get();
        if (p == null) {
            throw new IllegalStateException("平台事件已经分发完并被回收，不能在分发结束后再读写事件对象");
        }
        return p;
    }
}
