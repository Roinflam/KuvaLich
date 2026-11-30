package pers.roinflam.kuvalich.forge.forward;

import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.eventhandler.IEventListener;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.PhasedForwarder;
import pers.roinflam.kuvalich.mc112.util.Reflect;
import pers.roinflam.kuvalich.mc112.util.ServerLifecycle;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Forge 侧把逻辑事件转发进 {@link KuvaBus}（客户端事件在 {@code client/ClientForwarders}）。
 * <p>
 * 每种 Forge 事件在 Forge 总线的五档上各挂一个监听，不管事件取没取消都会收到，第 N 档只跑本模组总线上这一档的监听，
 * 本模组监听和别的模组监听之间的先后、改值、取消都和直接挂在 Forge 总线上一样。五档全挂，不按现有监听省，
 * 不然以后新监听用了没挂的档会静默不触发。
 * </p>
 * <p>
 * {@link #register} 在 preInit 里调：转发监听要在别的模组 init 之后挂的监听之前进 Forge 的监听表，
 * 同一档里先登记的先跑。
 * </p>
 */
public final class Forwarders {

    private static boolean registered;
    @Nullable
    private static EventBus bus;
    private static int busId;

    private Forwarders() {
    }

    /** 装逻辑事件的转发，并在加载完成时核对「有监听的事件都有人转发」。只装一次。传 Forge 主总线。 */
    public static synchronized void register(EventBus forgeBus) {
        if (registered) {
            return;
        }
        registered = true;
        bind(forgeBus);
        LogicForwards.register();
        ServerLifecycle.listen(FMLLoadCompleteEvent.class, e -> KuvaBus.verifyProvided());
    }

    // 1.12.2 的 EventBus 没有运行期挂监听的公开方法，只能按总线编号直接往事件类的监听表里登记
    private static synchronized void bind(EventBus forgeBus) {
        if (bus != null) {
            return;
        }
        Field f = Reflect.fieldOrNull(EventBus.class, "busID", "busID");
        if (f == null) {
            throw new IllegalStateException("当前服务端的 Forge 事件总线没有 busID 字段，事件转发挂不上");
        }
        busId = Reflect.<Integer>get(f, forgeBus);
        bus = forgeBus;
    }

    /**
     * 往 Forge 总线的某一档直接挂一个监听，取消了的事件也会收到。
     * 事件类要能无参构造（Forge 加载时给每个事件类补了无参构造），拿它取这个类的监听表。
     */
    @SuppressWarnings("unchecked")
    public static <P extends net.minecraftforge.fml.common.eventhandler.Event> void listen(
            Class<P> platformType, net.minecraftforge.fml.common.eventhandler.EventPriority priority,
            Consumer<P> listener) {
        if (bus == null) {
            throw new IllegalStateException("转发还没装：先调 Forwarders.register");
        }
        net.minecraftforge.fml.common.eventhandler.Event probe;
        try {
            probe = platformType.getConstructor().newInstance();
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new IllegalStateException("取不到 " + platformType.getName() + " 的监听表", e);
        }
        IEventListener l = e -> listener.accept((P) e);
        probe.getListenerList().register(busId, priority, l);
    }

    /**
     * 转发一种 Forge 事件。{@code busType} 是监听写的事件类，{@code wrapperType} 是实际分发的类（它本身或直通包装子类）。
     * Forge 总线把子类事件也交给父类的监听，所以 {@code platformType} 的子类事件同样经过这里。
     */
    public static <P extends net.minecraftforge.fml.common.eventhandler.Event, W extends Event> void forward(
            Class<P> platformType, Class<? extends Event> busType, Class<W> wrapperType, Function<P, W> wrap) {
        Target<P> target = target(busType, wrapperType, wrap);
        for (EventPriority phase : EventPriority.values()) {
            listen(platformType, forgePriority(phase), e -> target.forwarder.phase(e, phase));
        }
        KuvaBus.provide(busType);
    }

    /** 监听的事件类就是分发的类（没有包装子类）时用。 */
    public static <P extends net.minecraftforge.fml.common.eventhandler.Event, W extends Event> void forward(
            Class<P> platformType, Class<W> busType, Function<P, W> wrap) {
        forward(platformType, busType, busType, wrap);
    }

    /**
     * Forge 的 tick 事件同一个类按 {@code phase} 分 START / END 两次发，分别对到本模组的 Pre / Post。
     * 不要的那一相传 null。START、END 是两个事件对象，各走各的分档分发器。
     */
    public static <P extends TickEvent> void forwardTick(Class<P> platformType, @Nullable Target<P> start,
                                                         @Nullable Target<P> end) {
        for (EventPriority phase : EventPriority.values()) {
            listen(platformType, forgePriority(phase), e -> {
                Target<P> t = e.phase == TickEvent.Phase.START ? start : end;
                if (t != null) {
                    t.forwarder.phase(e, phase);
                }
            });
        }
        if (start != null) {
            KuvaBus.provide(start.busType);
        }
        if (end != null) {
            KuvaBus.provide(end.busType);
        }
    }

    public static <P, W extends Event> Target<P> target(Class<? extends Event> busType, Class<W> wrapperType,
                                                        Function<P, W> wrap) {
        if (!busType.isAssignableFrom(wrapperType)) {
            throw new IllegalArgumentException(wrapperType.getName() + " 不是 " + busType.getName() + " 的子类");
        }
        return new Target<>(busType, new PhasedForwarder<>(KuvaBus.get(), wrapperType, wrap));
    }

    // 按名字对：混合端的总线可能多出档位，按序号会错位
    private static net.minecraftforge.fml.common.eventhandler.EventPriority forgePriority(EventPriority phase) {
        return net.minecraftforge.fml.common.eventhandler.EventPriority.valueOf(phase.name());
    }

    /** 一种本模组事件的转发目标：声明给总线的事件类和它的分档分发器。 */
    public static final class Target<P> {
        final Class<? extends Event> busType;
        final PhasedForwarder<P, ?> forwarder;

        private Target(Class<? extends Event> busType, PhasedForwarder<P, ?> forwarder) {
            this.busType = busType;
            this.forwarder = forwarder;
        }
    }
}
