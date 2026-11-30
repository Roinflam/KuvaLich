package pers.roinflam.kuvalich.forge.forward.client;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.PhasedForwarder;
import pers.roinflam.kuvalich.bus.event.client.ClientPlayerNetworkEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.bus.event.client.ContainerScreenEvent;
import pers.roinflam.kuvalich.bus.event.client.CustomizeGuiOverlayEvent;
import pers.roinflam.kuvalich.bus.event.client.InputEvent;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.bus.event.client.LevelEvent;
import pers.roinflam.kuvalich.bus.event.client.MovementInputUpdateEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderFrameEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiLayerEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderHandEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLivingEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderPlayerEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderTooltipEvent;
import pers.roinflam.kuvalich.bus.event.client.ScreenEvent;
import pers.roinflam.kuvalich.bus.event.client.ViewportEvent;
import pers.roinflam.kuvalich.forge.forward.client.ForgeClientEvents.*;

import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 客户端事件从 Forge 总线转进本模组总线。只在物理客户端调 {@link #register()}，专用服上这个类和它碰到的客户端类都不加载。
 * <p>
 * 每种 Forge 事件在五档上各挂一个 {@code receiveCanceled = true} 的监听，第 N 档只跑本模组这一档的监听，
 * 本模组和别的模组监听之间的先后、改值、取消都和直接挂在 Forge 总线上一样。五档全挂，不按现在有没有监听省：
 * 以后的监听用了没挂的档会静默不触发。必须在模组构造期登记，挪到 setup 之后在各档里的位置就变了。
 * </p>
 */
public final class ClientForwarders {

    private static boolean registered;

    private ClientForwarders() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;

        forward(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn.class,
                ClientPlayerNetworkEvent.LoggingIn.class, LoggingIn.class, LoggingIn::new);
        forward(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut.class,
                ClientPlayerNetworkEvent.LoggingOut.class, LoggingOut.class, LoggingOut::new);
        forward(net.minecraftforge.client.event.ClientPlayerNetworkEvent.Clone.class,
                ClientPlayerNetworkEvent.Clone.class, Clone.class, Clone::new);

        forwardTick(TickEvent.ClientTickEvent.class,
                ClientTickEvent.Pre.class, ClientTickPre.class, ClientTickPre::new,
                ClientTickEvent.Post.class, ClientTickPost.class, ClientTickPost::new);
        forwardTick(TickEvent.RenderTickEvent.class,
                RenderFrameEvent.Pre.class, FramePre.class, FramePre::new,
                RenderFrameEvent.Post.class, FramePost.class, FramePost::new);

        // Forge 允许别的模组按自定义渲染类型加阶段；本模组的监听只认原版那 11 个，别的阶段不转
        forward(net.minecraftforge.client.event.RenderLevelStageEvent.class, RenderLevelStageEvent.class,
                LevelStage.class, LevelStage::new, e -> LevelStage.stageOf(e.getStage()) != null);
        KuvaBus.provideStages(RenderLevelStageEvent.class, LevelStage.forgeStages());

        forward(net.minecraftforge.client.event.RenderGuiEvent.Pre.class, RenderGuiEvent.Pre.class,
                GuiPre.class, GuiPre::new);
        forward(net.minecraftforge.client.event.RenderGuiEvent.Post.class, RenderGuiEvent.Post.class,
                GuiPost.class, GuiPost::new);
        forward(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre.class, RenderGuiLayerEvent.Pre.class,
                LayerPre.class, LayerPre::new);
        forward(net.minecraftforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress.class,
                CustomizeGuiOverlayEvent.BossEventProgress.class, BossProgress.class, BossProgress::new);
        forward(net.minecraftforge.client.event.CustomizeGuiOverlayEvent.DebugText.class,
                CustomizeGuiOverlayEvent.DebugText.class, DebugText.class, DebugText::new);

        forward(net.minecraftforge.client.event.ScreenEvent.Opening.class, ScreenEvent.Opening.class,
                ScreenOpening.class, ScreenOpening::new);
        forward(net.minecraftforge.client.event.ScreenEvent.Closing.class, ScreenEvent.Closing.class,
                ScreenClosing.class, ScreenClosing::new);
        forward(net.minecraftforge.client.event.ScreenEvent.Render.Pre.class, ScreenEvent.Render.Pre.class,
                ScreenRenderPre.class, ScreenRenderPre::new);
        forward(net.minecraftforge.client.event.ScreenEvent.Render.Post.class, ScreenEvent.Render.Post.class,
                ScreenRenderPost.class, ScreenRenderPost::new);
        forward(net.minecraftforge.client.event.ScreenEvent.MouseButtonPressed.Pre.class,
                ScreenEvent.MouseButtonPressed.Pre.class, ScreenMousePressedPre.class, ScreenMousePressedPre::new);
        forward(net.minecraftforge.client.event.ContainerScreenEvent.Render.Foreground.class,
                ContainerScreenEvent.Render.Foreground.class, ContainerForeground.class, ContainerForeground::new);

        forward(net.minecraftforge.event.entity.player.ItemTooltipEvent.class, ItemTooltipEvent.class,
                ItemTooltip.class, ItemTooltip::new);
        forward(net.minecraftforge.client.event.RenderTooltipEvent.GatherComponents.class,
                RenderTooltipEvent.GatherComponents.class, TooltipGather.class, TooltipGather::new);
        forward(net.minecraftforge.client.event.RenderTooltipEvent.Pre.class, RenderTooltipEvent.Pre.class,
                TooltipPre.class, TooltipPre::new);

        forward(net.minecraftforge.client.event.RenderPlayerEvent.Pre.class, RenderPlayerEvent.Pre.class,
                PlayerPre.class, PlayerPre::new);
        forward(net.minecraftforge.client.event.RenderPlayerEvent.Post.class, RenderPlayerEvent.Post.class,
                PlayerPost.class, PlayerPost::new);
        // Forge 的生物渲染事件带类型参数，按擦除后的类挂
        forward((Class) net.minecraftforge.client.event.RenderLivingEvent.Pre.class, RenderLivingEvent.Pre.class,
                LivingPre.class, e -> new LivingPre((net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?>) e));
        forward((Class) net.minecraftforge.client.event.RenderLivingEvent.Post.class, RenderLivingEvent.Post.class,
                LivingPost.class, e -> new LivingPost((net.minecraftforge.client.event.RenderLivingEvent.Post<?, ?>) e));
        forward(net.minecraftforge.client.event.RenderHandEvent.class, RenderHandEvent.class, Hand.class, Hand::new);

        forward(net.minecraftforge.client.event.ViewportEvent.ComputeFov.class, ViewportEvent.ComputeFov.class,
                Fov.class, Fov::new);
        forward(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles.class,
                ViewportEvent.ComputeCameraAngles.class, CameraAngles.class, CameraAngles::new);

        forward(net.minecraftforge.client.event.MovementInputUpdateEvent.class, MovementInputUpdateEvent.class,
                MovementInput.class, MovementInput::new);
        forward(net.minecraftforge.client.event.InputEvent.Key.class, InputEvent.Key.class, Key.class, Key::new);
        forward(net.minecraftforge.client.event.InputEvent.MouseButton.Post.class, InputEvent.MouseButton.Post.class,
                MouseButtonPost.class, MouseButtonPost::new);
        forward(net.minecraftforge.client.event.InputEvent.MouseScrollingEvent.class,
                InputEvent.MouseScrollingEvent.class, MouseScrolling.class, MouseScrolling::new);
        forward(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered.class,
                InputEvent.InteractionKeyMappingTriggered.class, InteractionKey.class, InteractionKey::new);

        forward(net.minecraftforge.event.level.LevelEvent.Unload.class, LevelEvent.Unload.class,
                LevelUnload.class, LevelUnload::new);
    }

    private static <P extends net.minecraftforge.fml.common.eventhandler.Event, W extends Event> void forward(
            Class<P> platformType, Class<? extends Event> busType, Class<W> wrapperType, Function<P, W> wrap) {
        forward(platformType, busType, wrapperType, wrap, null);
    }

    /**
     * 五档各挂一个转发监听。{@code filter} 不是 null 时只转它放行的事件；它只能看事件里不会变的东西，
     * 不然五档里放行的不一致，帧建了收不掉。
     */
    private static <P extends net.minecraftforge.fml.common.eventhandler.Event, W extends Event> void forward(
            Class<P> platformType, Class<? extends Event> busType, Class<W> wrapperType, Function<P, W> wrap,
            Predicate<P> filter) {
        checkWrapper(busType, wrapperType);
        PhasedForwarder<P, W> forwarder = new PhasedForwarder<>(KuvaBus.get(), wrapperType, wrap);
        for (EventPriority phase : EventPriority.values()) {
            // 按名字对，不按序号：Mohist 系混合端的总线多一档 MONITOR
            net.minecraftforge.fml.common.eventhandler.EventPriority p = net.minecraftforge.fml.common.eventhandler.EventPriority.valueOf(phase.name());
            if (filter == null) {
                MinecraftForge.EVENT_BUS.addListener(p, true, platformType, e -> forwarder.phase(e, phase));
            } else {
                MinecraftForge.EVENT_BUS.addListener(p, true, platformType, e -> {
                    if (filter.test(e)) {
                        forwarder.phase(e, phase);
                    }
                });
            }
        }
        KuvaBus.provide(busType);
    }

    /** Forge 的 tick 事件一个类按 {@code phase} 分 START / END 两次发，分别对到本模组的 Pre / Post，两个各是一个事件对象。 */
    private static <P extends TickEvent, A extends Event, B extends Event> void forwardTick(
            Class<P> platformType,
            Class<? extends Event> startType, Class<A> startWrapper, Function<P, A> startWrap,
            Class<? extends Event> endType, Class<B> endWrapper, Function<P, B> endWrap) {
        checkWrapper(startType, startWrapper);
        checkWrapper(endType, endWrapper);
        PhasedForwarder<P, A> start = new PhasedForwarder<>(KuvaBus.get(), startWrapper, startWrap);
        PhasedForwarder<P, B> end = new PhasedForwarder<>(KuvaBus.get(), endWrapper, endWrap);
        for (EventPriority phase : EventPriority.values()) {
            net.minecraftforge.fml.common.eventhandler.EventPriority p = net.minecraftforge.fml.common.eventhandler.EventPriority.valueOf(phase.name());
            MinecraftForge.EVENT_BUS.addListener(p, true, platformType, e -> {
                if (e.phase == TickEvent.Phase.START) {
                    start.phase(e, phase);
                } else {
                    end.phase(e, phase);
                }
            });
        }
        KuvaBus.provide(startType, endType);
    }

    private static void checkWrapper(Class<? extends Event> busType, Class<?> wrapperType) {
        if (!busType.isAssignableFrom(wrapperType)) {
            throw new IllegalArgumentException(wrapperType.getName() + " 不是 " + busType.getName() + " 的子类");
        }
    }
}
