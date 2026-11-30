package pers.roinflam.kuvalich.forge.forward.client;

import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import com.mojang.datafixers.util.Either;
import net.minecraft.client.Camera;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import pers.roinflam.kuvalich.mc112.gui.Screen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.util.MovementInput;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.FormattedText;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumHand;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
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

import javax.annotation.Nullable;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 客户端事件的直通包装：读、写、取消全部落在 Forge 事件本身上，本模组和别的模组互相看得见。
 * 只弱引用 Forge 事件（{@link WeakEventRef}），分发结束后不能再读。没有成员可读的不持有引用。
 */
final class ForgeClientEvents {

    private ForgeClientEvents() {
    }

    static final class LoggingIn extends ClientPlayerNetworkEvent.LoggingIn {
        LoggingIn(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn e) {
        }
    }

    static final class LoggingOut extends ClientPlayerNetworkEvent.LoggingOut {
        LoggingOut(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
        }
    }

    static final class Clone extends ClientPlayerNetworkEvent.Clone {
        Clone(net.minecraftforge.client.event.ClientPlayerNetworkEvent.Clone e) {
        }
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

    static final class LevelStage extends RenderLevelStageEvent {
        private static final Map<net.minecraftforge.client.event.RenderLevelStageEvent.Stage, EventStage> STAGES =
                new IdentityHashMap<>();

        static {
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY, EventStage.AFTER_SKY);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS, EventStage.AFTER_SOLID_BLOCKS);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_CUTOUT_MIPPED_BLOCKS_BLOCKS,
                    EventStage.AFTER_CUTOUT_MIPPED_BLOCKS_BLOCKS);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS, EventStage.AFTER_CUTOUT_BLOCKS);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES, EventStage.AFTER_ENTITIES);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES, EventStage.AFTER_BLOCK_ENTITIES);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS,
                    EventStage.AFTER_TRANSLUCENT_BLOCKS);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS, EventStage.AFTER_TRIPWIRE_BLOCKS);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES, EventStage.AFTER_PARTICLES);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_WEATHER, EventStage.AFTER_WEATHER);
            stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL, EventStage.AFTER_LEVEL);
        }

        private static void stage(net.minecraftforge.client.event.RenderLevelStageEvent.Stage forge, EventStage ours) {
            STAGES.put(forge, ours);
        }

        @Nullable
        static EventStage stageOf(net.minecraftforge.client.event.RenderLevelStageEvent.Stage s) {
            return STAGES.get(s);
        }

        static EventStage[] forgeStages() {
            return STAGES.values().toArray(new EventStage[0]);
        }

        private final WeakEventRef<net.minecraftforge.client.event.RenderLevelStageEvent> e;
        private final EventStage stage;

        LevelStage(net.minecraftforge.client.event.RenderLevelStageEvent e) {
            this.e = new WeakEventRef<>(e);
            this.stage = STAGES.get(e.getStage());
        }

        @Override
        public EventStage getStage() {
            return stage;
        }

        @Override
        public PoseStack getPoseStack() {
            return e.get().getPoseStack();
        }

        @Override
        public Matrix4f getProjectionMatrix() {
            return e.get().getProjectionMatrix();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialTick();
        }

        @Override
        public Camera getCamera() {
            return e.get().getCamera();
        }

        @Override
        public Frustum getFrustum() {
            return e.get().getFrustum();
        }
    }

    static final class GuiPre extends RenderGuiEvent.Pre {
        private final WeakEventRef<net.minecraftforge.client.event.RenderGuiEvent.Pre> e;

        GuiPre(net.minecraftforge.client.event.RenderGuiEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return e.get().getGuiGraphics();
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
        private final WeakEventRef<net.minecraftforge.client.event.RenderGuiEvent.Post> e;

        GuiPost(net.minecraftforge.client.event.RenderGuiEvent.Post e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return e.get().getGuiGraphics();
        }
    }

    static final class LayerPre extends RenderGuiLayerEvent.Pre {
        private final WeakEventRef<net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre> e;

        LayerPre(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public ResourceLocation getName() {
            return e.get().getOverlay().id();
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
        private final WeakEventRef<net.minecraftforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress> e;

        BossProgress(net.minecraftforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return e.get().getGuiGraphics();
        }

        @Override
        public LerpingBossEvent getBossEvent() {
            return e.get().getBossEvent();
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
        private final WeakEventRef<net.minecraftforge.client.event.CustomizeGuiOverlayEvent.DebugText> e;

        DebugText(net.minecraftforge.client.event.CustomizeGuiOverlayEvent.DebugText e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return e.get().getGuiGraphics();
        }

        @Override
        public List<String> getLeft() {
            return e.get().getLeft();
        }
    }

    static final class ScreenOpening extends ScreenEvent.Opening {
        private final WeakEventRef<net.minecraftforge.client.event.ScreenEvent.Opening> e;

        ScreenOpening(net.minecraftforge.client.event.ScreenEvent.Opening e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Screen getScreen() {
            return e.get().getScreen();
        }

        // 别的模组可能在前面几档换过新屏，每次都读 Forge 事件当前的值
        @Override
        public Screen getNewScreen() {
            return e.get().getNewScreen();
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

    static final class ScreenClosing extends ScreenEvent.Closing {
        private final WeakEventRef<net.minecraftforge.client.event.ScreenEvent.Closing> e;

        ScreenClosing(net.minecraftforge.client.event.ScreenEvent.Closing e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Screen getScreen() {
            return e.get().getScreen();
        }
    }

    static final class ScreenRenderPre extends ScreenEvent.Render.Pre {
        private final WeakEventRef<net.minecraftforge.client.event.ScreenEvent.Render.Pre> e;

        ScreenRenderPre(net.minecraftforge.client.event.ScreenEvent.Render.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Screen getScreen() {
            return e.get().getScreen();
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return e.get().getGuiGraphics();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialTick();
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
        private final WeakEventRef<net.minecraftforge.client.event.ScreenEvent.Render.Post> e;

        ScreenRenderPost(net.minecraftforge.client.event.ScreenEvent.Render.Post e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Screen getScreen() {
            return e.get().getScreen();
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return e.get().getGuiGraphics();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialTick();
        }
    }

    static final class ScreenMousePressedPre extends ScreenEvent.MouseButtonPressed.Pre {
        private final WeakEventRef<net.minecraftforge.client.event.ScreenEvent.MouseButtonPressed.Pre> e;

        ScreenMousePressedPre(net.minecraftforge.client.event.ScreenEvent.MouseButtonPressed.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Screen getScreen() {
            return e.get().getScreen();
        }

        @Override
        public int getButton() {
            return e.get().getButton();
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

    static final class ContainerForeground extends ContainerScreenEvent.Render.Foreground {
        private final WeakEventRef<net.minecraftforge.client.event.ContainerScreenEvent.Render.Foreground> e;

        ContainerForeground(net.minecraftforge.client.event.ContainerScreenEvent.Render.Foreground e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public GuiContainer<?> getContainerScreen() {
            return e.get().getContainerScreen();
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return e.get().getGuiGraphics();
        }
    }

    static final class ItemTooltip extends ItemTooltipEvent {
        private final WeakEventRef<net.minecraftforge.event.entity.player.ItemTooltipEvent> e;

        ItemTooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public ItemStack getItemStack() {
            return e.get().getItemStack();
        }

        @Override
        public List<Component> getToolTip() {
            return e.get().getToolTip();
        }

        @Nullable
        @Override
        public EntityPlayer getEntity() {
            return e.get().getEntity();
        }
    }

    static final class TooltipGather extends RenderTooltipEvent.GatherComponents {
        private final WeakEventRef<net.minecraftforge.client.event.RenderTooltipEvent.GatherComponents> e;

        TooltipGather(net.minecraftforge.client.event.RenderTooltipEvent.GatherComponents e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public ItemStack getItemStack() {
            return e.get().getItemStack();
        }

        @Override
        public List<Either<FormattedText, TooltipComponent>> getTooltipElements() {
            return e.get().getTooltipElements();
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

    static final class TooltipPre extends RenderTooltipEvent.Pre {
        private final WeakEventRef<net.minecraftforge.client.event.RenderTooltipEvent.Pre> e;

        TooltipPre(net.minecraftforge.client.event.RenderTooltipEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public ItemStack getItemStack() {
            return e.get().getItemStack();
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

    static final class PlayerPre extends RenderPlayerEvent.Pre {
        private final WeakEventRef<net.minecraftforge.client.event.RenderPlayerEvent.Pre> e;

        PlayerPre(net.minecraftforge.client.event.RenderPlayerEvent.Pre e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EntityPlayer getEntity() {
            return e.get().getEntity();
        }

        @Override
        public RenderPlayer getRenderer() {
            return e.get().getRenderer();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialTick();
        }

        @Override
        public PoseStack getPoseStack() {
            return e.get().getPoseStack();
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

        PlayerPost(net.minecraftforge.client.event.RenderPlayerEvent.Post e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EntityPlayer getEntity() {
            return e.get().getEntity();
        }

        @Override
        public RenderPlayer getRenderer() {
            return e.get().getRenderer();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialTick();
        }

        @Override
        public PoseStack getPoseStack() {
            return e.get().getPoseStack();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static final class LivingPre extends RenderLivingEvent.Pre<EntityLivingBase, ModelBase<EntityLivingBase>> {
        private final WeakEventRef<net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?>> e;

        LivingPre(net.minecraftforge.client.event.RenderLivingEvent.Pre<?, ?> e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EntityLivingBase getEntity() {
            return e.get().getEntity();
        }

        @Override
        public RenderLivingBase<EntityLivingBase, ModelBase<EntityLivingBase>> getRenderer() {
            return (RenderLivingBase) e.get().getRenderer();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialTick();
        }

        @Override
        public PoseStack getPoseStack() {
            return e.get().getPoseStack();
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            return e.get().getMultiBufferSource();
        }

        @Override
        public int getPackedLight() {
            return e.get().getPackedLight();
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
    static final class LivingPost extends RenderLivingEvent.Post<EntityLivingBase, ModelBase<EntityLivingBase>> {
        private final WeakEventRef<net.minecraftforge.client.event.RenderLivingEvent.Post<?, ?>> e;

        LivingPost(net.minecraftforge.client.event.RenderLivingEvent.Post<?, ?> e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EntityLivingBase getEntity() {
            return e.get().getEntity();
        }

        @Override
        public RenderLivingBase<EntityLivingBase, ModelBase<EntityLivingBase>> getRenderer() {
            return (RenderLivingBase) e.get().getRenderer();
        }

        @Override
        public float getPartialTick() {
            return e.get().getPartialTick();
        }

        @Override
        public PoseStack getPoseStack() {
            return e.get().getPoseStack();
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            return e.get().getMultiBufferSource();
        }

        @Override
        public int getPackedLight() {
            return e.get().getPackedLight();
        }
    }

    static final class Hand extends RenderHandEvent {
        private final WeakEventRef<net.minecraftforge.client.event.RenderHandEvent> e;

        Hand(net.minecraftforge.client.event.RenderHandEvent e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public EnumHand getHand() {
            return e.get().getHand();
        }

        @Override
        public PoseStack getPoseStack() {
            return e.get().getPoseStack();
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            return e.get().getMultiBufferSource();
        }

        @Override
        public int getPackedLight() {
            return e.get().getPackedLight();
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

    static final class Fov extends ViewportEvent.ComputeFov {
        private final WeakEventRef<net.minecraftforge.client.event.ViewportEvent.ComputeFov> e;

        Fov(net.minecraftforge.client.event.ViewportEvent.ComputeFov e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Camera getCamera() {
            return e.get().getCamera();
        }

        @Override
        public double getFOV() {
            return e.get().getFOV();
        }

        @Override
        public void setFOV(double fov) {
            e.get().setFOV(fov);
        }

        @Override
        public boolean usedConfiguredFov() {
            return e.get().usedConfiguredFov();
        }
    }

    static final class CameraAngles extends ViewportEvent.ComputeCameraAngles {
        private final WeakEventRef<net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles> e;

        CameraAngles(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public Camera getCamera() {
            return e.get().getCamera();
        }

        @Override
        public float getYaw() {
            return e.get().getYaw();
        }

        @Override
        public void setYaw(float yaw) {
            e.get().setYaw(yaw);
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

    static final class MovementInput extends MovementInputUpdateEvent {
        private final WeakEventRef<net.minecraftforge.client.event.MovementInputUpdateEvent> e;

        MovementInput(net.minecraftforge.client.event.MovementInputUpdateEvent e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public MovementInput getInput() {
            return e.get().getInput();
        }
    }

    static final class Key extends InputEvent.Key {
        private final WeakEventRef<net.minecraftforge.client.event.InputEvent.Key> e;

        Key(net.minecraftforge.client.event.InputEvent.Key e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public int getKey() {
            return e.get().getKey();
        }

        @Override
        public int getScanCode() {
            return e.get().getScanCode();
        }

        @Override
        public int getAction() {
            return e.get().getAction();
        }
    }

    static final class MouseButtonPost extends InputEvent.MouseButton.Post {
        private final WeakEventRef<net.minecraftforge.client.event.InputEvent.MouseButton.Post> e;

        MouseButtonPost(net.minecraftforge.client.event.InputEvent.MouseButton.Post e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public int getButton() {
            return e.get().getButton();
        }

        @Override
        public int getAction() {
            return e.get().getAction();
        }
    }

    static final class MouseScrolling extends InputEvent.MouseScrollingEvent {
        private final WeakEventRef<net.minecraftforge.client.event.InputEvent.MouseScrollingEvent> e;

        MouseScrolling(net.minecraftforge.client.event.InputEvent.MouseScrollingEvent e) {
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

    static final class InteractionKey extends InputEvent.InteractionKeyMappingTriggered {
        private final WeakEventRef<net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered> e;

        InteractionKey(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public void setSwingHand(boolean value) {
            e.get().setSwingHand(value);
        }

        @Override
        public boolean shouldSwingHand() {
            return e.get().shouldSwingHand();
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

    static final class LevelUnload extends LevelEvent.Unload {
        private final WeakEventRef<net.minecraftforge.event.level.LevelEvent.Unload> e;

        LevelUnload(net.minecraftforge.event.level.LevelEvent.Unload e) {
            this.e = new WeakEventRef<>(e);
        }

        @Override
        public World getLevel() {
            return e.get().getLevel();
        }
    }
}
