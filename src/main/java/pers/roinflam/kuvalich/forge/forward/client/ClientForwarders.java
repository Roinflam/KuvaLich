package pers.roinflam.kuvalich.forge.forward.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiContainerEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.eventhandler.IEventListener;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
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
import pers.roinflam.kuvalich.forge.forward.client.ForgeClientEvents.*;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.render.Camera;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.WorldStage;
import pers.roinflam.kuvalich.mc112.util.Reflect;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 客户端事件从 Forge 总线转进本模组总线。只在物理客户端调 {@link #register()}，专用服上这个类和它碰到的客户端类都不加载。
 * <p>
 * 能一一对上的 Forge 事件在五档上各挂一个收已取消事件的监听，第 N 档只跑本模组这一档的监听，
 * 本模组和别的模组监听之间的先后、改值、取消都和直接挂在 Forge 总线上一样。五档全挂，不按现在有没有监听省：
 * 以后的监听用了没挂的档会静默不触发。要在预初始化里登记，晚了在各档里的位置就变了。
 * </p>
 * <p>
 * 1.12.2 的 Forge 总线没有运行期挂 lambda 的方法，按事件类取监听表、用总线编号直接登记（{@link #listen}）。
 * 对不上的几种（连接、换玩家实体、世界阶段、关界面）是自己拼出来的，在一个档里把本模组的五档一次发完。
 * </p>
 */
public final class ClientForwarders {

    private static boolean registered;
    private static int busId = -1;

    private static long frame;
    @Nullable
    private static GuiGraphics hud;
    private static long hudFrame = -1L;
    @Nullable
    private static GuiGraphics screen;
    private static long screenFrame = -1L;
    private static boolean afterWorldStage;
    private static final List<MultiBufferSource.BufferSource> ENTITY_BUFFERS = new ArrayList<>();
    private static WeakReference<Entity> lastPlayer = new WeakReference<>(null);

    private ClientForwarders() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;

        // 连接事件在网络线程上发，挪回主线程；1.12.2 连上时玩家实体还没有
        listen(FMLNetworkEvent.ClientConnectedToServerEvent.class, net.minecraftforge.fml.common.eventhandler.EventPriority.NORMAL,
                false, e -> onMainThread(() -> {
                    lastPlayer = new WeakReference<>(null);
                    KuvaBus.post(new LoggingIn());
                }));
        listen(FMLNetworkEvent.ClientDisconnectionFromServerEvent.class,
                net.minecraftforge.fml.common.eventhandler.EventPriority.NORMAL, false, e -> onMainThread(() -> {
                    lastPlayer = new WeakReference<>(null);
                    KuvaBus.post(new LoggingOut());
                }));
        // 换维度、重生时客户端换一个新的玩家实体：进世界的是 mc.player 且和上一个不是同一个
        listen(EntityJoinWorldEvent.class, net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST, false, e -> {
            if (e.getWorld().isRemote && e.getEntity() instanceof EntityPlayerSP
                    && e.getEntity() == Minecraft.getMinecraft().player) {
                Entity last = lastPlayer.get();
                lastPlayer = new WeakReference<>(e.getEntity());
                if (last != null && last != e.getEntity()) {
                    KuvaBus.post(new Clone());
                }
            }
        });
        KuvaBus.provide(ClientPlayerNetworkEvent.LoggingIn.class, ClientPlayerNetworkEvent.LoggingOut.class,
                ClientPlayerNetworkEvent.Clone.class);

        listen(TickEvent.RenderTickEvent.class, net.minecraftforge.fml.common.eventhandler.EventPriority.HIGHEST, true, e -> {
            if (e.phase == TickEvent.Phase.START) {
                frame++;
                afterWorldStage = false;
            }
        });
        forwardTick(TickEvent.ClientTickEvent.class,
                ClientTickEvent.Pre.class, ClientTickPre.class, ClientTickPre::new,
                ClientTickEvent.Post.class, ClientTickPost.class, ClientTickPost::new);
        forwardTick(TickEvent.RenderTickEvent.class,
                RenderFrameEvent.Pre.class, FramePre.class, FramePre::new,
                RenderFrameEvent.Post.class, FramePost.class, FramePost::new);

        listen(RenderWorldLastEvent.class, net.minecraftforge.fml.common.eventhandler.EventPriority.HIGHEST, true,
                e -> afterWorldStage = true);
        listen(RenderWorldLastEvent.class, net.minecraftforge.fml.common.eventhandler.EventPriority.NORMAL, true,
                ClientForwarders::postWorldStages);
        KuvaBus.provideStages(RenderLevelStageEvent.class, LevelStage.STAGES);
        forward(WorldEvent.Unload.class, LevelEvent.Unload.class, LevelUnload.class, LevelUnload::new,
                e -> e.getWorld().isRemote);

        // 最上面那几层要在整个 HUD 的 Post 转发之前画，所以比 Post 的转发先登记
        listen(RenderGameOverlayEvent.Post.class, net.minecraftforge.fml.common.eventhandler.EventPriority.HIGHEST, true,
                HudLayerHost::paintAboveAll);
        forward(RenderGameOverlayEvent.Pre.class, RenderGuiEvent.Pre.class, GuiPre.class, GuiPre::new,
                e -> e.getType() == RenderGameOverlayEvent.ElementType.ALL);
        forward(RenderGameOverlayEvent.Post.class, RenderGuiEvent.Post.class, GuiPost.class, GuiPost::new,
                e -> e.getType() == RenderGameOverlayEvent.ElementType.ALL);
        forward(RenderGameOverlayEvent.Pre.class, RenderGuiLayerEvent.Pre.class, LayerPre.class, LayerPre::new,
                LayerPre::accepts);
        forward(RenderGameOverlayEvent.BossInfo.class, CustomizeGuiOverlayEvent.BossEventProgress.class,
                BossProgress.class, BossProgress::new);
        forward(RenderGameOverlayEvent.Text.class, CustomizeGuiOverlayEvent.DebugText.class,
                DebugText.class, DebugText::new);
        after(RenderGameOverlayEvent.class, e -> flush(hud));

        forward(GuiOpenEvent.class, ScreenEvent.Opening.class, ScreenOpening.class, ScreenOpening::new);
        listen(GuiOpenEvent.class, net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST, false, e -> {
            GuiScreen current = Minecraft.getMinecraft().currentScreen;
            if (current != null && current != e.getGui()) {
                KuvaBus.post(new ScreenClosing(current));
            }
        });
        KuvaBus.provide(ScreenEvent.Closing.class);
        forward(GuiScreenEvent.DrawScreenEvent.Pre.class, ScreenEvent.Render.Pre.class,
                ScreenRenderPre.class, ScreenRenderPre::new);
        forward(GuiScreenEvent.DrawScreenEvent.Post.class, ScreenEvent.Render.Post.class,
                ScreenRenderPost.class, ScreenRenderPost::new);
        after(GuiScreenEvent.DrawScreenEvent.class, e -> flush(screen));
        forward(GuiScreenEvent.MouseInputEvent.Pre.class, ScreenEvent.MouseButtonPressed.Pre.class,
                ScreenMousePressedPre.class, ScreenMousePressedPre::new, ScreenMousePressedPre::accepts);
        forward(GuiContainerEvent.DrawForeground.class, ContainerScreenEvent.Render.Foreground.class,
                ContainerForeground.class, ContainerForeground::new);
        after(GuiContainerEvent.DrawForeground.class, e -> flush(screen));

        forward(net.minecraftforge.event.entity.player.ItemTooltipEvent.class, ItemTooltipEvent.class,
                ItemTooltip.class, ItemTooltip::new);
        forward(net.minecraftforge.client.event.RenderTooltipEvent.Pre.class, RenderTooltipEvent.Pre.class,
                TooltipPre.class, TooltipPre::new);
        forward(net.minecraftforge.client.event.RenderTooltipEvent.PostText.class, RenderTooltipEvent.PostText.class,
                TooltipPostText.class, TooltipPostText::new);

        forward(net.minecraftforge.client.event.RenderPlayerEvent.Pre.class, RenderPlayerEvent.Pre.class,
                PlayerPre.class, PlayerPre::new);
        forward(net.minecraftforge.client.event.RenderPlayerEvent.Post.class, RenderPlayerEvent.Post.class,
                PlayerPost.class, PlayerPost::new);
        // Forge 的生物渲染事件带类型参数，按擦除后的类挂
        forward((Class) net.minecraftforge.client.event.RenderLivingEvent.Pre.class, RenderLivingEvent.Pre.class,
                LivingPre.class, e -> new LivingPre((net.minecraftforge.client.event.RenderLivingEvent.Pre<?>) e));
        after((Class) net.minecraftforge.client.event.RenderLivingEvent.Pre.class, e -> flushEntityBuffers());
        forward((Class) net.minecraftforge.client.event.RenderLivingEvent.Post.class, RenderLivingEvent.Post.class,
                LivingPost.class, e -> new LivingPost((net.minecraftforge.client.event.RenderLivingEvent.Post<?>) e));
        after((Class) net.minecraftforge.client.event.RenderLivingEvent.Post.class, e -> flushEntityBuffers());
        forward(RenderSpecificHandEvent.class, RenderHandEvent.class, Hand.class, Hand::new);
        after(RenderSpecificHandEvent.class, e -> flushEntityBuffers());

        forward(EntityViewRenderEvent.FOVModifier.class, ViewportEvent.ComputeFov.class, Fov.class, Fov::new);
        forward(EntityViewRenderEvent.CameraSetup.class, ViewportEvent.ComputeCameraAngles.class,
                CameraAngles.class, CameraAngles::new);
        after(EntityViewRenderEvent.CameraSetup.class, e -> Camera.recordSetup(e.getYaw(), e.getPitch()));

        forward(InputUpdateEvent.class, MovementInputUpdateEvent.class, MovementInputWrapper.class,
                MovementInputWrapper::new);
        forward(net.minecraftforge.fml.common.gameevent.InputEvent.KeyInputEvent.class, InputEvent.Key.class,
                Key.class, Key::new);
        forward(net.minecraftforge.fml.common.gameevent.InputEvent.MouseInputEvent.class, InputEvent.MouseButton.Post.class,
                MouseButtonPost.class, MouseButtonPost::new, MouseButtonPost::accepts);
        forward(MouseEvent.class, InputEvent.MouseScrollingEvent.class, MouseScrolling.class, MouseScrolling::new,
                MouseScrolling::accepts);
    }

    // ==================== 给包装和客户端入口用的 ====================

    /** HUD 共用的画布（每帧第一次取时重读缩放）。HUD 事件分发完会画掉攒着的。 */
    public static GuiGraphics hudGraphics() {
        GuiGraphics g = hud;
        if (g == null) {
            g = new GuiGraphics(Minecraft.getMinecraft());
            hud = g;
        }
        if (hudFrame != frame) {
            hudFrame = frame;
            g.begin();
        }
        return g;
    }

    /** 界面事件共用的画布。 */
    public static GuiGraphics screenGraphics() {
        GuiGraphics g = screen;
        if (g == null) {
            g = new GuiGraphics(Minecraft.getMinecraft());
            screen = g;
        }
        if (screenFrame != frame) {
            screenFrame = frame;
            g.begin();
        }
        return g;
    }

    /** 这一帧是不是已经过了世界阶段（之后的视野事件是画手那次）。 */
    static boolean afterWorldStage() {
        return afterWorldStage;
    }

    static MultiBufferSource.BufferSource pendingEntityBuffers(double x, double y, double z) {
        MultiBufferSource.BufferSource b = MultiBufferSource.offset(x, y, z);
        ENTITY_BUFFERS.add(b);
        return b;
    }

    private static void flushEntityBuffers() {
        if (ENTITY_BUFFERS.isEmpty()) {
            return;
        }
        for (MultiBufferSource.BufferSource b : ENTITY_BUFFERS) {
            b.endBatch();
        }
        ENTITY_BUFFERS.clear();
    }

    private static void flush(@Nullable GuiGraphics g) {
        if (g != null) {
            g.flush();
        }
    }

    private static void postWorldStages(RenderWorldLastEvent e) {
        if (!KuvaBus.hasListeners(RenderLevelStageEvent.class)) {
            return;
        }
        for (EventStage stage : LevelStage.STAGES) {
            WorldStage.Context ctx = WorldStage.begin(e.getPartialTicks());
            try {
                KuvaBus.post(new LevelStage(stage, ctx));
            } finally {
                WorldStage.end();
            }
        }
    }

    private static void onMainThread(Runnable task) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.isCallingFromMinecraftThread()) {
            task.run();
        } else {
            mc.addScheduledTask(task);
        }
    }

    // ==================== 挂监听 ====================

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
            @Nullable Predicate<P> filter) {
        checkWrapper(busType, wrapperType);
        PhasedForwarder<P, W> forwarder = new PhasedForwarder<>(KuvaBus.get(), wrapperType, wrap);
        for (EventPriority phase : EventPriority.values()) {
            // 按名字对，不按序号：混合端的总线可能多一档
            net.minecraftforge.fml.common.eventhandler.EventPriority p =
                    net.minecraftforge.fml.common.eventhandler.EventPriority.valueOf(phase.name());
            if (filter == null) {
                listen(platformType, p, true, e -> forwarder.phase(e, phase));
            } else {
                listen(platformType, p, true, e -> {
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
            net.minecraftforge.fml.common.eventhandler.EventPriority p =
                    net.minecraftforge.fml.common.eventhandler.EventPriority.valueOf(phase.name());
            listen(platformType, p, true, e -> {
                if (e.phase == TickEvent.Phase.START) {
                    start.phase(e, phase);
                } else {
                    end.phase(e, phase);
                }
            });
        }
        KuvaBus.provide(startType, endType);
    }

    /** 在最低档、本模组的转发之后挂一个收尾（同一档里先登记的先跑），被取消的事件也跑。 */
    private static <P extends net.minecraftforge.fml.common.eventhandler.Event> void after(Class<P> platformType,
                                                                                         Consumer<P> action) {
        listen(platformType, net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST, true, action);
    }

    /**
     * 往 Forge 总线上挂一个监听。事件类要有无参构造（Forge 的事件改写会补上），用它取监听表，
     * 再用总线编号登记；{@code receiveCanceled} 为 false 时自己跳过已取消的。
     */
    @SuppressWarnings("unchecked")
    static <T extends net.minecraftforge.fml.common.eventhandler.Event> void listen(
            Class<T> type, net.minecraftforge.fml.common.eventhandler.EventPriority priority, boolean receiveCanceled,
            Consumer<T> consumer) {
        IEventListener listener = e -> {
            if (!receiveCanceled && e.isCancelable() && e.isCanceled()) {
                return;
            }
            consumer.accept((T) e);
        };
        try {
            net.minecraftforge.fml.common.eventhandler.Event probe = type.getConstructor().newInstance();
            probe.getListenerList().register(busId(), priority, listener);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("挂不上 Forge 事件监听：" + type.getName(), ex);
        }
    }

    private static int busId() {
        if (busId < 0) {
            Field f = Reflect.field(EventBus.class, "busID", "busID");
            Integer id = Reflect.get(f, MinecraftForge.EVENT_BUS);
            busId = id;
        }
        return busId;
    }

    private static void checkWrapper(Class<? extends Event> busType, Class<?> wrapperType) {
        if (!busType.isAssignableFrom(wrapperType)) {
            throw new IllegalArgumentException(wrapperType.getName() + " 不是 " + busType.getName() + " 的子类");
        }
    }
}
