package pers.roinflam.kuvalich.forge.forward;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.PhasedForwarder;

import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * Forge 侧把逻辑事件转发进 {@link KuvaBus}（客户端事件在 {@code client/ClientForwarders}）。
 * <p>
 * 每种 Forge 事件在 Forge 总线的五档上各挂一个 {@code receiveCanceled = true} 的监听，第 N 档只跑本模组总线上这一档的监听，
 * 本模组监听和别的模组监听之间的先后、改值、取消都和直接挂在 Forge 总线上一样。五档全挂，不按现有监听省，
 * 不然以后新监听用了没挂的档会静默不触发。
 * </p>
 * <p>
 * {@link #register} 必须在模组构造函数里调，不能挪到 setup：转发监听要和原来注解登记的监听一样在构造期进 Forge 的监听表，
 * 外部服务端模组 的掉落归属到加载完成才挂 LOWEST，靠的就是本模组的掉落倍率排在它前面。
 * </p>
 */
public final class Forwarders {

    private static boolean registered;

    private Forwarders() {
    }

    /** 装逻辑事件的转发，并在加载完成时核对「有监听的事件都有人转发」。只装一次。 */
    public static synchronized void register(EventBus modEventBus) {
        if (registered) {
            return;
        }
        registered = true;
        LogicForwards.register();
        modEventBus.addListener(net.minecraftforge.fml.common.eventhandler.EventPriority.NORMAL, false,
                FMLLoadCompleteEvent.class, e -> KuvaBus.verifyProvided());
    }

    /**
     * 转发一种 Forge 事件。{@code busType} 是监听写的事件类，{@code wrapperType} 是实际分发的类（它本身或直通包装子类）。
     * Forge 总线把子类事件也交给父类的监听，所以 {@code platformType} 的子类事件同样经过这里。
     */
    public static <P extends net.minecraftforge.fml.common.eventhandler.Event, W extends Event> void forward(
            Class<P> platformType, Class<? extends Event> busType, Class<W> wrapperType, Function<P, W> wrap) {
        Target<P> target = target(busType, wrapperType, wrap);
        for (EventPriority phase : EventPriority.values()) {
            // 按名字对：Mohist 系混合端的总线多一档 MONITOR，按序号会错位
            MinecraftForge.EVENT_BUS.addListener(forgePriority(phase), true, platformType,
                    e -> target.forwarder.phase(e, phase));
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
            MinecraftForge.EVENT_BUS.addListener(forgePriority(phase), true, platformType, e -> {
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
