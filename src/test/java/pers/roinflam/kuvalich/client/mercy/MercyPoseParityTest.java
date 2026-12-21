package pers.roinflam.kuvalich.client.mercy;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.mc112.math.Quaternionf;
import pers.roinflam.kuvalich.mercy.MercyCurve;
import pers.roinflam.kuvalich.mercy.MercyPlan;
import pers.roinflam.kuvalich.mercy.MercyVariant;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// 处决姿态逐帧喂给两边：1.12.2 的 MercyPose.apply 摆真的 ModelBiped，对面是 1.20.1 的 apply 抄成纯函数、摆 6 个数一组的部件。
// 两边拿同一份原版姿态打底（1.20.1 setupAnim 每帧写、1.12.2 不写的身子和两臂的 y 按 1.20.1 的 0 / 2 填），
// 13 套从 0 走到 endT，每 10 ms 一帧，每个部件的位置和三个角都要相同；另外点名 5 个时刻（10%～90%）打出来。
// 实体、处决状态不走构造，用 Unsafe 分配后只填 apply 读到的字段
class MercyPoseParityTest {

    private static final Unsafe UNSAFE = unsafe();
    private static final float EPS = 1.0E-6F;
    private static final int STEP = 10;
    private static final int[] PCT = {10, 30, 50, 70, 90};
    private static final float DEG = (float) Math.PI / 180.0F;
    private static final double RAD_TO_DEG = 180.0D / Math.PI;
    private static final float LEG_X = 1.9F;
    // 1.20.1 MercyPose 里一行关键帧的下标
    private static final int TWIST = 0, LEAN = 1, SQUAT = 2, SHIFT = 3,
            R_RAISE = 4, R_YAW = 5, R_ROLL = 6, R_AIM = 7,
            L_RAISE = 8, L_YAW = 9, L_ROLL = 10, L_GRIP = 11, REACH = 12,
            R_LEG = 13, L_LEG = 14, NOD = 15, TILT = 16, R_PULL = 17, N = 18;

    static final class FakePlayer extends EntityPlayer {
        FakePlayer() {
            super(null, null);
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }

        @Override
        public float getEyeHeight() {
            return 1.62F;
        }
    }

    /** 1.20.1 ModelPart 里 apply 用到的六个数 */
    static final class Part {
        float x, y, z, xRot, yRot, zRot;

        Part(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        void copyFrom(Part o) {
            x = o.x;
            y = o.y;
            z = o.z;
            xRot = o.xRot;
            yRot = o.yRot;
            zRot = o.zRot;
        }
    }

    /** 1.20.1 HumanoidModel 的七个部件，初值照建模型时的 PartPose */
    static final class Model {
        final Part head = new Part(0, 0, 0), hat = new Part(0, 0, 0), body = new Part(0, 0, 0),
                rightArm = new Part(-5, 2, 0), leftArm = new Part(5, 2, 0),
                rightLeg = new Part(-1.9F, 12, 0), leftLeg = new Part(1.9F, 12, 0);
        long headT = Long.MIN_VALUE;
        float headYaw, headPitch;
        boolean shifted;
    }

    // ==================== 1.20.1 apply 抄过来 ====================

    private static final float[] VANILLA = new float[36];
    private static final float[] SCRATCH = new float[N];
    private static final MercyPose.Body BODY = new MercyPose.Body();
    private static final Quaternionf Q = new Quaternionf();
    private static final Quaternionf Q_AIM = new Quaternionf();

    static void refApply(Model model, MercyClient.Exec e, FakePlayer entity) throws Exception {
        long t = e.elapsed();
        Object tr = get(e, "pose");
        if (t >= this_(tr, "endT", Integer.class)) {
            if (model.shifted) {
                model.shifted = false;
                model.body.z = 0.0F;
                model.head.z = 0.0F;
                model.head.zRot = 0.0F;
                model.rightLeg.x = -LEG_X;
                model.leftLeg.x = LEG_X;
                model.hat.copyFrom(model.head);
            }
            return;
        }
        float[] v = SCRATCH;
        Object a = call("pose", new Class<?>[]{tr.getClass(), long.class, float[].class}, tr, t, v);
        boolean v2 = this_(tr, "v2", Boolean.class);
        float mix = v2 ? (Float) call("vanillaMix", new Class<?>[]{tr.getClass(), long.class}, tr, t) : 1.0F;
        if (mix < 1.0F) {
            storeVanilla(model);
        }

        float bodyY = -v[TWIST] * DEG;
        model.body.yRot = bodyY;
        model.body.xRot = v[LEAN] * DEG;
        float crouch = Mth.clamp(v[LEAN] / 28.6F, 0.0F, 1.0F) + Mth.clamp(v[SQUAT], 0.0F, 1.0F) * 0.6F;
        float dz = -v[SHIFT];
        model.body.y = 3.2F * crouch;
        model.body.z = dz;
        model.head.y = 4.2F * crouch;
        model.head.z = dz;
        model.rightArm.y = 2.0F + 3.2F * crouch;
        model.leftArm.y = 2.0F + 3.2F * crouch;
        float leanRad = v[LEAN] * DEG;
        float crouchRad = Mth.clamp(v[LEAN], 0.0F, 28.6F) * DEG;
        float sin = Mth.sin(bodyY);
        float cos = Mth.cos(bodyY);
        float hipX = 12.0F * Mth.sin(leanRad) * sin;
        float hipZ = 12.0F * (Mth.sin(leanRad) * cos - Mth.sin(crouchRad)) + 4.0F * crouch + dz;
        float hipY = 12.0F * (Mth.cos(leanRad) - Mth.cos(crouchRad));
        model.rightLeg.x = hipX - LEG_X * cos;
        model.leftLeg.x = hipX + LEG_X * cos;
        model.rightLeg.z = hipZ + LEG_X * sin;
        model.leftLeg.z = hipZ - LEG_X * sin;
        model.rightLeg.y = 12.0F + 0.2F * crouch + hipY;
        model.leftLeg.y = 12.0F + 0.2F * crouch + hipY;

        model.rightArm.z = sin * 5.0F + dz + v[R_PULL];
        model.rightArm.x = -cos * 5.0F;
        model.leftArm.z = -sin * 5.0F + dz;
        model.leftArm.x = cos * 5.0F;

        float reach = v[REACH];
        float leftPress = f(a, "leftPress");
        if (leftPress > 0.0F) {
            float dx = f(a, "gx") - model.leftArm.x, dy = f(a, "gy") - model.leftArm.y,
                    dzAim = f(a, "gz") - reach - model.leftArm.z;
            float k = leftPress / Math.max(1.0F, Mth.sqrt(dx * dx + dy * dy + dzAim * dzAim));
            model.leftArm.x += dx * k;
            model.leftArm.y += dy * k;
            model.leftArm.z += dzAim * k;
        }
        poseArm(model.rightArm, true, v[R_RAISE], v[R_YAW], v[R_ROLL], v[R_AIM], f(a, "sx"), f(a, "sy"),
                f(a, "sz") - reach, bodyY, v2);
        poseArm(model.leftArm, false, v[L_RAISE], v[L_YAW], v[L_ROLL], v[L_GRIP], f(a, "gx"), f(a, "gy"),
                f(a, "gz") - reach, bodyY, v2);

        float comp = (float) (Math.atan2(v[SHIFT], 12.0D) * RAD_TO_DEG);
        float rLeg = v[R_LEG];
        float lLeg = v[L_LEG];
        if (comp > 0.0F == rLeg <= lLeg) {
            rLeg -= comp;
        } else {
            lLeg -= comp;
        }
        model.rightLeg.xRot = -rLeg * DEG;
        model.leftLeg.xRot = -lLeg * DEG;
        model.rightLeg.yRot = bodyY;
        model.leftLeg.yRot = bodyY;
        model.rightLeg.zRot = 0.005F;
        model.leftLeg.zRot = -0.005F;

        // 目标不在（测试里没有世界），1.20.1 同样退到目标脚底 + 1.45
        double ax = e.pl.x;
        double ay = e.pl.y + 1.45D;
        double az = e.pl.z;
        boolean moved = MercyPose.body(e, t, BODY);
        double dx = ax - (moved ? BODY.x : entity.posX);
        double dy = ay - ((moved ? BODY.y : entity.posY) + entity.getEyeHeight());
        double ddz = az - (moved ? BODY.z : entity.posZ);
        float lookYaw = (float) (Mth.atan2(-dx, ddz) * RAD_TO_DEG);
        float lookPitch = (float) (-Mth.atan2(dy, Math.sqrt(dx * dx + ddz * ddz)) * RAD_TO_DEG);
        float yaw = Mth.wrapDegrees(lookYaw - (moved ? BODY.yaw : entity.renderYawOffset));
        float look = moved ? Mth.clamp(Mth.cos(BODY.flip * DEG), 0.0F, 1.0F) : 1.0F;
        MercyCurve.Keys lookW = this_(tr, "lookW", MercyCurve.Keys.class);
        if (lookW != null) {
            look *= Mth.clamp(lookW.sample(0, t), 0.0F, 1.0F);
        }
        float headYaw = Mth.clamp(yaw, -75.0F, 75.0F) * look;
        float headPitch = lookPitch * look;
        if (v2) {
            long dt = t - model.headT;
            if (model.headT == Long.MIN_VALUE || dt < 0L || dt > 250L) {
                model.headYaw = headYaw;
                model.headPitch = headPitch;
            } else if (dt > 0L) {
                float k = 1.0F - (float) Math.exp(-dt / 80.0D);
                model.headYaw += (headYaw - model.headYaw) * k;
                model.headPitch += (headPitch - model.headPitch) * k;
            }
            model.headT = t;
            headYaw = model.headYaw;
            headPitch = model.headPitch;
        }
        model.head.yRot = headYaw * DEG;
        model.head.xRot = Mth.clamp(headPitch + v[NOD], -60.0F, 60.0F) * DEG;
        model.head.zRot = v[TILT] * DEG;
        if (moved) {
            refPlant(model, BODY, e.pe.y);
        }
        if (mix < 1.0F) {
            mixVanilla(model, mix);
        }
        model.hat.copyFrom(model.head);
        model.shifted = true;
    }

    private static void refPlant(Model model, MercyPose.Body body, double ground) {
        float lift = (float) (body.y - ground);
        float turn = Math.max(Math.abs(body.flip), Math.abs(body.roll));
        if (Math.abs(lift) >= 0.22F || turn >= 20.0F) return;
        float strength = Mth.clamp((0.22F - Math.abs(lift)) / 0.10F, 0, 1)
                * Mth.clamp((20.0F - turn) / 15.0F, 0, 1);
        float reach = Math.max(sole(model.rightLeg), sole(model.leftLeg));
        float dy = strength * Mth.clamp(24.016F + lift * (16.0F / 0.9375F) - reach, -1.4F, 1.6F);
        model.body.y += dy;
        model.head.y += dy;
        model.rightArm.y += dy;
        model.leftArm.y += dy;
        model.rightLeg.y += dy;
        model.leftLeg.y += dy;
    }

    private static float sole(Part leg) {
        return leg.y + 12.0F * Mth.cos(leg.xRot) + 2.0F * Math.abs(Mth.sin(leg.xRot));
    }

    private static Part[] parts(Model m) {
        return new Part[]{m.body, m.head, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
    }

    private static void storeVanilla(Model model) {
        Part[] parts = parts(model);
        for (int i = 0; i < parts.length; i++) {
            Part m = parts[i];
            int o = i * 6;
            VANILLA[o] = m.x;
            VANILLA[o + 1] = m.y;
            VANILLA[o + 2] = m.z;
            VANILLA[o + 3] = m.xRot;
            VANILLA[o + 4] = m.yRot;
            VANILLA[o + 5] = m.zRot;
        }
        VANILLA[2] = 0.0F;
        VANILLA[8] = 0.0F;
        VANILLA[11] = 0.0F;
        VANILLA[24] = -LEG_X;
        VANILLA[30] = LEG_X;
    }

    private static void mixVanilla(Model model, float w) {
        Part[] parts = parts(model);
        for (int i = 0; i < parts.length; i++) {
            Part m = parts[i];
            int o = i * 6;
            m.x = Mth.lerp(w, VANILLA[o], m.x);
            m.y = Mth.lerp(w, VANILLA[o + 1], m.y);
            m.z = Mth.lerp(w, VANILLA[o + 2], m.z);
            m.xRot = lerpAngle(w, VANILLA[o + 3], m.xRot);
            m.yRot = lerpAngle(w, VANILLA[o + 4], m.yRot);
            m.zRot = lerpAngle(w, VANILLA[o + 5], m.zRot);
        }
    }

    private static float lerpAngle(float w, float from, float to) {
        float d = (to - from) % Mth.TWO_PI;
        if (d > Mth.PI) {
            d -= Mth.TWO_PI;
        } else if (d < -Mth.PI) {
            d += Mth.TWO_PI;
        }
        return from + d * w;
    }

    private static void poseArm(Part arm, boolean right, float raise, float yaw, float roll, float aim,
                                float ax, float ay, float az, float bodyY, boolean slerp) {
        float yRot = (right ? -yaw : yaw) * DEG + bodyY;
        float xRot = -raise * DEG;
        boolean aimed = false;
        if (aim > 0.001F) {
            float dx = ax - arm.x;
            float dy = ay - arm.y;
            float dz = az - arm.z;
            float h = Mth.sqrt(dx * dx + dz * dz);
            float aimX = -(float) Mth.atan2(h, dy);
            float aimY = (float) Mth.atan2(-dx, -dz);
            float w = Math.min(aim, 1.0F);
            if (slerp) {
                Q.rotationY(yRot).rotateX(xRot).slerp(Q_AIM.rotationY(aimY).rotateX(aimX), w);
                aimed = true;
            } else {
                xRot = Mth.lerp(w, xRot, aimX);
                yRot = Mth.lerp(w, yRot, aimY);
            }
        }
        if (aimed) {
            Q.rotateY((right ? roll : -roll) * DEG);
        } else {
            Q.rotationY(yRot).rotateX(xRot).rotateY((right ? roll : -roll) * DEG);
        }
        float qx = Q.x, qy = Q.y, qz = Q.z, qw = Q.w;
        float m00 = 1.0F - 2.0F * (qy * qy + qz * qz);
        float m10 = 2.0F * (qx * qy + qz * qw);
        float m20 = 2.0F * (qx * qz - qy * qw);
        float m21 = 2.0F * (qy * qz + qx * qw);
        float m22 = 1.0F - 2.0F * (qx * qx + qy * qy);
        arm.xRot = (float) Mth.atan2(m21, m22);
        arm.yRot = (float) Math.asin(Mth.clamp(-m20, -1.0F, 1.0F));
        arm.zRot = (float) Mth.atan2(m10, m00);
    }

    // ==================== 对拍 ====================

    @Test
    void thirteenVariantsMatch() throws Exception {
        assertEquals(13, MercyVariant.values().length);
        StringBuilder report = new StringBuilder();
        for (MercyVariant variant : MercyVariant.values()) {
            report.append(run(variant));
        }
        System.out.print(report);
    }

    // 细胳膊的模型两臂 y 是 2.5，原版不复位；处决完要放回 2.5，不是 1.20.1 每帧写的 2.0
    @Test
    void slimArmsRestored() throws Exception {
        MercyPlan.Plan p = plan(MercyVariant.LICH_A);
        FakePlayer player = player();
        MercyClient.Exec e = exec(p, MercyPose.track(p, false, 1.0F, 7), player);
        ModelBiped model = new ModelBiped();
        model.bipedRightArm.rotationPointY = 2.5F;
        model.bipedLeftArm.rotationPointY = 2.5F;
        int end = get(e.pose, "endT");
        for (long t = 0; t <= end + STEP; t += STEP) {
            e.frozenAt = t;
            vanilla(model, player);
            MercyPose.apply(model, player);
        }
        assertEquals(2.5F, model.bipedRightArm.rotationPointY, 0.0F);
        assertEquals(2.5F, model.bipedLeftArm.rotationPointY, 0.0F);
        assertEquals(0.0F, model.bipedBody.rotationPointY, 0.0F);
        unregister(player);
    }

    private static String run(MercyVariant variant) throws Exception {
        MercyPlan.Plan p = plan(variant);
        FakePlayer player = player();
        MercyClient.Exec e = exec(p, MercyPose.track(p, false, 1.0F, 7), player);
        ModelBiped real = new ModelBiped();
        Model ref = new Model();
        int end = get(e.pose, "endT");
        StringBuilder out = new StringBuilder();
        float worst = 0.0F;
        int frames = 0;
        for (long t = 0; t <= end + STEP; t += STEP) {
            e.frozenAt = t;
            vanilla(real, player);
            toReference(real, ref);
            MercyPose.apply(real, player);
            refApply(ref, e, player);
            float d = diff(real, ref);
            worst = Math.max(worst, d);
            frames++;
            assertTrue(d <= EPS, variant + " t=" + t + " 差 " + d);
        }
        out.append(variant).append(" endT ").append(end).append(" frames ").append(frames)
                .append(" maxdiff ").append(worst).append('\n');
        // 点名的 5 个时刻单独再走一遍（新的轨道和模型，头的滞后从这一刻起算），打出右臂、头、身子的角度
        for (int pct : PCT) {
            long t = (long) end * pct / 100 / STEP * STEP;
            MercyClient.Exec e2 = exec(p, MercyPose.track(p, false, 1.0F, 7), player);
            e2.frozenAt = t;
            ModelBiped r2 = new ModelBiped();
            Model f2 = new Model();
            vanilla(r2, player);
            toReference(r2, f2);
            MercyPose.apply(r2, player);
            refApply(f2, e2, player);
            float d = diff(r2, f2);
            assertTrue(d <= EPS, variant + " @" + pct + "% 差 " + d);
            out.append(String.format(java.util.Locale.ROOT,
                    "  %3d%% t=%5d rArm %8.4f %8.4f %8.4f | %8.4f %8.4f %8.4f  head %8.4f %8.4f %8.4f  body %8.4f %8.4f  d=%.1e%n",
                    pct, t, r2.bipedRightArm.rotateAngleX, r2.bipedRightArm.rotateAngleY, r2.bipedRightArm.rotateAngleZ,
                    f2.rightArm.xRot, f2.rightArm.yRot, f2.rightArm.zRot,
                    r2.bipedHead.rotateAngleX, r2.bipedHead.rotateAngleY, r2.bipedHead.rotateAngleZ,
                    r2.bipedBody.rotateAngleX, r2.bipedBody.rotateAngleY, d));
        }
        unregister(player);
        return out.toString();
    }

    private static MercyPlan.Plan plan(MercyVariant v) {
        int stabs = v.thrall ? 1 : 3;
        return new MercyPlan.Plan(stabs, stabs, v, new int[]{-1, -1, -1}, new int[3], false, 0, false, false);
    }

    // 1.12.2 原版 setRotationAngles 摆一个走路中的姿态（不带注入）
    private static void vanilla(ModelBiped m, FakePlayer player) {
        m.swingProgress = 0.0F;
        m.isSneak = false;
        m.setRotationAngles(1.3F, 0.4F, 37.0F, 12.0F, -8.0F, 0.0625F, player);
    }

    // 原版这一帧写过的那些照抄到 1.20.1 那边；1.20.1 每帧写、1.12.2 不写的身子 y、两臂 y 填 1.20.1 的值，两边都不写的不动
    private static void toReference(ModelBiped m, Model r) {
        copyRot(m.bipedHead, r.head);
        r.head.y = m.bipedHead.rotationPointY;
        r.body.xRot = m.bipedBody.rotateAngleX;
        r.body.yRot = m.bipedBody.rotateAngleY;
        r.body.y = 0.0F;
        copyRot(m.bipedRightArm, r.rightArm);
        copyRot(m.bipedLeftArm, r.leftArm);
        r.rightArm.x = m.bipedRightArm.rotationPointX;
        r.rightArm.z = m.bipedRightArm.rotationPointZ;
        r.leftArm.x = m.bipedLeftArm.rotationPointX;
        r.leftArm.z = m.bipedLeftArm.rotationPointZ;
        r.rightArm.y = 2.0F;
        r.leftArm.y = 2.0F;
        copyRot(m.bipedRightLeg, r.rightLeg);
        copyRot(m.bipedLeftLeg, r.leftLeg);
        r.rightLeg.y = m.bipedRightLeg.rotationPointY;
        r.leftLeg.y = m.bipedLeftLeg.rotationPointY;
        r.rightLeg.z = m.bipedRightLeg.rotationPointZ;
        r.leftLeg.z = m.bipedLeftLeg.rotationPointZ;
        r.hat.copyFrom(r.head);
    }

    private static void copyRot(ModelRenderer m, Part r) {
        r.xRot = m.rotateAngleX;
        r.yRot = m.rotateAngleY;
        r.zRot = m.rotateAngleZ;
    }

    private static float diff(ModelBiped m, Model r) {
        ModelRenderer[] a = {m.bipedBody, m.bipedHead, m.bipedHeadwear, m.bipedRightArm, m.bipedLeftArm,
                m.bipedRightLeg, m.bipedLeftLeg};
        Part[] b = {r.body, r.head, r.hat, r.rightArm, r.leftArm, r.rightLeg, r.leftLeg};
        float d = 0.0F;
        for (int i = 0; i < a.length; i++) {
            d = Math.max(d, Math.abs(a[i].rotationPointX - b[i].x));
            d = Math.max(d, Math.abs(a[i].rotationPointY - b[i].y));
            d = Math.max(d, Math.abs(a[i].rotationPointZ - b[i].z));
            d = Math.max(d, Math.abs(a[i].rotateAngleX - b[i].xRot));
            d = Math.max(d, Math.abs(a[i].rotateAngleY - b[i].yRot));
            d = Math.max(d, Math.abs(a[i].rotateAngleZ - b[i].zRot));
        }
        return d;
    }

    private static FakePlayer player() throws Exception {
        FakePlayer p = (FakePlayer) UNSAFE.allocateInstance(FakePlayer.class);
        p.posX = 0.6D * 1.25D;
        p.posY = 64.0D;
        p.posZ = 0.8D * 1.25D;
        p.renderYawOffset = 143.13F;
        return p;
    }

    private static MercyClient.Exec exec(MercyPlan.Plan p, MercyPose.Track track, FakePlayer player)
            throws Exception {
        MercyClient.Exec e = (MercyClient.Exec) UNSAFE.allocateInstance(MercyClient.Exec.class);
        Vec3d pl = new Vec3d(0.0D, 64.0D, 0.0D);
        Vec3d f = new Vec3d(0.6D, 0.0D, 0.8D);
        set(e, "plan", p);
        set(e, "variant", p.variant());
        set(e, "pl", pl);
        set(e, "pe", new Vec3d(player.posX, player.posY, player.posZ));
        set(e, "f", f);
        set(e, "s", new Vec3d(f.z, 0.0D, -f.x));
        set(e, "dist", 1.25D);
        set(e, "side", 1);
        set(e, "handbackMs", MercyTimeline.handbackMs(p, false));
        set(e, "pose", track);
        e.frozenAt = 0L;
        Int2ObjectOpenHashMap<MercyClient.Exec> map = get(null, MercyClient.class, "BY_EXECUTOR");
        map.put(player.getEntityId(), e);
        return e;
    }

    private static void unregister(FakePlayer player) throws Exception {
        Int2ObjectOpenHashMap<MercyClient.Exec> map = get(null, MercyClient.class, "BY_EXECUTOR");
        map.remove(player.getEntityId());
    }

    // ==================== 反射 ====================

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void set(Object o, String name, Object value) throws Exception {
        field(o.getClass(), name).set(o, value);
    }

    @SuppressWarnings("unchecked")
    private static <T> T get(Object o, String name) throws Exception {
        return (T) field(o.getClass(), name).get(o);
    }

    @SuppressWarnings("unchecked")
    private static <T> T get(Object o, Class<?> c, String name) throws Exception {
        return (T) field(c, name).get(o);
    }

    private static <T> T this_(Object o, String name, Class<T> type) throws Exception {
        return type.cast(field(o.getClass(), name).get(o));
    }

    private static float f(Object o, String name) throws Exception {
        return field(o.getClass(), name).getFloat(o);
    }

    private static Object call(String name, Class<?>[] types, Object... args) throws Exception {
        Method m = MercyPose.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(null, args);
    }

    private static Object call0(Object target, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(target, args);
    }

    private static Unsafe unsafe() {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (Unsafe) f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
