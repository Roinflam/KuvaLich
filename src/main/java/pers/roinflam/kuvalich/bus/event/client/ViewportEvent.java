package pers.roinflam.kuvalich.bus.event.client;

import pers.roinflam.kuvalich.mc112.render.Camera;
import pers.roinflam.kuvalich.bus.Event;

// Forge: ViewportEvent；NeoForge 1.21.1: ViewportEvent
public abstract class ViewportEvent extends Event {

    public abstract Camera getCamera();

    public abstract static class ComputeFov extends ViewportEvent {

        public abstract double getFOV();

        public abstract void setFOV(double fov);

        /** 底数取的是选项里的视野（主视野那一遍）；画第一人称手的那一遍用的是常数 70，返回 false。 */
        public abstract boolean usedConfiguredFov();
    }

    /**
     * 相机放好位置之后、算视图矩阵之前改角度（度）。
     * Forge 改这里不更新相机的朝向向量，Fabric 侧要照这一点做，不然朝着相机的贴片会跟着震屏转。
     */
    public abstract static class ComputeCameraAngles extends ViewportEvent {

        public abstract float getYaw();

        public abstract void setYaw(float yaw);

        public abstract float getPitch();

        public abstract void setPitch(float pitch);

        public abstract float getRoll();

        public abstract void setRoll(float roll);
    }
}
