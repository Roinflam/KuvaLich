package pers.roinflam.kuvalich.mc112.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112.math.Vector3f;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * 1.20.1 {@code Camera} 的同名替身，只有一个：{@link #main()}（1.20.1 {@code getMainCamera()}）。
 * <p>
 * 位置 = 渲染原点（看的实体插值后的脚下位置，{@code RenderManager.viewerPos}）+ 原版算好的镜头偏移
 * （{@code ActiveRenderInfo.getCameraPosition()}，含眼高和第三人称后退），每帧世界渲染时原版刷新，tick 里读到的是上一帧的。
 * 角度取镜头事件（{@code CameraSetup}）分发完之后的值，别的模组和本模组改过的都算上；滚转不进朝向向量，同 1.20.1。
 * </p>
 * <p>
 * 1.12.2：{@code CameraSetup} 的偏航比 1.20.1 多 180 度，这里已经减掉；第三人称正面视角另外翻转，同 1.20.1。
 * </p>
 */
public final class Camera {

    private static final Camera MAIN = new Camera();

    private float setupYaw = Float.NaN;
    private float setupPitch;

    private final Vector3f look = new Vector3f();
    private final Vector3f up = new Vector3f();
    private final Vector3f left = new Vector3f();

    private Camera() {
    }

    @Nonnull
    public static Camera main() {
        return MAIN;
    }

    /** 镜头事件分发完以后由事件转发调（{@code yaw} 是 1.12.2 的值，带 +180）。 */
    public static void recordSetup(float yaw, float pitch) {
        MAIN.setupYaw = yaw - 180.0F;
        MAIN.setupPitch = pitch;
    }

    @Nullable
    public Entity getEntity() {
        return Minecraft.getMinecraft().getRenderViewEntity();
    }

    public boolean isDetached() {
        return Minecraft.getMinecraft().gameSettings.thirdPersonView != 0;
    }

    public boolean isInitialized() {
        return getEntity() != null;
    }

    @Nonnull
    public Vec3d getPosition() {
        RenderManager rm = Minecraft.getMinecraft().getRenderManager();
        Vec3d off = ActiveRenderInfo.getCameraPosition();
        return new Vec3d(rm.viewerPosX + off.x, rm.viewerPosY + off.y, rm.viewerPosZ + off.z);
    }

    @Nonnull
    public BlockPos getBlockPosition() {
        return new BlockPos(getPosition());
    }

    /** 偏航（度），1.20.1 的口径：0 朝南（+Z）。 */
    public float getYRot() {
        updateAngles();
        return yRot;
    }

    public float getXRot() {
        updateAngles();
        return xRot;
    }

    @Nonnull
    public Vector3f getLookVector() {
        updateAngles();
        return look;
    }

    @Nonnull
    public Vector3f getUpVector() {
        updateAngles();
        return up;
    }

    @Nonnull
    public Vector3f getLeftVector() {
        updateAngles();
        return left;
    }

    private float yRot;
    private float xRot;

    private void updateAngles() {
        Minecraft mc = Minecraft.getMinecraft();
        float yaw;
        float pitch;
        if (!Float.isNaN(setupYaw)) {
            yaw = setupYaw;
            pitch = setupPitch;
        } else {
            Entity e = mc.getRenderViewEntity();
            if (e == null) {
                yaw = 0.0F;
                pitch = 0.0F;
            } else {
                float pt = mc.getRenderPartialTicks();
                yaw = e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * pt;
                pitch = e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * pt;
            }
        }
        if (mc.gameSettings.thirdPersonView == 2) {
            yaw += 180.0F;
            pitch = -pitch;
        }
        yRot = yaw;
        xRot = pitch;
        // 同 1.20.1 Camera.setRotation：rotationYXZ(-yaw, pitch, 0) 作用在 +Z、+Y、+X 上
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        float sy = (float) Math.sin(y);
        float cy = (float) Math.cos(y);
        float sp = (float) Math.sin(p);
        float cp = (float) Math.cos(p);
        look.set(-sy * cp, -sp, cy * cp);
        up.set(-sy * sp, cp, cy * sp);
        left.set(cy, 0.0F, sy);
    }
}
