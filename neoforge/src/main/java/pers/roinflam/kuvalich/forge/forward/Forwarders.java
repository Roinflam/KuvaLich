package pers.roinflam.kuvalich.forge.forward;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.PhasedForwarder;

import javax.annotation.Nullable;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * NeoForge 侧把逻辑事件转发进 {@link KuvaBus}（客户端事件在 {@code client/ClientForwarders}）。
 * <p>
 * 每种 NeoForge 事件在 NeoForge 总线的五档上各挂一个 {@code receiveCanceled = true} 的监听，第 N 档只跑本模组总线上这一档的监听，
 * 本模组监听和别的模组监听之间的先后、改值、取消都和直接挂在 NeoForge 总线上一样。五档全挂，不按现有监听省，
 * 不然以后新监听用了没挂的档会静默不触发。
 * </p>
 * <p>
 * {@link #register} 必须在模组构造函数里调，不能挪到 setup：转发监听要和原来注解登记的监听一样在构造期进 NeoForge 的监听表，
 * 别的模组到加载完成才挂的 LOWEST 监听（比如掉落归属）要排在本模组的掉落倍率后面。
 * </p>
 * <p>
 * 只挂叶子事件类：NeoForge 的总线不许给抽象事件类挂监听。
 * </p>
 */
public final class Forwarders {

    private static boolean registered;

    private Forwarders() {
    }

    /** 装逻辑事件的转发，并在加载完成时核对「有监听的事件都有人转发」。只装一次。 */
    public static synchronized void register(IEventBus modEventBus) {
        if (registered) {
            return;
        }
        registered = true;
        LogicForwards.register();
        modEventBus.addListener(FMLLoadCompleteEvent.class, e -> KuvaBus.verifyProvided());
    }

    /**
     * 转发一种 NeoForge 事件。{@code busType} 是监听写的事件类，{@code wrapperType} 是实际分发的类（它本身或直通包装子类）。
     * NeoForge 总线把子类事件也交给父类的监听，所以 {@code platformType} 的子类事件同样经过这里。
     */
    public static <P extends net.neoforged.bus.api.Event, W extends Event> void forward(
            Class<P> platformType, Class<? extends Event> busType, Class<W> wrapperType, Function<P, W> wrap) {
        forward(platformType, busType, wrapperType, wrap, null);
    }

    /** {@code filter} 不为空时，它判 false 的平台事件不进本模组总线（每档各判一次）。 */
    public static <P extends net.neoforged.bus.api.Event, W extends Event> void forward(
            Class<P> platformType, Class<? extends Event> busType, Class<W> wrapperType, Function<P, W> wrap,
            @Nullable Predicate<P> filter) {
        if (!busType.isAssignableFrom(wrapperType)) {
            throw new IllegalArgumentException(wrapperType.getName() + " 不是 " + busType.getName() + " 的子类");
        }
        PhasedForwarder<P, W> forwarder = new PhasedForwarder<>(KuvaBus.get(), wrapperType, wrap);
        for (EventPriority phase : EventPriority.values()) {
            // 按名字对：有的服务端的总线在五档之外另加优先级，按序号会错位
            NeoForge.EVENT_BUS.addListener(neoPriority(phase), true, platformType, e -> {
                if (filter == null || filter.test(e)) {
                    forwarder.phase(e, phase);
                }
            });
        }
        KuvaBus.provide(busType);
    }

    /** 监听的事件类就是分发的类（没有包装子类）时用。 */
    public static <P extends net.neoforged.bus.api.Event, W extends Event> void forward(
            Class<P> platformType, Class<W> busType, Function<P, W> wrap) {
        forward(platformType, busType, busType, wrap);
    }

    private static net.neoforged.bus.api.EventPriority neoPriority(EventPriority phase) {
        return net.neoforged.bus.api.EventPriority.valueOf(phase.name());
    }
}
