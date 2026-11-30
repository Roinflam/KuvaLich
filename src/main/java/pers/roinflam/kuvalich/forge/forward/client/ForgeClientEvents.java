package pers.roinflam.kuvalich.forge.forward.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.BossInfoClient;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.MovementInput;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiContainerEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.bus.WeakEventRef;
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
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.Keys;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.render.Camera;
import pers.roinflam.kuvalich.mc112.render.MultiBufferSource;
import pers.roinflam.kuvalich.mc112.render.WorldStage;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.util.Reflect;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 客户端事件的包装。能直通的读、写、取消都落在 Forge 事件本身上，本模组和别的模组互相看得见；
 * 只弱引用 Forge 事件（{@link WeakEventRef}），分发结束后不能再读。
 * <p>
 * 1.12.2 没有的东西在这里补：界面画布、实体事件的姿态和缓冲、世界阶段的镜头矩阵。
 * 实体事件的姿态是 CPU 上的、从实体原点算起（同 1.20.1），不动 GL；要让原版模型跟着挪得自己推 GL 矩阵。
 * 缓冲画的时候平移到实体那里，事件分发完由转发统一画掉。
 * </p>
 */
final class ForgeClientEvents {

    private ForgeClientEvents() {
    }

    // ==================== 连接、tick、帧 ====================

    static final class LoggingIn extends ClientPlayerNetworkEvent.LoggingIn {
    }

    static final class LoggingOut extends ClientPlayerNetworkEvent.LoggingOut {
    }

    static final class Clone extends ClientPlayerNetworkEvent.Clone {
    }

    static final class ClientTickPre extends ClientTickEvent.Pre {
        ClientTickPre(TickEvent.ClientTickEvent e) {
        }
    }

    static final class ClientTickPost extends ClientTickEvent.Post {
        ClientTickPost(TickEvent.ClientTickEvent e) {
        }
    }

    // renderTickTime 是 final 字段，抄下来和直通读一样
    static final class FramePre extends RenderFrameEvent.Pre {
        private final float partialTick;

        FramePre(TickEvent.RenderTickEvent e) {
            this.partialTick = e.renderTickTime;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }
    }

    static final class FramePost extends RenderFrameEvent.Post {
        private final float partialTick;

        FramePost(TickEvent.RenderTickEvent e) {
            this.partialTick = e.renderTickTime;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }
    }

    // ==================== 世界 ====================

    /**
     * 1.12.2 只有 {@code RenderWorldLastEvent} 一个世界阶段（雨雪之后、手之前），按 1.20.1 的先后接连发
     * {@link #STAGES} 这几个阶段，每个阶段一个事件对象，场子见 {@link WorldStage}。
     */
    static final class LevelStage extends RenderLevelStageEvent {
        static final EventStage[] STAGES = {EventStage.AFTER_PARTICLES, EventStage.AFTER_WEATHER, EventStage.AFTER_LEVEL};

        private final EventStage stage;
        private final WorldStage.Context ctx;

        LevelStage(EventStage stage, WorldStage.Context ctx) {
            this.stage = stage;
            this.ctx = ctx;
        }

        @Override
        public EventStage getStage() {
            return stage;
        }

        @Override
        public PoseStack getPoseStack() {
            return ctx.pose;
        }

        @Override
        public Matrix4f getProjectionMatrix() {
            return ctx.projection;
        }

        @Override
        public float getPartialTick() {
            return ctx.partialTick;
        }

        @Override
        public Camera getCamera() {
            return Camera.main();
        }

        @Override
        public Frustum getFrustum() {
            return ctx.frustum;
        }
    }

    static final class LevelUnload extends LevelEvent.Unload {
        private final WeakEventRef<WorldEvent.Unload> e;

        LevelUnload(WorldEvent.Unload e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public World getLevel() {
            return e.get().getWorld();
        }
    }

    // ==================== HUD ====================

    /** 整个 HUD 画之前（{@code RenderGameOverlayEvent.Pre(ALL)}），取消就整个 HUD 都不画。 */
    static final class GuiPre extends RenderGuiEvent.Pre {
        private final WeakEventRef<RenderGameOverlayEvent.Pre> e;

        GuiPre(RenderGameOverlayEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return ClientForwarders.hudGraphics();
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class GuiPost extends RenderGuiEvent.Post {
        GuiPost(RenderGameOverlayEvent.Post e) {
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return ClientForwarders.hudGraphics();
        }
    }

    /**
     * 原版 HUD 的一层画之前。层名照 1.20.1 原版层的 id；1.12.2 的标题、物品名、计分板、唱片字没有自己的层，
     * 这几个名字不会出现，要藏只能取消整个 HUD（{@link GuiPre}）。
     */
    static final class LayerPre extends RenderGuiLayerEvent.Pre {
        private static final Map<RenderGameOverlayEvent.ElementType, ResourceLocation> NAMES =
                new EnumMap<>(RenderGameOverlayEvent.ElementType.class);

        static {
            name(RenderGameOverlayEvent.ElementType.VIGNETTE, "vignette");
            name(RenderGameOverlayEvent.ElementType.HELMET, "helmet");
            name(RenderGameOverlayEvent.ElementType.PORTAL, "portal");
            name(RenderGameOverlayEvent.ElementType.HOTBAR, "hotbar");
            name(RenderGameOverlayEvent.ElementType.CROSSHAIRS, "crosshair");
            name(RenderGameOverlayEvent.ElementType.BOSSHEALTH, "boss_event_progress");
            name(RenderGameOverlayEvent.ElementType.HEALTH, "player_health");
            name(RenderGameOverlayEvent.ElementType.ARMOR, "armor_level");
            name(RenderGameOverlayEvent.ElementType.FOOD, "food_level");
            name(RenderGameOverlayEvent.ElementType.AIR, "air_level");
            name(RenderGameOverlayEvent.ElementType.HEALTHMOUNT, "mount_health");
            name(RenderGameOverlayEvent.ElementType.JUMPBAR, "jump_bar");
            name(RenderGameOverlayEvent.ElementType.EXPERIENCE, "experience_bar");
            name(RenderGameOverlayEvent.ElementType.POTION_ICONS, "potion_icons");
            name(RenderGameOverlayEvent.ElementType.TEXT, "debug_text");
            name(RenderGameOverlayEvent.ElementType.FPS_GRAPH, "fps_graph");
            name(RenderGameOverlayEvent.ElementType.SUBTITLES, "subtitles");
            name(RenderGameOverlayEvent.ElementType.CHAT, "chat_panel");
            name(RenderGameOverlayEvent.ElementType.PLAYER_LIST, "player_list");
        }

        private static void name(RenderGameOverlayEvent.ElementType type, String path) {
            NAMES.put(type, new ResourceLocation("minecraft", path));
        }

        /** 只看事件的类和类型，五档里结果一样。BOSSINFO 是逐条血条的，由 {@link BossProgress} 管。 */
        static boolean accepts(RenderGameOverlayEvent.Pre e) {
            return NAMES.containsKey(e.getType())
                    && (e.getClass() == RenderGameOverlayEvent.Pre.class || e instanceof RenderGameOverlayEvent.Chat
                    || e instanceof RenderGameOverlayEvent.Text);
        }

        private final WeakEventRef<RenderGameOverlayEvent.Pre> e;
        private final ResourceLocation name;

        LayerPre(RenderGameOverlayEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
            this.name = NAMES.get(e.getType());
        }

        @Override
        public ResourceLocation getName() {
            return name;
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class BossProgress extends CustomizeGuiOverlayEvent.BossEventProgress {
        private final WeakEventRef<RenderGameOverlayEvent.BossInfo> e;

        BossProgress(RenderGameOverlayEvent.BossInfo e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return ClientForwarders.hudGraphics();
        }

        @Override
        public BossInfoClient getBossEvent() {
            return e.get().getBossInfo();
        }

        @Override
        public int getY() {
            return e.get().getY();
        }

        @Override
        public int getIncrement() {
            return e.get().getIncrement();
        }

        @Override
        public void setIncrement(int increment) {
            e.get().setIncrement(increment);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class DebugText extends CustomizeGuiOverlayEvent.DebugText {
        private final WeakEventRef<RenderGameOverlayEvent.Text> e;

        DebugText(RenderGameOverlayEvent.Text e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return ClientForwarders.hudGraphics();
        }

        @Override
        public List<String> getLeft() {
            return e.get().getLeft();
        }
    }

    // ==================== 界面 ====================

    /** 1.12.2 {@code GuiOpenEvent}：要打开的是 {@code getGui()}（null = 关界面），旧的是当前界面。 */
    static final class ScreenOpening extends ScreenEvent.Opening {
        private final WeakEventRef<GuiOpenEvent> e;
        @Nullable
        private final GuiScreen current;

        ScreenOpening(GuiOpenEvent e) {
            this.e = new WeakEventRef<>(e);
            this.current = Minecraft.getMinecraft().currentScreen;
        }

        @Override
        public GuiScreen getScreen() {
            return current;
        }

        // 别的模组可能在前面几档换过新屏，每次都读 Forge 事件当前的值
        @Override
        public GuiScreen getNewScreen() {
            return e.get().getGui();
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    /** 1.12.2 没有关界面的事件：{@code GuiOpenEvent} 分发完、没被取消、当前有界面时补发。 */
    static final class ScreenClosing extends ScreenEvent.Closing {
        private final GuiScreen screen;

        ScreenClosing(GuiScreen screen) {
            this.screen = screen;
        }

        @Override
        public GuiScreen getScreen() {
            return screen;
        }
    }

    static final class ScreenRenderPre extends ScreenEvent.Render.Pre {
        private final WeakEventRef<GuiScreenEvent.DrawScreenEvent.Pre> e;

        ScreenRenderPre(GuiScreenEvent.DrawScreenEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiScreen getScreen() {
            return e.get().getGui();
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return ClientForwarders.screenGraphics();
        }

        @Override
        public float getPartialTick() {
            return e.get().getRenderPartialTicks();
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class ScreenRenderPost extends ScreenEvent.Render.Post {
        private final WeakEventRef<GuiScreenEvent.DrawScreenEvent.Post> e;

        ScreenRenderPost(GuiScreenEvent.DrawScreenEvent.Post e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiScreen getScreen() {
            return e.get().getGui();
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return ClientForwarders.screenGraphics();
        }

        @Override
        public float getPartialTick() {
            return e.get().getRenderPartialTicks();
        }
    }

    /** 1.12.2 每个鼠标事件发一次 {@code MouseInputEvent.Pre}，这里只转按下的那些。键号 0 左、1 右、2 中，同 GLFW。 */
    static final class ScreenMousePressedPre extends ScreenEvent.MouseButtonPressed.Pre {
        static boolean accepts(GuiScreenEvent.MouseInputEvent.Pre e) {
            return Mouse.getEventButton() != -1 && Mouse.getEventButtonState();
        }

        private final WeakEventRef<GuiScreenEvent.MouseInputEvent.Pre> e;
        private final int button;

        ScreenMousePressedPre(GuiScreenEvent.MouseInputEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
            this.button = Mouse.getEventButton();
        }

        @Override
        public GuiScreen getScreen() {
            return e.get().getGui();
        }

        @Override
        public int getButton() {
            return button;
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    /** GL 此时已经平移到容器左上角，坐标同 1.20.1。 */
    static final class ContainerForeground extends ContainerScreenEvent.Render.Foreground {
        private final WeakEventRef<GuiContainerEvent.DrawForeground> e;

        ContainerForeground(GuiContainerEvent.DrawForeground e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiContainer getContainerScreen() {
            return e.get().getGuiContainer();
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return ClientForwarders.screenGraphics();
        }
    }

    // ==================== 提示框 ====================

    /** 1.12.2：底下是带 § 码的字符串行，只有 16 色，组件写进去时 RGB 就近落色。 */
    static final class ItemTooltip extends ItemTooltipEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.player.ItemTooltipEvent> e;
        @Nullable
        private LegacyLines lines;

        ItemTooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public ItemStack getItemStack() {
            return e.get().getItemStack();
        }

        @Override
        public List<Component> getToolTip() {
            if (lines == null) {
                lines = new LegacyLines(e.get().getToolTip());
            }
            return lines;
        }

        @Nullable
        @Override
        public EntityPlayer getEntity() {
            return e.get().getEntityPlayer();
        }
    }

    static final class TooltipPre extends RenderTooltipEvent.Pre {
        @Nullable
        private static Field unmodifiableList;
        private static boolean unmodifiableLooked;

        private final WeakEventRef<net.minecraftforge.client.event.RenderTooltipEvent.Pre> e;

        TooltipPre(net.minecraftforge.client.event.RenderTooltipEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public ItemStack getItemStack() {
            return e.get().getStack();
        }

        @Override
        public List<String> getLines() {
            return e.get().getLines();
        }

        // Forge 把行表包成 Collections.unmodifiableList，拆出里面那份
        @Nullable
        @Override
        @SuppressWarnings("unchecked")
        public List<String> getEditableLines() {
            List<String> lines = e.get().getLines();
            if (!unmodifiableLooked) {
                unmodifiableLooked = true;
                try {
                    Class<?> type = Reflect.classOrNull("java.util.Collections$UnmodifiableList");
                    unmodifiableList = type == null ? null : Reflect.fieldOrNull(type, "list", "list");
                } catch (RuntimeException ex) {
                    // Java 9 以上不让碰 java.util 的私有字段
                    unmodifiableList = null;
                }
            }
            if (unmodifiableList == null || !unmodifiableList.getDeclaringClass().isInstance(lines)) {
                return null;
            }
            try {
                return (List<String>) unmodifiableList.get(lines);
            } catch (IllegalAccessException | RuntimeException ex) {
                return null;
            }
        }

        @Override
        public int getX() {
            return e.get().getX();
        }

        @Override
        public int getY() {
            return e.get().getY();
        }

        @Override
        public int getScreenWidth() {
            return e.get().getScreenWidth();
        }

        @Override
        public int getScreenHeight() {
            return e.get().getScreenHeight();
        }

        @Override
        public int getMaxWidth() {
            return e.get().getMaxWidth();
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class TooltipPostText extends RenderTooltipEvent.PostText {
        private final WeakEventRef<net.minecraftforge.client.event.RenderTooltipEvent.PostText> e;

        TooltipPostText(net.minecraftforge.client.event.RenderTooltipEvent.PostText e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public ItemStack getItemStack() {
            return e.get().getStack();
        }

        @Override
        public List<String> getLines() {
            return e.get().getLines();
        }

        @Override
        public int getX() {
            return e.get().getX();
        }

        @Override
        public int getY() {
            return e.get().getY();
        }

        @Override
        public int getWidth() {
            return e.get().getWidth();
        }

        @Override
        public int getHeight() {
            return e.get().getHeight();
        }
    }

    // ==================== 实体、手 ====================

    static final class PlayerPre extends RenderPlayerEvent.Pre {
        private final WeakEventRef<net.minecraftforge.client.event.RenderPlayerEvent.Pre> e;
        private final PoseStack pose = new PoseStack();

        PlayerPre(net.minecraftforge.client.event.RenderPlayerEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EntityPlayer getEntity() {
            return e.get().getEntityPlayer();
        }

        @Override
        public RenderPlayer getRenderer() {
            return e.get().getRenderer();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialRenderTick();
        }

        @Override
        public PoseStack getPoseStack() {
            return pose;
        }

        @Override
        public double getX() {
            return e.get().getX();
        }

        @Override
        public double getY() {
            return e.get().getY();
        }

        @Override
        public double getZ() {
            return e.get().getZ();
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    static final class PlayerPost extends RenderPlayerEvent.Post {
        private final WeakEventRef<net.minecraftforge.client.event.RenderPlayerEvent.Post> e;
        private final PoseStack pose = new PoseStack();

        PlayerPost(net.minecraftforge.client.event.RenderPlayerEvent.Post e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EntityPlayer getEntity() {
            return e.get().getEntityPlayer();
        }

        @Override
        public RenderPlayer getRenderer() {
            return e.get().getRenderer();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialRenderTick();
        }

        @Override
        public PoseStack getPoseStack() {
            return pose;
        }

        @Override
        public double getX() {
            return e.get().getX();
        }

        @Override
        public double getY() {
            return e.get().getY();
        }

        @Override
        public double getZ() {
            return e.get().getZ();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static final class LivingPre extends RenderLivingEvent.Pre<EntityLivingBase, ModelBase> {
        private final WeakEventRef<net.minecraftforge.client.event.RenderLivingEvent.Pre<?>> e;
        private final PoseStack pose = new PoseStack();
        private final double x;
        private final double y;
        private final double z;
        @Nullable
        private MultiBufferSource.BufferSource buffers;

        LivingPre(net.minecraftforge.client.event.RenderLivingEvent.Pre<?> e) {
            this.e = new WeakEventRef<>(e);
            this.x = e.getX();
            this.y = e.getY();
            this.z = e.getZ();
        }

        @Override
        public EntityLivingBase getEntity() {
            return e.get().getEntity();
        }

        @Override
        public RenderLivingBase<EntityLivingBase> getRenderer() {
            return (RenderLivingBase) e.get().getRenderer();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialRenderTick();
        }

        @Override
        public PoseStack getPoseStack() {
            return pose;
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            if (buffers == null) {
                buffers = ClientForwarders.pendingEntityBuffers(x, y, z);
            }
            return buffers;
        }

        @Override
        public int getPackedLight() {
            return e.get().getEntity().getBrightnessForRender();
        }

        @Override
        public double getX() {
            return x;
        }

        @Override
        public double getY() {
            return y;
        }

        @Override
        public double getZ() {
            return z;
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static final class LivingPost extends RenderLivingEvent.Post<EntityLivingBase, ModelBase> {
        private final WeakEventRef<net.minecraftforge.client.event.RenderLivingEvent.Post<?>> e;
        private final PoseStack pose = new PoseStack();
        private final double x;
        private final double y;
        private final double z;
        @Nullable
        private MultiBufferSource.BufferSource buffers;

        LivingPost(net.minecraftforge.client.event.RenderLivingEvent.Post<?> e) {
            this.e = new WeakEventRef<>(e);
            this.x = e.getX();
            this.y = e.getY();
            this.z = e.getZ();
        }

        @Override
        public EntityLivingBase getEntity() {
            return e.get().getEntity();
        }

        @Override
        public RenderLivingBase<EntityLivingBase> getRenderer() {
            return (RenderLivingBase) e.get().getRenderer();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialRenderTick();
        }

        @Override
        public PoseStack getPoseStack() {
            return pose;
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            if (buffers == null) {
                buffers = ClientForwarders.pendingEntityBuffers(x, y, z);
            }
            return buffers;
        }

        @Override
        public int getPackedLight() {
            return e.get().getEntity().getBrightnessForRender();
        }

        @Override
        public double getX() {
            return x;
        }

        @Override
        public double getY() {
            return y;
        }

        @Override
        public double getZ() {
            return z;
        }
    }

    /** 1.12.2 {@code RenderSpecificHandEvent}：每只手一次，同 1.20.1。姿态从手的原点算起。 */
    static final class Hand extends RenderHandEvent {
        private final WeakEventRef<RenderSpecificHandEvent> e;
        private final PoseStack pose = new PoseStack();
        @Nullable
        private MultiBufferSource.BufferSource buffers;

        Hand(RenderSpecificHandEvent e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EnumHand getHand() {
            return e.get().getHand();
        }

        @Override
        public PoseStack getPoseStack() {
            return pose;
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            if (buffers == null) {
                buffers = ClientForwarders.pendingEntityBuffers(0.0D, 0.0D, 0.0D);
            }
            return buffers;
        }

        @Override
        public int getPackedLight() {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.world == null) {
                return 0xF000F0;
            }
            return mc.world.getCombinedLight(new BlockPos(mc.player.posX, mc.player.posY + mc.player.getEyeHeight(),
                    mc.player.posZ), 0);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }

    // ==================== 镜头 ====================

    /**
     * 1.12.2 的视野事件不分世界和手：世界那次在 {@code RenderWorldLastEvent} 之前，画手那次在之后，
     * 按这个先后判 {@link #usedConfiguredFov()}。
     */
    static final class Fov extends ViewportEvent.ComputeFov {
        private final WeakEventRef<EntityViewRenderEvent.FOVModifier> e;
        private final boolean world;

        Fov(EntityViewRenderEvent.FOVModifier e) {
            this.e = new WeakEventRef<>(e);
            this.world = !ClientForwarders.afterWorldStage();
        }

        @Override
        public Camera getCamera() {
            return Camera.main();
        }

        @Override
        public double getFOV() {
            return e.get().getFOV();
        }

        @Override
        public void setFOV(double fov) {
            e.get().setFOV((float) fov);
        }

        @Override
        public boolean usedConfiguredFov() {
            return world;
        }
    }

    /** 1.12.2 的偏航比 1.20.1 多 180 度，进出各换一次。 */
    static final class CameraAngles extends ViewportEvent.ComputeCameraAngles {
        private final WeakEventRef<EntityViewRenderEvent.CameraSetup> e;

        CameraAngles(EntityViewRenderEvent.CameraSetup e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Camera getCamera() {
            return Camera.main();
        }

        @Override
        public float getYaw() {
            return e.get().getYaw() - 180.0F;
        }

        @Override
        public void setYaw(float yaw) {
            e.get().setYaw(yaw + 180.0F);
        }

        @Override
        public float getPitch() {
            return e.get().getPitch();
        }

        @Override
        public void setPitch(float pitch) {
            e.get().setPitch(pitch);
        }

        @Override
        public float getRoll() {
            return e.get().getRoll();
        }

        @Override
        public void setRoll(float roll) {
            e.get().setRoll(roll);
        }
    }

    // ==================== 输入 ====================

    static final class MovementInputWrapper extends MovementInputUpdateEvent {
        private final WeakEventRef<InputUpdateEvent> e;

        MovementInputWrapper(InputUpdateEvent e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public MovementInput getInput() {
            return e.get().getMovementInput();
        }
    }

    /**
     * 1.12.2 {@code KeyInputEvent} 只在没开界面时发，不带键码，读 LWJGL 当前事件。
     * {@link #getKey()} 是 GLFW 的值（{@link Keys}），{@link #getScanCode()} 是 LWJGL 键码（和按键绑定比用这个）。
     */
    static final class Key extends InputEvent.Key {
        private final int key;
        private final int scanCode;
        private final int action;

        Key(net.minecraftforge.fml.common.gameevent.InputEvent.KeyInputEvent e) {
            int lwjgl = Keyboard.getEventKey() == 0 ? Keyboard.getEventCharacter() + 256 : Keyboard.getEventKey();
            this.scanCode = lwjgl;
            this.key = Keys.fromLwjgl(lwjgl);
            this.action = Keyboard.getEventKeyState() ? (Keyboard.isRepeatEvent() ? 2 : 1) : 0;
        }

        @Override
        public int getKey() {
            return key;
        }

        @Override
        public int getScanCode() {
            return scanCode;
        }

        @Override
        public int getAction() {
            return action;
        }
    }

    /** 1.12.2 {@code MouseInputEvent}：只在没开界面时、原版处理完之后发。只转按键的（滚轮、移动不转）。 */
    static final class MouseButtonPost extends InputEvent.MouseButton.Post {
        static boolean accepts(net.minecraftforge.fml.common.gameevent.InputEvent.MouseInputEvent e) {
            return Mouse.getEventButton() != -1;
        }

        private final int button;
        private final int action;

        MouseButtonPost(net.minecraftforge.fml.common.gameevent.InputEvent.MouseInputEvent e) {
            this.button = Mouse.getEventButton();
            this.action = Mouse.getEventButtonState() ? 1 : 0;
        }

        @Override
        public int getButton() {
            return button;
        }

        @Override
        public int getAction() {
            return action;
        }
    }

    /** 1.12.2 {@code MouseEvent}（原版处理之前、可取消），只转滚轮动了的。 */
    static final class MouseScrolling extends InputEvent.MouseScrollingEvent {
        static boolean accepts(MouseEvent e) {
            return e.getDwheel() != 0;
        }

        private final WeakEventRef<MouseEvent> e;

        MouseScrolling(MouseEvent e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public boolean isCanceled() {
            return e.get().isCanceled();
        }

        @Override
        public void setCanceled(boolean canceled) {
            e.get().setCanceled(canceled);
        }
    }
}
