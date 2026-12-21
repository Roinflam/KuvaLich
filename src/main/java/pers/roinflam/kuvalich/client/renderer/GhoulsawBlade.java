package pers.roinflam.kuvalich.client.renderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.EntityLivingBase;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;

import java.util.Map;
import java.util.WeakHashMap;

public final class GhoulsawBlade {
    // 锯盘中心在模型里是 (3.7, 18.4, 8) 像素，半径 6，改模型时跟着生成脚本里的 DX、DY、DR 改。
    public static final float CENTER_X = 3.7F / 16, CENTER_Y = 18.4F / 16, CENTER_Z = .5F;
    private static final float RADIUS = 6F / 16;

    private static final float IDLE = 90, STRIKE = 300, GRIND = 900;
    private static final float RISE = .06F, FALL = .7F;
    // 刻痕每 15° 一道，一帧转过半道以上就会看成倒着转，帧率低时宁可转慢。
    private static final float MAX_STEP = 7;

    private static final Map<EntityLivingBase, Spin> SPINS = new WeakHashMap<>();

    private static final Vector3f RIM = new Vector3f(), FLOW = new Vector3f(), OUT = new Vector3f();
    private static long seen;

    private static final class Spin {
        double time;
        float speed = IDLE;
        float angle;

        Spin(double time) {
            this.time = time;
        }
    }

    private GhoulsawBlade() {
    }

    /** 第一人称画锯盘时记下外缘离准星最近的那一点：视空间里的位置、锯齿在那里往哪边走、盘心指向它的方向。 */
    static void seen(Matrix4f pose) {
        Vector3f at = new Vector3f();
        float best = Float.MAX_VALUE;
        // 横着下压时手盖住了后半圈，最近点会在两边来回跳。只取露在下沿的一段。
        boolean down = FirstPersonMelee.sawDownstroke();
        for (int deg = down ? 170 : 110; deg <= (down ? 190 : 250); deg += 10) {
            float cos = Mth.cos(deg * Mth.DEG_TO_RAD), sin = Mth.sin(deg * Mth.DEG_TO_RAD);
            at.set(CENTER_X + RADIUS * cos, CENTER_Y + RADIUS * sin, CENTER_Z).mulPosition(pose);
            if (at.z > -.05F) continue;
            float off = (at.x * at.x + at.y * at.y) / (at.z * at.z);
            if (off >= best) continue;
            best = off;
            RIM.set(at);
            FLOW.set(-sin, cos, 0).mulDirection(pose).normalize();
            OUT.set(cos, sin, 0).mulDirection(pose).normalize();
        }
        if (best < Float.MAX_VALUE) seen = Minecraft.getSystemTime();
    }

    /** 最近几帧没画过第一人称的锯盘（比如隐藏了界面）就返回 false，三个向量不能用。 */
    public static boolean rim(Vector3f at, Vector3f flow, Vector3f out) {
        if (Minecraft.getSystemTime() - seen > 200) return false;
        at.set(RIM);
        flow.set(FLOW);
        out.set(OUT);
        return true;
    }

    static float angle(TransformType context, EntityLivingBase entity) {
        Minecraft mc = Minecraft.getMinecraft();
        double now = mc.world == null ? Minecraft.getSystemTime() / 1000D : (mc.world.getTotalWorldTime() + mc.getRenderPartialTicks()) / 20D;
        if (entity == null || context == TransformType.GROUND || context == TransformType.FIXED) {
            return (float) (now * IDLE % 360);
        }
        Spin spin = SPINS.computeIfAbsent(entity, e -> new Spin(now));
        float dt = (float) Math.min(.25, Math.max(0, now - spin.time));
        spin.time = now;
        boolean own = entity == mc.player && MeleeParts.firstPerson(context);
        boolean striking = own ? FirstPersonMelee.striking(entity) : entity.isSwingInProgress;
        // 咬住目标时顶到最快，实际每帧转多少还受下面 MAX_STEP 限制。
        float target = own && FirstPersonMelee.biting(entity) > 0 ? GRIND : striking ? STRIKE : IDLE;
        spin.speed += (target - spin.speed) * (1 - (float) Math.exp(-dt / (target > spin.speed ? RISE : FALL)));
        spin.angle = (spin.angle + Math.min(spin.speed * dt, MAX_STEP)) % 360;
        return spin.angle;
    }
}
