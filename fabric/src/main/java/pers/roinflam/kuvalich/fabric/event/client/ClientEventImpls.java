package pers.roinflam.kuvalich.fabric.event.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.Input;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import org.joml.Matrix4f;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.bus.event.client.ClientPlayerNetworkEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.bus.event.client.InputEvent;
import pers.roinflam.kuvalich.bus.event.client.LevelEvent;
import pers.roinflam.kuvalich.bus.event.client.MovementInputUpdateEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderFrameEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderHandEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLivingEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderPlayerEvent;
import pers.roinflam.kuvalich.bus.event.client.ViewportEvent;

final class ClientEventImpls {

    private ClientEventImpls() {
    }

    static final class LoggingIn extends ClientPlayerNetworkEvent.LoggingIn {
    }

    static final class LoggingOut extends ClientPlayerNetworkEvent.LoggingOut {
    }

    static final class Clone extends ClientPlayerNetworkEvent.Clone {
    }

    static final class TickPre extends ClientTickEvent.Pre {
    }

    static final class TickPost extends ClientTickEvent.Post {
    }

    static final class FramePre extends RenderFrameEvent.Pre {
        private final float partialTick;

        FramePre(float partialTick) {
            this.partialTick = partialTick;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }
    }

    static final class FramePost extends RenderFrameEvent.Post {
        private final float partialTick;

        FramePost(float partialTick) {
            this.partialTick = partialTick;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }
    }

    static final class LevelStage extends RenderLevelStageEvent {
        private final EventStage stage;
        private final PoseStack poseStack;
        private final Matrix4f projection;
        private final float partialTick;
        private final Camera camera;
        private final Frustum frustum;

        LevelStage(EventStage stage, PoseStack poseStack, Matrix4f projection, float partialTick, Camera camera,
                   Frustum frustum) {
            this.stage = stage;
            this.poseStack = poseStack;
            this.projection = projection;
            this.partialTick = partialTick;
            this.camera = camera;
            this.frustum = frustum;
        }

        @Override
        public EventStage getStage() {
            return stage;
        }

        @Override
        public PoseStack getPoseStack() {
            return poseStack;
        }

        @Override
        public Matrix4f getProjectionMatrix() {
            return projection;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }

        @Override
        public Camera getCamera() {
            return camera;
        }

        @Override
        public Frustum getFrustum() {
            return frustum;
        }
    }

    static final class LevelUnload extends LevelEvent.Unload {
        private final LevelAccessor level;

        LevelUnload(LevelAccessor level) {
            this.level = level;
        }

        @Override
        public LevelAccessor getLevel() {
            return level;
        }
    }

    static final class PlayerPre extends RenderPlayerEvent.Pre {
        private final Player player;
        private final PlayerRenderer renderer;
        private final float partialTick;
        private final PoseStack poseStack;

        PlayerPre(Player player, PlayerRenderer renderer, float partialTick, PoseStack poseStack) {
            this.player = player;
            this.renderer = renderer;
            this.partialTick = partialTick;
            this.poseStack = poseStack;
        }

        @Override
        public Player getEntity() {
            return player;
        }

        @Override
        public PlayerRenderer getRenderer() {
            return renderer;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }

        @Override
        public PoseStack getPoseStack() {
            return poseStack;
        }
    }

    static final class PlayerPost extends RenderPlayerEvent.Post {
        private final Player player;
        private final PlayerRenderer renderer;
        private final float partialTick;
        private final PoseStack poseStack;

        PlayerPost(Player player, PlayerRenderer renderer, float partialTick, PoseStack poseStack) {
            this.player = player;
            this.renderer = renderer;
            this.partialTick = partialTick;
            this.poseStack = poseStack;
        }

        @Override
        public Player getEntity() {
            return player;
        }

        @Override
        public PlayerRenderer getRenderer() {
            return renderer;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }

        @Override
        public PoseStack getPoseStack() {
            return poseStack;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static final class LivingPre extends RenderLivingEvent.Pre<LivingEntity, EntityModel<LivingEntity>> {
        private final LivingEntity entity;
        private final LivingEntityRenderer renderer;
        private final float partialTick;
        private final PoseStack poseStack;
        private final MultiBufferSource buffers;
        private final int packedLight;

        LivingPre(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, float partialTick, PoseStack poseStack,
                  MultiBufferSource buffers, int packedLight) {
            this.entity = entity;
            this.renderer = renderer;
            this.partialTick = partialTick;
            this.poseStack = poseStack;
            this.buffers = buffers;
            this.packedLight = packedLight;
        }

        @Override
        public LivingEntity getEntity() {
            return entity;
        }

        @Override
        public LivingEntityRenderer<LivingEntity, EntityModel<LivingEntity>> getRenderer() {
            return renderer;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }

        @Override
        public PoseStack getPoseStack() {
            return poseStack;
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            return buffers;
        }

        @Override
        public int getPackedLight() {
            return packedLight;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static final class LivingPost extends RenderLivingEvent.Post<LivingEntity, EntityModel<LivingEntity>> {
        private final LivingEntity entity;
        private final LivingEntityRenderer renderer;
        private final float partialTick;
        private final PoseStack poseStack;
        private final MultiBufferSource buffers;
        private final int packedLight;

        LivingPost(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, float partialTick, PoseStack poseStack,
                   MultiBufferSource buffers, int packedLight) {
            this.entity = entity;
            this.renderer = renderer;
            this.partialTick = partialTick;
            this.poseStack = poseStack;
            this.buffers = buffers;
            this.packedLight = packedLight;
        }

        @Override
        public LivingEntity getEntity() {
            return entity;
        }

        @Override
        public LivingEntityRenderer<LivingEntity, EntityModel<LivingEntity>> getRenderer() {
            return renderer;
        }

        @Override
        public float getPartialTick() {
            return partialTick;
        }

        @Override
        public PoseStack getPoseStack() {
            return poseStack;
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            return buffers;
        }

        @Override
        public int getPackedLight() {
            return packedLight;
        }
    }

    static final class Hand extends RenderHandEvent {
        private final InteractionHand hand;
        private final PoseStack poseStack;
        private final MultiBufferSource buffers;
        private final int packedLight;

        Hand(InteractionHand hand, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
            this.hand = hand;
            this.poseStack = poseStack;
            this.buffers = buffers;
            this.packedLight = packedLight;
        }

        @Override
        public InteractionHand getHand() {
            return hand;
        }

        @Override
        public PoseStack getPoseStack() {
            return poseStack;
        }

        @Override
        public MultiBufferSource getMultiBufferSource() {
            return buffers;
        }

        @Override
        public int getPackedLight() {
            return packedLight;
        }
    }

    static final class Fov extends ViewportEvent.ComputeFov {
        private final Camera camera;
        private final boolean configured;
        private double fov;

        Fov(Camera camera, double fov, boolean configured) {
            this.camera = camera;
            this.fov = fov;
            this.configured = configured;
        }

        @Override
        public Camera getCamera() {
            return camera;
        }

        @Override
        public double getFOV() {
            return fov;
        }

        @Override
        public void setFOV(double fov) {
            this.fov = fov;
        }

        @Override
        public boolean usedConfiguredFov() {
            return configured;
        }
    }

    static final class CameraAngles extends ViewportEvent.ComputeCameraAngles {
        private final Camera camera;
        private float yaw;
        private float pitch;
        private float roll;

        CameraAngles(Camera camera, float yaw, float pitch) {
            this.camera = camera;
            this.yaw = yaw;
            this.pitch = pitch;
        }

        @Override
        public Camera getCamera() {
            return camera;
        }

        @Override
        public float getYaw() {
            return yaw;
        }

        @Override
        public void setYaw(float yaw) {
            this.yaw = yaw;
        }

        @Override
        public float getPitch() {
            return pitch;
        }

        @Override
        public void setPitch(float pitch) {
            this.pitch = pitch;
        }

        @Override
        public float getRoll() {
            return roll;
        }

        @Override
        public void setRoll(float roll) {
            this.roll = roll;
        }
    }

    static final class MovementInput extends MovementInputUpdateEvent {
        private final Input input;

        MovementInput(Input input) {
            this.input = input;
        }

        @Override
        public Input getInput() {
            return input;
        }
    }

    static final class Key extends InputEvent.Key {
        private final int key;
        private final int scanCode;
        private final int action;

        Key(int key, int scanCode, int action) {
            this.key = key;
            this.scanCode = scanCode;
            this.action = action;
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

    static final class MouseButtonPost extends InputEvent.MouseButton.Post {
        private final int button;
        private final int action;

        MouseButtonPost(int button, int action) {
            this.button = button;
            this.action = action;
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

    static final class MouseScrolling extends InputEvent.MouseScrollingEvent {
    }

    static final class InteractionKey extends InputEvent.InteractionKeyMappingTriggered {
        private boolean swingHand = true;

        @Override
        public void setSwingHand(boolean value) {
            this.swingHand = value;
        }

        @Override
        public boolean shouldSwingHand() {
            return swingHand;
        }
    }
}
