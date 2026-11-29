package pers.roinflam.kuvalich.forge.forward.client;

import net.neoforged.neoforge.common.NeoForge;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.EventStage;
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
import pers.roinflam.kuvalich.client.LevelStageShim;
import pers.roinflam.kuvalich.forge.forward.client.ForgeClientEvents.*;

import java.util.function.Function;

/**
 * 客户端事件从 NeoForge 总线转进本模组总线。只在物理客户端调 {@link #register()}，专用服上这个类和它碰到的客户端类都不加载。
 * <p>
 * 每种 NeoForge 事件在五档上各挂一个 {@code receiveCanceled = true} 的监听，第 N 档只跑本模组这一档的监听，
 * 本模组和别的模组监听之间的先后、改值、取消都和直接挂在 NeoForge 总线上一样。五档全挂，不按现在有没有监听省：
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

        forward(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn.class,
                ClientPlayerNetworkEvent.LoggingIn.class, LoggingIn.class, LoggingIn::new);
        forward(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut.class,
                ClientPlayerNetworkEvent.LoggingOut.class, LoggingOut.class, LoggingOut::new);
        forward(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.Clone.class,
                ClientPlayerNetworkEvent.Clone.class, Clone.class, Clone::new);

        forward(net.neoforged.neoforge.client.event.ClientTickEvent.Pre.class, ClientTickEvent.Pre.class,
                ClientTickPre.class, ClientTickPre::new);
        forward(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class, ClientTickEvent.Post.class,
                ClientTickPost.class, ClientTickPost::new);
        forward(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, RenderFrameEvent.Pre.class,
                FramePre.class, FramePre::new);
        forward(net.neoforged.neoforge.client.event.RenderFrameEvent.Post.class, RenderFrameEvent.Post.class,
                FramePost.class, FramePost::new);

        forwardLevelStages();

        forward(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre.class, RenderGuiEvent.Pre.class,
                GuiPre.class, GuiPre::new);
        forward(net.neoforged.neoforge.client.event.RenderGuiEvent.Post.class, RenderGuiEvent.Post.class,
                GuiPost.class, GuiPost::new);
        forward(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre.class, RenderGuiLayerEvent.Pre.class,
                LayerPre.class, LayerPre::new);
        forward(net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress.class,
                CustomizeGuiOverlayEvent.BossEventProgress.class, BossProgress.class, BossProgress::new);
        forward(net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent.DebugText.class,
                CustomizeGuiOverlayEvent.DebugText.class, DebugText.class, DebugText::new);

        forward(net.neoforged.neoforge.client.event.ScreenEvent.Opening.class, ScreenEvent.Opening.class,
                ScreenOpening.class, ScreenOpening::new);
        forward(net.neoforged.neoforge.client.event.ScreenEvent.Closing.class, ScreenEvent.Closing.class,
                ScreenClosing.class, ScreenClosing::new);
        forward(net.neoforged.neoforge.client.event.ScreenEvent.Render.Pre.class, ScreenEvent.Render.Pre.class,
                ScreenRenderPre.class, ScreenRenderPre::new);
        forward(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post.class, ScreenEvent.Render.Post.class,
                ScreenRenderPost.class, ScreenRenderPost::new);
        forward(net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre.class,
                ScreenEvent.MouseButtonPressed.Pre.class, ScreenMousePressedPre.class, ScreenMousePressedPre::new);
        forward(net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Foreground.class,
                ContainerScreenEvent.Render.Foreground.class, ContainerForeground.class, ContainerForeground::new);

        forward(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent.class, ItemTooltipEvent.class,
                ItemTooltip.class, ItemTooltip::new);
        forward(net.neoforged.neoforge.client.event.RenderTooltipEvent.GatherComponents.class,
                RenderTooltipEvent.GatherComponents.class, TooltipGather.class, TooltipGather::new);
        forward(net.neoforged.neoforge.client.event.RenderTooltipEvent.Pre.class, RenderTooltipEvent.Pre.class,
                TooltipPre.class, TooltipPre::new);

        forward(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre.class, RenderPlayerEvent.Pre.class,
                PlayerPre.class, PlayerPre::new);
        forward(net.neoforged.neoforge.client.event.RenderPlayerEvent.Post.class, RenderPlayerEvent.Post.class,
                PlayerPost.class, PlayerPost::new);
        // 生物渲染事件带类型参数，按擦除后的类挂
        forward((Class) net.neoforged.neoforge.client.event.RenderLivingEvent.Pre.class, RenderLivingEvent.Pre.class,
                LivingPre.class, e -> new LivingPre((net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?>) e));
        forward((Class) net.neoforged.neoforge.client.event.RenderLivingEvent.Post.class, RenderLivingEvent.Post.class,
                LivingPost.class, e -> new LivingPost((net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?>) e));
        forward(net.neoforged.neoforge.client.event.RenderHandEvent.class, RenderHandEvent.class, Hand.class, Hand::new);

        forward(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov.class, ViewportEvent.ComputeFov.class,
                Fov.class, Fov::new);
        forward(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles.class,
                ViewportEvent.ComputeCameraAngles.class, CameraAngles.class, CameraAngles::new);

        forward(net.neoforged.neoforge.client.event.MovementInputUpdateEvent.class, MovementInputUpdateEvent.class,
                MovementInput.class, MovementInput::new);
        forward(net.neoforged.neoforge.client.event.InputEvent.Key.class, InputEvent.Key.class, Key.class, Key::new);
        forward(net.neoforged.neoforge.client.event.InputEvent.MouseButton.Post.class, InputEvent.MouseButton.Post.class,
                MouseButtonPost.class, MouseButtonPost::new);
        forward(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent.class,
                InputEvent.MouseScrollingEvent.class, MouseScrolling.class, MouseScrolling::new);
        forward(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered.class,
                InputEvent.InteractionKeyMappingTriggered.class, InteractionKey.class, InteractionKey::new);

        forward(net.neoforged.neoforge.event.level.LevelEvent.Unload.class, LevelEvent.Unload.class,
                LevelUnload.class, LevelUnload::new);
    }

    private static <P extends net.neoforged.bus.api.Event, W extends Event> void forward(
            Class<P> platformType, Class<? extends Event> busType, Class<W> wrapperType, Function<P, W> wrap) {
        checkWrapper(busType, wrapperType);
        PhasedForwarder<P, W> forwarder = new PhasedForwarder<>(KuvaBus.get(), wrapperType, wrap);
        for (EventPriority phase : EventPriority.values()) {
            // 按名字对，不按序号：Mohist 系混合端的总线多一档 MONITOR
            net.neoforged.bus.api.EventPriority p = net.neoforged.bus.api.EventPriority.valueOf(phase.name());
            NeoForge.EVENT_BUS.addListener(p, true, platformType, e -> forwarder.phase(e, phase));
        }
        KuvaBus.provide(busType);
    }

    /**
     * 世界渲染阶段：每档各套一次垫片再分发，不整次套一层，档与档之间别的模组的监听看到的是 1.21.1 原本的状态。
     * 别的模组按自定义渲染类型加的阶段不转，本模组的监听只认原版那 11 个；阶段在五档里不会变，放行的一致。
     */
    private static void forwardLevelStages() {
        Class<net.neoforged.neoforge.client.event.RenderLevelStageEvent> platformType =
                net.neoforged.neoforge.client.event.RenderLevelStageEvent.class;
        checkWrapper(RenderLevelStageEvent.class, LevelStage.class);
        PhasedForwarder<net.neoforged.neoforge.client.event.RenderLevelStageEvent, LevelStage> forwarder =
                new PhasedForwarder<>(KuvaBus.get(), LevelStage.class, LevelStage::new);
        for (EventPriority phase : EventPriority.values()) {
            net.neoforged.bus.api.EventPriority p = net.neoforged.bus.api.EventPriority.valueOf(phase.name());
            NeoForge.EVENT_BUS.addListener(p, true, platformType, e -> {
                EventStage stage = LevelStage.stageOf(e.getStage());
                if (stage != null) {
                    LevelStageShim.dispatch(stage, () -> forwarder.phase(e, phase));
                }
            });
        }
        KuvaBus.provide(RenderLevelStageEvent.class);
        KuvaBus.provideStages(RenderLevelStageEvent.class, LevelStage.neoStages());
    }

    private static void checkWrapper(Class<? extends Event> busType, Class<?> wrapperType) {
        if (!busType.isAssignableFrom(wrapperType)) {
            throw new IllegalArgumentException(wrapperType.getName() + " 不是 " + busType.getName() + " 的子类");
        }
    }
}
