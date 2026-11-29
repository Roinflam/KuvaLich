package pers.roinflam.kuvalich.fabric.event.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.player.Input;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityLeaveLevelEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientPlayerNetworkEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.bus.event.client.InputEvent;
import pers.roinflam.kuvalich.bus.event.client.LevelEvent;
import pers.roinflam.kuvalich.bus.event.client.MovementInputUpdateEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderFrameEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderHandEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLivingEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderPlayerEvent;
import pers.roinflam.kuvalich.bus.event.client.ViewportEvent;
import pers.roinflam.kuvalich.fabric.event.client.ClientEventImpls.*;
import pers.roinflam.kuvalich.mixin.client.world.CameraAnglesAccessor;

import java.util.function.Consumer;

/**
 * 客户端事件在 Fabric 上的来源：Fabric API 的回调和 {@code mixin/client} 下 world / entity / input 三组 mixin 都经这里发到自带总线。
 * mixin 只取参数、调这里的静态方法。只由客户端入口调 {@link #register()}，要在 {@code KuvaBus.verifyProvided()} 之前。
 */
public final class FabricClientEvents {

    private static boolean registered;

    @Nullable
    private static volatile Runnable damageTickEnd;
    @Nullable
    private static volatile Consumer<PoseStack> damageAfterParticles;

    private FabricClientEvents() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;

        KuvaBus.provide(
                ClientPlayerNetworkEvent.LoggingIn.class,
                ClientPlayerNetworkEvent.LoggingOut.class,
                ClientPlayerNetworkEvent.Clone.class,
                ClientTickEvent.Pre.class,
                ClientTickEvent.Post.class,
                RenderFrameEvent.Pre.class,
                RenderFrameEvent.Post.class,
                LevelEvent.Unload.class,
                EntityLeaveLevelEvent.class,
                RenderPlayerEvent.Pre.class,
                RenderPlayerEvent.Post.class,
                RenderLivingEvent.Pre.class,
                RenderLivingEvent.Post.class,
                RenderHandEvent.class,
                ViewportEvent.ComputeFov.class,
                ViewportEvent.ComputeCameraAngles.class,
                MovementInputUpdateEvent.class,
                InputEvent.Key.class,
                InputEvent.MouseButton.Post.class,
                InputEvent.MouseScrollingEvent.class,
                InputEvent.InteractionKeyMappingTriggered.class);
        FabricLevelStages.register();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> post(new LoggingIn()));
        ClientTickEvents.START_CLIENT_TICK.register(client -> post(new TickPre()));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            post(new TickPost());
            Runnable r = damageTickEnd;
            if (r != null) {
                r.run();
            }
        });
        // Forge 在客户端世界的实体回调 onTrackingEnd 里发离开世界；Fabric API 的卸载回调另在进服、重生、关世界时
        // 对全部实体各补发一次，监听都只是清表，多发无害
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (KuvaBus.hasListeners(EntityLeaveLevelEvent.class)) {
                KuvaBus.post(new EntityLeaveLevelEvent(entity, level));
            }
        });
    }

    /**
     * 伤害数字的两处挂点：客户端 tick 末尾、粒子画完之后，都在本模组同一处的监听跑完之后调。
     * Fabric 的 {@code ClientPlatform#hookDamageRenderer} 转到这里。
     */
    public static synchronized void hookDamageRenderer(Runnable clientTickEnd, Consumer<PoseStack> afterParticles) {
        if (damageTickEnd != null) {
            throw new IllegalStateException("伤害数字的渲染挂点已经接过");
        }
        damageAfterParticles = afterParticles;
        damageTickEnd = clientTickEnd;
    }

    static boolean hasDamageAfterParticles() {
        return damageAfterParticles != null;
    }

    static void damageAfterParticles(PoseStack poseStack) {
        Consumer<PoseStack> c = damageAfterParticles;
        if (c != null) {
            c.accept(poseStack);
        }
    }

    private static void post(pers.roinflam.kuvalich.bus.Event event) {
        if (KuvaBus.hasListeners(event.getClass())) {
            KuvaBus.post(event);
        }
    }

    public static void onDisconnect() {
        post(new LoggingOut());
    }

    public static void onRespawnPlayerReplaced() {
        post(new Clone());
    }

    public static void onLevelUnload(LevelAccessor level) {
        post(new LevelUnload(level));
    }

    public static void framePre(float partialTick) {
        post(new FramePre(partialTick));
    }

    public static void framePost(float partialTick) {
        post(new FramePost(partialTick));
    }

    /** 返回 true 表示被取消，这一帧不画这个玩家。 */
    public static boolean renderPlayerPre(Player player, PlayerRenderer renderer, float partialTick,
                                          PoseStack poseStack) {
        if (!KuvaBus.hasListeners(PlayerPre.class)) {
            return false;
        }
        return KuvaBus.post(new PlayerPre(player, renderer, partialTick, poseStack)).isCanceled();
    }

    public static void renderPlayerPost(Player player, PlayerRenderer renderer, float partialTick,
                                        PoseStack poseStack) {
        post(new PlayerPost(player, renderer, partialTick, poseStack));
    }

    /** 返回 true 表示被取消，这一帧不画这个生物。 */
    public static boolean renderLivingPre(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, float partialTick,
                                          PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        if (!KuvaBus.hasListeners(LivingPre.class)) {
            return false;
        }
        return KuvaBus.post(new LivingPre(entity, renderer, partialTick, poseStack, buffers, packedLight)).isCanceled();
    }

    public static void renderLivingPost(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, float partialTick,
                                        PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        if (KuvaBus.hasListeners(LivingPost.class)) {
            KuvaBus.post(new LivingPost(entity, renderer, partialTick, poseStack, buffers, packedLight));
        }
    }

    /** 返回 false 表示被取消，这只手连同手上的物品这一帧不画。 */
    public static boolean renderHand(InteractionHand hand, PoseStack poseStack, MultiBufferSource buffers,
                                     int packedLight) {
        if (!KuvaBus.hasListeners(Hand.class)) {
            return true;
        }
        return !KuvaBus.post(new Hand(hand, poseStack, buffers, packedLight)).isCanceled();
    }

    public static double computeFov(Camera camera, double fov, boolean configured) {
        if (!KuvaBus.hasListeners(Fov.class)) {
            return fov;
        }
        return KuvaBus.post(new Fov(camera, fov, configured)).getFOV();
    }

    /**
     * 照 1.20.1：只改相机记的两个角度、不重算朝向向量和相机四元数，返回生成视图矩阵要用的旋转；角度和滚转都没变时返回 null，
     * 原版照旧（别的模组改过的相机四元数也原样留着）。朝向向量跟着改的话，朝着相机的贴片会带上震屏。
     */
    @Nullable
    public static Quaternionf computeCameraAngles(Camera camera) {
        if (!KuvaBus.hasListeners(CameraAngles.class)) {
            return null;
        }
        float yaw = camera.getYRot();
        float pitch = camera.getXRot();
        CameraAngles e = KuvaBus.post(new CameraAngles(camera, yaw, pitch));
        boolean turned = e.getYaw() != yaw || e.getPitch() != pitch;
        float roll = e.getRoll();
        if (!turned && roll == 0.0F) {
            return null;
        }
        Quaternionf q;
        if (turned) {
            CameraAnglesAccessor acc = (CameraAnglesAccessor) camera;
            acc.kuvalich$setYRot(e.getYaw());
            acc.kuvalich$setXRot(e.getPitch());
            // 和原版 Camera#setRotation 同一个式子
            q = new Quaternionf().rotationYXZ(Mth.PI - e.getYaw() * Mth.DEG_TO_RAD,
                    -e.getPitch() * Mth.DEG_TO_RAD, 0.0F);
        } else {
            q = new Quaternionf(camera.rotation());
        }
        if (roll != 0.0F) {
            q.rotateZ(-roll * Mth.DEG_TO_RAD);
        }
        return q;
    }

    public static void movementInput(Input input) {
        post(new MovementInput(input));
    }

    public static void keyInput(int key, int scanCode, int action) {
        post(new Key(key, scanCode, action));
    }

    public static void mouseButtonPost(int button, int action) {
        post(new MouseButtonPost(button, action));
    }

    /** 返回 true 表示被取消，这次滚动不切快捷栏。 */
    public static boolean mouseScroll() {
        if (!KuvaBus.hasListeners(MouseScrolling.class)) {
            return false;
        }
        return KuvaBus.post(new MouseScrolling()).isCanceled();
    }

    /** 没有监听时返回 null，调用方照原版走。 */
    @Nullable
    public static InputEvent.InteractionKeyMappingTriggered interactionKey() {
        if (!KuvaBus.hasListeners(InteractionKey.class)) {
            return null;
        }
        return KuvaBus.post(new InteractionKey());
    }
}
