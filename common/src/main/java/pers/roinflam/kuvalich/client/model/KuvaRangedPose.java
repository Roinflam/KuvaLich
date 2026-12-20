package pers.roinflam.kuvalich.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.base.entity.KuvaGunKind;
import pers.roinflam.kuvalich.base.entity.KuvaRangedGoal;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationProcessor;

import java.util.WeakHashMap;

/**
 * 玄骸的枪顺着右前臂（枪口朝拳头前面）。它胸厚臂短，左手够不到右手前面太远，
 * 步枪、霰弹的左手只托在枪身侧下方；手枪单手，双枪两手轮流后坐，弓右手持弓、左手拉弦，发射器扛在右肩，重炮夹在腰侧。
 */
public final class KuvaRangedPose {
    private static final WeakHashMap<AbstractKuva, Aim> AIMS = new WeakHashMap<>();
    private static final WeakHashMap<AbstractKuva, Hold> HOLDS = new WeakHashMap<>();

    private static final int RIFLE = 0, PISTOL = 1, DUAL = 2, BOW = 3, LAUNCHER = 4, HEAVY = 5, THRALL = 6;
    // 每行：右上臂、右前臂、左上臂、左前臂各三个转角（骨骼上的弧度，x 正 = 往前抬）。
    // 玄骸的几行是按拳头位置和枪口朝向反解出来的，奴仆那行是手调的
    private static final float[][] AIM = {
            {1.05F, 0.04F, 0.31F, 0.60F, 0.14F, -0.73F, 1.39F, -0.45F, -1.21F, 0.81F, -0.14F, 0.35F},
            {1.34F, -0.10F, 0.44F, 0.39F, -0.14F, -0.70F, 0.21F, 0.00F, -0.21F, 0.59F, -0.14F, 0.35F},
            {1.35F, 0.09F, 0.30F, 0.34F, -0.10F, -0.67F, 1.37F, -0.21F, -1.13F, 0.66F, -0.14F, 0.35F},
            {0.39F, -0.73F, 0.51F, 1.25F, 0.16F, -1.35F, 1.10F, -0.30F, -1.48F, 1.49F, -0.14F, 0.35F},
            {1.34F, -0.91F, 1.23F, 0.23F, -0.06F, -1.45F, 1.57F, -0.23F, -1.31F, 0.89F, -0.14F, 0.35F},
            {0.15F, 0.59F, 0.35F, 0.90F, 0.21F, 0.53F, 1.34F, -0.67F, -1.09F, 0.71F, -0.14F, 0.35F},
            {0.83F, -0.11F, 0.07F, 1.14F, 0.40F, 0.01F, 0.74F, 0.16F, -0.17F, 1.30F, -0.72F, 0.18F}};
    private static final float[][] LOW = {
            {0.87F, 0.03F, 0.33F, 0.44F, -0.04F, -0.88F, 1.32F, -0.67F, -1.12F, 0.75F, -0.14F, 0.35F},
            {0.23F, -0.26F, 0.25F, 0.83F, 0.04F, -1.08F, 0.21F, 0.00F, -0.21F, 0.59F, -0.14F, 0.35F},
            {0.94F, 0.14F, 0.24F, 0.28F, -0.12F, -0.78F, 1.14F, -0.62F, -1.11F, 0.77F, -0.14F, 0.35F},
            {-0.06F, -0.46F, 0.25F, 1.12F, 0.27F, -0.89F, 1.29F, -0.67F, -1.15F, 0.80F, -0.14F, 0.35F},
            {1.02F, -0.68F, 1.23F, 0.21F, 0.03F, -1.71F, 1.43F, -0.58F, -1.19F, 0.80F, -0.14F, 0.35F},
            {-0.11F, 0.70F, 0.22F, 0.92F, 0.13F, 0.52F, 1.29F, -0.70F, -1.09F, 0.74F, -0.14F, 0.35F},
            {0.50F, -0.11F, 0.07F, 1.02F, 0.40F, 0.01F, 0.46F, 0.16F, -0.17F, 1.18F, -0.72F, 0.18F}};
    /** 换弹：枪收到胸前斜过来，左臂是手按到枪上的位置（弓不换弹，那行只占位） */
    private static final float[][] LOAD = {
            {0.73F, 0.61F, 0.65F, 1.14F, 0.36F, 0.54F, 1.31F, -0.55F, -1.17F, 0.79F, -0.14F, 0.35F},
            {0.69F, 0.59F, 0.58F, 1.21F, 0.27F, 0.54F, 1.31F, -0.61F, -1.09F, 0.70F, -0.14F, 0.35F},
            {0.80F, 0.49F, 0.48F, 1.18F, 0.26F, 0.28F, 1.22F, -0.37F, -1.26F, 0.94F, -0.14F, 0.35F},
            {-0.06F, -0.46F, 0.25F, 1.12F, 0.27F, -0.89F, 1.29F, -0.67F, -1.15F, 0.80F, -0.14F, 0.35F},
            {0.98F, -0.04F, 0.58F, 0.46F, 0.12F, -0.95F, 1.31F, -0.51F, -1.16F, 0.77F, -0.14F, 0.35F},
            {0.04F, 0.63F, 0.30F, 1.11F, 0.10F, 0.55F, 1.32F, -0.59F, -1.14F, 0.76F, -0.14F, 0.35F},
            {0.30F, -0.11F, 0.07F, 1.55F, 0.55F, 0.01F, 0.60F, 0.16F, -0.17F, 1.30F, -0.72F, 0.18F}};
    /** 弓：左手搭在弦上还没拉开时的左臂（拉满就是瞄准那行） */
    private static final float[] NOCK = {1.91F, -0.39F, -1.19F, 0.42F, -0.14F, 0.35F};
    /** 换弹时左手摸到腰上的左臂：玄骸、奴仆 */
    private static final float[] BELT = {0.80F, -1.23F, -1.35F, 0.69F, -0.14F, 0.35F};
    private static final float[] THRALL_BELT = {0.10F, 0.10F, -0.22F, 0.55F, -0.30F, 0.12F};

    private static final class Hold {
        float ready, last;
        boolean reloading;
        float reloadAt;
    }

    private static final class Aim {
        final KuvaRangedGoal.Style style;
        final Vec3 focus;
        final int start;
        final Matrix4f inverseOrigin = new Matrix4f();
        int end, sampled, shots;
        boolean fired;
        float weight;
        Vec3 base, tip;

        Aim(int tick, KuvaRangedGoal.Style style, Vec3 focus) {
            this.style = style;
            this.focus = focus;
            start = tick;
            end = tick + style.anticipation + 1;
        }
    }

    private KuvaRangedPose() {}

    public static void cue(AbstractKuva mob, int phase, KuvaRangedGoal.Style style, Vec3 target) {
        if (phase == KuvaRangedGoal.WINDUP) {
            AIMS.put(mob, new Aim(mob.tickCount, style, target));
        } else if (phase == KuvaRangedGoal.CAST || phase == KuvaRangedGoal.CANCEL) {
            Aim old = AIMS.get(mob);
            if (old != null) {
                old.end = mob.tickCount;
                old.fired = phase == KuvaRangedGoal.CAST;
                if (old.fired) old.shots++;
            }
        }
    }

    public static Vec3 tip(AbstractKuva mob, Vec3 fallback) {
        Aim aim = AIMS.get(mob);
        return aim != null && aim.tip != null && mob.tickCount - aim.sampled <= 2 ? aim.tip : fallback;
    }

    public static void frame(AbstractKuva mob, Matrix4f origin, float partial) {
        Aim aim = AIMS.get(mob);
        if (aim == null) return;
        aim.base = mob.getPosition(partial);
        aim.inverseOrigin.set(origin).invert();
    }

    public static void gun(AbstractKuva mob, PoseStack pose) {
        Aim aim = AIMS.get(mob);
        if (aim == null || aim.base == null) return;
        // 两个独立模型的 thirdperson_hand → muzzle_flash，按各自的第三人称缩放换算。
        boolean cannon = aim.style == KuvaRangedGoal.Style.ZARR;
        Vector3f tip = cannon ? new Vector3f(0, 2.55F, -30.35F).mul(.53F/16)
                : new Vector3f(0, 1.65F, -14.85F).mul(.65F/16);
        orient(aim, mob, pose, new Vector3f(0, 0, -1), tip);
    }

    public static void kit(AbstractKuva mob, PoseStack pose, CoreGeoBone kit) {
        Aim aim = AIMS.get(mob);
        if (aim == null || aim.base == null) return;
        Quaternionf local = new Quaternionf().rotationZYX(kit.getRotZ(), kit.getRotY(), kit.getRotX());
        orient(aim, mob, pose, new Vector3f(-1, 0, 0).rotate(local),
                new Vector3f(-11.4F, 2.28F, -.42F).mul(1F/16).rotate(local));
    }

    // 先消去观察者的视角和走路晃动，再绕持握点转向预警时锁定的位置。
    private static void orient(Aim aim, AbstractKuva mob, PoseStack pose, Vector3f front, Vector3f tip) {
        Matrix4f grip = new Matrix4f(aim.inverseOrigin).mul(pose.last().pose());
        Vector3f direction = aim.focus.subtract(aim.base).toVector3f();
        grip.invert(new Matrix4f()).transformPosition(direction);
        if (!direction.isFinite() || direction.lengthSquared() < .01F) return;
        Quaternionf delta = new Quaternionf().rotationTo(front, direction.normalize());
        Quaternionf turn = new Quaternionf().slerp(delta, aim.weight);
        if (!turn.isFinite()) return;
        pose.mulPose(turn);
        grip.transformPosition(tip.rotate(turn));
        if (tip.isFinite() && tip.lengthSquared() <= 24F) {
            aim.tip = aim.base.add(new Vec3(tip));
            aim.sampled = mob.tickCount;
        }
    }

    static void apply(AnimationProcessor<?> bones, AbstractKuva mob, float partial,
                      KuvaPoseLayer.Additive out) {
        float now = mob.tickCount + partial;
        Aim aim = AIMS.get(mob);
        if (aim != null && (now - aim.end > 8 || now < aim.start)) {
            AIMS.remove(mob);
            aim = null;
        }
        int stance = mob.getGunStance();
        Hold hold = HOLDS.get(mob);
        if (hold == null) {
            if (stance == AbstractKuva.GUN_NONE && aim == null) return;
            hold = new Hold();
            hold.last = now;
            HOLDS.put(mob, hold);
        }
        KuvaGunKind kind = KuvaGunKind.of(mob);
        if (kind == null) {
            HOLDS.remove(mob);
            return;
        }
        float dt = Mth.clamp(now - hold.last, 0, 5);
        hold.last = now;
        boolean held = stance != AbstractKuva.GUN_NONE;
        hold.ready = Mth.clamp(hold.ready + (held ? dt / 6 : -dt / 8), 0, 1);
        if (stance != AbstractKuva.GUN_RELOAD) {
            hold.reloading = false;
        } else if (!hold.reloading) {
            hold.reloading = true;
            hold.reloadAt = now;
        }
        if (!held && hold.ready <= 0 && aim == null) {
            HOLDS.remove(mob);
            return;
        }

        boolean lich = mob instanceof KuvaMasterEntity;
        int set = !lich ? THRALL : switch (kind) {
            case RIFLE, SHOTGUN -> RIFLE;
            case PISTOL, BEAM -> PISTOL;
            case DUAL -> DUAL;
            case BOW -> BOW;
            case LAUNCHER -> LAUNCHER;
            case HEAVY -> HEAVY;
        };
        boolean heavy = set == HEAVY || set == LAUNCHER;
        float recovery = aim == null ? 0 : now - aim.end;
        float lift = aim == null ? 0 : ease((now - aim.start) / (heavy ? 10 : 7)) * (1 - ease((recovery - 1) / 7));
        float kick = aim == null || !aim.fired || recovery < 0 ? 0 : Mth.sin(Mth.clamp(recovery / 5, 0, 1) * Mth.PI)
                * switch (kind) {
                    case HEAVY, LAUNCHER -> 0.14F;
                    case SHOTGUN -> 0.09F;
                    case RIFLE -> 0.07F;
                    case BOW -> 0F;
                    default -> 0.035F;
                };
        if (aim != null) aim.weight = lift * (1 - kick);
        float pitch = Mth.clamp(mob.getXRot(), -35, 35) * Mth.DEG_TO_RAD * lift;

        float[] pose = POSE;
        for (int i = 0; i < 12; i++) pose[i] = Mth.lerp(lift, LOW[set][i], AIM[set][i]);
        if (set == BOW && aim != null) {
            float draw = !aim.fired || recovery < 0 ? ease((now - aim.start - 3) / (aim.style.anticipation - 3))
                    : 1 - ease(recovery / 2);
            for (int i = 0; i < 6; i++) pose[6 + i] = Mth.lerp(lift, LOW[set][6 + i], Mth.lerp(draw, NOCK[i], AIM[set][6 + i]));
        }
        pose[0] -= pitch;
        pose[6] -= pitch * 0.6F;
        boolean leftShot = set == DUAL && aim != null && (aim.shots & 1) == 0;
        pose[3] += leftShot ? 0 : kick;
        pose[9] += set == DUAL ? (leftShot ? kick : 0) : set == PISTOL ? 0 : kick * 0.6F;

        float load = 0, look = 0, jolt = 0;
        if (hold.reloading && kind.reload > 0) {
            float u = Mth.clamp((now - hold.reloadAt) / kind.reload, 0, 1);
            load = ease(u / 0.12F) * (1 - ease((u - 0.88F) / 0.12F));
            reload(pose, set, u, load);
            look = load * (1 - 0.5F * bump((u - 0.56F) / 0.3F));
            jolt = set == DUAL ? 0 : bump((u - 0.50F) / 0.12F);
        }

        float w = Math.max(ease(hold.ready), lift);
        String[] names = lich ? LICH_ARMS : THRALL_ARMS;
        for (int i = 0; i < 4; i++) {
            aim(out, bones.getBone(names[i]), w, pose[i * 3], pose[i * 3 + 1], pose[i * 3 + 2]);
        }
        float turn = set == BOW ? 0.65F : 0.13F;
        float side = turn * (0.45F * w * (1 - lift) + lift);
        out.add(bones.getBone("waist"), KuvaPoseLayer.ROT_X, kick * 0.39F - lift * 0.06F - look * 0.05F - jolt * 0.06F);
        out.add(bones.getBone("waist"), KuvaPoseLayer.ROT_Y, side);
        out.add(bones.getBone("Head"), KuvaPoseLayer.ROT_Y, set == BOW ? -side * 0.85F : 0);
        out.add(bones.getBone("Head"), KuvaPoseLayer.ROT_X, -look * 0.32F);
    }

    private static final float[] POSE = new float[12];
    private static final String[] LICH_ARMS = {"RArm", "RArmF", "LArm", "LArmF"};
    private static final String[] THRALL_ARMS = {"RArm", "RH", "LArm", "LH"};

    /**
     * 换弹：枪收到胸前斜过来，左手下去摸腰（0.1～0.4）、上来拍进枪里（0.5 枪身一顿）、往后一拉（0.64～0.8），再端回去。
     * 双枪腾不出手，两把收到胸前一起甩一下
     */
    private static void reload(float[] pose, int set, float u, float w) {
        float[] load = LOAD[set];
        float seat = bump((u - 0.50F) / 0.12F);
        for (int i = 0; i < 6; i++) pose[i] = Mth.lerp(w, pose[i], load[i]);
        if (set == DUAL) {
            float flick = bump((u - 0.30F) / 0.45F);
            for (int i = 6; i < 12; i++) pose[i] = Mth.lerp(w, pose[i], load[i]);
            pose[3] += 0.30F * flick - 0.12F * seat;
            pose[9] += 0.30F * flick - 0.12F * seat;
            return;
        }
        float reach = ease((u - 0.10F) / 0.16F) * (1 - ease((u - 0.38F) / 0.14F));
        float rack = bump((u - 0.64F) / 0.16F);
        float[] belt = set == THRALL ? THRALL_BELT : BELT;
        for (int i = 0; i < 6; i++) pose[6 + i] = Mth.lerp(w, pose[6 + i], Mth.lerp(reach, load[6 + i], belt[i]));
        pose[0] -= 0.10F * reach;
        pose[3] += 0.10F * reach - 0.30F * seat + 0.12F * rack;
        pose[5] += 0.22F * rack;
        pose[6] += 0.16F * seat - 0.30F * rack;
        pose[9] += 0.36F * rack;
    }

    private static float bump(float t) {
        return t <= 0 || t >= 1 ? 0 : Mth.sin(t * Mth.PI);
    }

    private static void aim(KuvaPoseLayer.Additive out, CoreGeoBone b, float t, float x, float y, float z) {
        if (b == null) return;
        out.add(b, KuvaPoseLayer.ROT_X, (x - b.getRotX()) * t);
        out.add(b, KuvaPoseLayer.ROT_Y, (y - b.getRotY()) * t);
        out.add(b, KuvaPoseLayer.ROT_Z, (z - b.getRotZ()) * t);
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
