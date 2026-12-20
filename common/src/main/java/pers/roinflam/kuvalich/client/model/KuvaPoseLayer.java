package pers.roinflam.kuvalich.client.model;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.base.entity.KuvaBodyAnim;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.nemesis.KuvaAppearance;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationProcessor;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import org.jetbrains.annotations.Nullable;

import java.util.WeakHashMap;

/**
 * 主控制器和出手层写完关键帧后，叠上视线、受击和配饰的惯性。控制器切换时从上一帧画出来的姿势接入。
 * GeckoLib 的骨骼由同一模型的所有实体共用，暂停和指南预览又不一定刷新关键帧。
 * 叠加和插值都要先记住改写前的值，下一帧只撤回仍然留在骨骼上的改动。
 */
final class KuvaPoseLayer {

    /** 出手那层会动到的骨骼（淡的时候整套一起淡，走路那层的骨骼也在里面，淡出时不会漏） */
    static final String[] LICH_BONES = {"root", "waist", "Head", "helmet", "RArm", "RArmF", "LArm", "LArmF",
            "LLeg", "LLegF", "RLeg", "RLegF", "LF", "RF", "banner"};
    static final String[] THRALL_BONES = {"root", "waist", "Head", "RArm", "RH", "LArm", "LH",
            "LLeg", "LLegF", "RLeg", "RLegF", "LF", "RF"};

    /** 头最多转多少度 */
    private static final float MAX_YAW = 70.0F;
    private static final float MAX_PITCH = 35.0F;
    /** 玄骸转头时腰分走的比例：脖子短、头盔大，只转头像拧螺丝 */
    private static final float LICH_WAIST_SHARE = 0.3F;

    private static final int X = 0;
    private static final int Y = 1;
    private static final int Z = 2;
    static final int ROT_X = X;
    static final int ROT_Y = Y;
    static final int ROT_Z = Z;

    private KuvaPoseLayer() {
    }

    /**
     * 在 {@code setCustomAnimations} 里、父类之后调。{@code added} 是这个模型自己的那一份（同一个模型的骨骼所有实体共用）；
     * 模型在这之后还要叠别的转角（玄骸说话点头）也走它
     */
    static void apply(GeoModel<?> model, AbstractKuva entity, AnimationState<?> state, boolean lich, Additive added) {
        added.restore();
        AnimationProcessor<?> processor = model.getAnimationProcessor();
        KuvaBodyAnim anim = entity.getBodyAnim();
        Motion motion = added.motions.computeIfAbsent(anim, unused -> new Motion());
        MercyState phase = entity.getMercyState();
        long now = AbstractKuva.CLIENT_CLOCK.getAsLong();
        long elapsed = entity.mercyClip == null ? -1L : MercyClient.elapsedMs(entity.getId());
        // 和选片器一样，处决包可能先于同步状态到达。
        if (elapsed >= 0 && (phase == MercyState.NONE || phase == MercyState.DOWNED)) {
            phase = MercyState.EXECUTING;
        }
        boolean dying = phase == MercyState.NONE && entity.isDeadOrDying();
        motion.prepare(anim, phase, dying, lich, now, elapsed);
        if (dying) {
            dissolve(processor, entity.deathTime + state.getPartialTick(), lich, added);
        } else if (phase == MercyState.NONE) {
            look(processor, state, lich, added);
            if (entity.getId() >= 0 && entity.mercyClip == null) {
                KuvaRangedPose.apply(processor, entity, state.getPartialTick(), added);
                motion.flinch(processor, entity, lich, state.getPartialTick(), added, now);
            }
            if (lich) {
                float stride = Math.min(1F, Math.abs(state.getLimbSwingAmount()));
                float angle = state.getLimbSwing() * 0.68F + 0.8F;
                float drift = (entity.tickCount + state.getPartialTick() + entity.getId()) * 0.105F;
                float swing = entity.swinging ? impulse((entity.swingTime + state.getPartialTick()) / 6F, 0.24F) : 0F;
                CoreGeoBone banner = processor.getBone("banner");
                added.add(banner, X, 0.035F * Mth.sin(drift) + 0.24F * stride * Mth.sin(angle) + 0.19F * swing);
                added.add(banner, Z, 0.058F * stride * Mth.cos(angle) - 0.065F * swing);
            }
        } else if (phase == MercyState.EXECUTING) {
            react(processor, entity, lich, added);
        }
        fade(processor, anim, lich ? LICH_BONES : THRALL_BONES, added, now);
        if (entity.getId() >= 0) {
            motion.sway(processor, entity, state.getPartialTick(), lich, phase == MercyState.NONE && !dying, added, now);
        }
    }

    private static float smooth(float t) {
        float u = Mth.clamp(t, 0F, 1F);
        return u * u * (3F - 2F * u);
    }

    private static float impulse(float t, float delay) {
        float u = (t - delay) / (1F - delay);
        if (u <= 0 || u >= 1) return 0;
        if (u < 0.20F) return smooth(u / 0.20F);
        if (u < 0.68F) return 1F - 1.16F * smooth((u - 0.20F) / 0.48F);
        return -0.16F * (1F - smooth((u - 0.68F) / 0.32F));
    }

    /** 普通死亡仍站着晶化，在外壳碎裂前收肩垂首。处决有自己的收尾。 */
    private static void dissolve(AnimationProcessor<?> p, float ticks, boolean lich, Additive a) {
        float t = ticks / (lich ? 7F : 4F);
        float settle = smooth(t);
        a.add(p.getBone("waist"), X, 0.085F * impulse(t, 0) - 0.19F * settle);
        a.add(p.getBone("Head"), X, 0.13F * impulse(t, 0.08F) - 0.25F * smooth((t - 0.13F) / 0.87F));
        a.add(p.getBone("LArm"), X, -0.12F * settle);
        a.add(p.getBone("RArm"), X, -0.12F * settle);
        if (lich) a.add(p.getBone("banner"), X, 0.28F * impulse(t, 0.26F));
    }

    /**
     * 挂件的一根摆轴。记的是它在世界里的角：追着「身体的角 + 想停的位置」走，和身体的差就是该叠的摆角。
     * 身体一动它先落后、再荡过头；想停的位置变了（腿把衣摆顶开）也是荡过去，不是贴着走。
     */
    private static final class Spring {
        private float at;
        private float speed;
        private boolean live;

        float step(float body, float rest, float dt, float stiffness, float damping) {
            float goal = body + rest;
            if (!live || dt < 0F || dt > 0.25F) {
                live = true;
                at = goal;
                speed = 0F;
            } else if (dt > 0F) {
                int n = Mth.ceil(dt * 120F);
                float h = dt / n;
                for (int i = 0; i < n; i++) {
                    speed += (stiffness * (goal - at) - damping * speed) * h;
                    at += speed * h;
                }
            }
            return at - body;
        }
    }

    /** 每只实体只记上次状态与这次受击的方向，不持有世界、实体或骨骼。 */
    private static final class Motion {
        private MercyState previous;
        private boolean dying;
        private long lastFrame;
        private long bracedAt = -1000L;
        private int hitEnd = Integer.MIN_VALUE;
        private float side;
        private float front;
        private float duration;

        private final Spring turn = new Spring(), bounce = new Spring(), nod = new Spring();
        private final Spring flapSwing = new Spring(), tailSwing = new Spring(), hipSwing = new Spring();
        private final Spring leftShoulder = new Spring(), rightShoulder = new Spring(), wrist = new Spring();
        private long swayMs;
        private float bodyYaw;
        private float turned;
        private boolean yawSeen;

        /**
         * 衣摆、肩饰、背包这些不在关键帧里的骨骼：跟着腰的俯仰、转身和步子的起落晃。
         * 站着时衣摆照重力垂着、被迈出去的腿顶开；倒地和处决里只留惯性
         */
        void sway(AnimationProcessor<?> p, AbstractKuva e, float partial, boolean lich, boolean upright,
                  Additive a, long now) {
            CoreGeoBone waist = p.getBone("waist");
            CoreGeoBone root = p.getBone("root");
            if (waist == null || root == null) return;
            float dt = (now - swayMs) / 1000F;
            swayMs = now;
            float facing = Mth.lerp(partial, e.yBodyRotO, e.yBodyRot);
            // 实体往右转时骨骼的 y 角是减小的
            if (yawSeen) turned -= Mth.wrapDegrees(facing - bodyYaw) * Mth.DEG_TO_RAD;
            bodyYaw = facing;
            yawSeen = true;
            float lean = waist.getRotX();
            float yaw = waist.getRotY() + root.getRotY() + turned;
            float swing = turn.step(yaw, 0F, dt, 260F, 13F);
            float drop = bounce.step(root.getPosY(), 0F, dt, 480F, 18F);
            if (!lich) {
                CoreGeoBone pack = p.getBone("backpack");
                float tip = nod.step(lean, 0F, dt, 400F, 18F);
                // 往外甩得开，往里有背挡着
                a.add(pack, X, Mth.clamp(0.5F * tip - 0.022F * drop, -0.14F, 0.05F));
                a.add(pack, Z, Mth.clamp(0.2F * swing, -0.08F, 0.08F));
                return;
            }
            float hang = upright ? -0.6F * lean : 0F;
            float ahead = 0F, behind = 0F, right = 0F;
            if (upright) {
                ahead = Math.max(0F, Math.max(rotX(p, "LLeg"), rotX(p, "RLeg")));
                behind = Math.min(0F, Math.min(rotX(p, "LLeg") + 0.5F * rotX(p, "LLegF"),
                        rotX(p, "RLeg") + 0.5F * rotX(p, "RLegF")));
                right = rotX(p, "RLeg");
            }
            CoreGeoBone flap = p.getBone("skirtF");
            a.add(flap, X, Mth.clamp(flapSwing.step(lean, hang + 0.5F * ahead, dt, 230F, 12F), -0.35F, 1.0F));
            a.add(flap, Z, Mth.clamp(-0.5F * swing, -0.3F, 0.3F));
            CoreGeoBone tail = p.getBone("skirtB");
            a.add(tail, X, Mth.clamp(tailSwing.step(lean, hang + 0.5F * behind, dt, 200F, 11F), -1.0F, 0.35F));
            a.add(tail, Z, Mth.clamp(0.5F * swing, -0.3F, 0.3F));
            a.add(p.getBone("tasset"), X,
                    Mth.clamp(hipSwing.step(lean + yaw, hang + 0.45F * right, dt, 230F, 12F), -0.6F, 0.7F));

            // 胳膊举过肩时肩饰往里让，免得上臂从罐子和面具里穿过去
            float tip = Mth.clamp(0.35F * nod.step(lean, 0F, dt, 480F, 22F), -0.12F, 0.12F);
            float hop = Mth.clamp(0.018F * drop, -0.06F, 0.06F);
            float left = leftShoulder.step(0F, upright ? raised(p, "LArm") : 0F, dt, 480F, 22F);
            float other = rightShoulder.step(0F, upright ? raised(p, "RArm") : 0F, dt, 480F, 22F);
            a.add(p.getBone("pauldronL"), Z, -left - hop);
            a.add(p.getBone("pauldronL"), X, tip);
            a.add(p.getBone("pauldronR"), Z, other + hop);
            a.add(p.getBone("pauldronR"), X, tip);

            CoreGeoBone head = p.getBone("Head");
            CoreGeoBone neck = p.getBone("neck");
            if (head != null && neck != null) {
                a.add(neck, X, 0.4F * head.getRotX());
                a.add(neck, Y, 0.4F * head.getRotY());
                a.add(neck, Z, 0.4F * head.getRotZ());
            }
            // 右手握着武器，刀是按前臂摆的，腕子不动
            float arm = rotX(p, "LArm") + rotX(p, "LArmF");
            a.add(p.getBone("LHand"), X, Mth.clamp(0.7F * wrist.step(arm, 0F, dt, 576F, 24F), -0.45F, 0.45F));
        }

        private static float rotX(AnimationProcessor<?> p, String name) {
            CoreGeoBone b = p.getBone(name);
            return b == null ? 0F : b.getRotX();
        }

        private static float raised(AnimationProcessor<?> p, String name) {
            CoreGeoBone b = p.getBone(name);
            return b == null ? 0F : 0.3F * smooth((float) Math.hypot(b.getRotX(), b.getRotZ()) / 2.6F);
        }

        void prepare(KuvaBodyAnim anim, MercyState phase, boolean dead, boolean lich, long now, long elapsed) {
            if (previous == null || now < lastFrame || now - lastFrame > 250L) {
                // 第一次看到或刚从视野外回来，旧姿势已不代表当前动作。
                anim.cutPending = false;
                anim.fadeMs = 0;
                bracedAt = -1000L;
            } else if (phase != previous || dead != dying) {
                long ms = switch (phase) {
                    case DOWNED -> previous == MercyState.EXECUTING ? 155L : lich ? 110L : 86L;
                    // 仅从倒地循环的任意帧接到起手，迟到的包不再混入上一段。
                    case EXECUTING -> Math.max(0L, 75L - Math.max(0L, elapsed));
                    // 站着自然消散时，离场片段可能从跪地起手。
                    case LEAVING -> previous == MercyState.NONE ? 380L : previous == MercyState.DOWNED ? 72L : 0L;
                    case RISING -> 0L;
                    case NONE -> dead ? 84L : 115L;
                };
                // 还没收回的挥臂可能与倒地首帧相差近半圈，保留出手层原来的退场时间。
                if (previous == MercyState.NONE && (phase == MercyState.DOWNED || dead)) {
                    long remaining = anim.fadeMs - Math.max(0L, now - anim.fadeStartMs);
                    ms = Math.max(ms, anim.cutPending ? anim.cutFadeMs : remaining);
                }
                anim.fadeMs = 0;
                anim.cutPending = ms > 0;
                anim.cutFadeMs = ms;
                bracedAt = -1000L;
            } else if (phase != MercyState.NONE || dead) {
                // 主控制器已接管，不能再让出手层的停止事件盖上去。
                anim.cutPending = false;
                if (phase == MercyState.EXECUTING && elapsed >= 75L) anim.fadeMs = 0;
            }
            previous = phase;
            dying = dead;
            lastFrame = now;
        }

        void flinch(AnimationProcessor<?> p, AbstractKuva e, boolean lich, float partial, Additive a, long now) {
            // 三套出手里左右臂都可能主攻。交锋时锁住腰和双臂，第三 tick 之后才逐渐松开。
            if (e.isStrikeReady() || (e.swinging && e.swingTime <= 3)) bracedAt = now;
            if (e.hurtTime <= 0 || e.hurtDuration <= 0) return;
            int end = e.tickCount + e.hurtTime;
            if (end != hitEnd) {
                hitEnd = end;
                direction(e);
                duration = switch (KuvaAppearance.of(e)) {
                    case BASTION -> 9.4F;
                    case MATRON -> 8.9F;
                    case HEAVY -> 8.6F;
                    case COMMANDER -> 8.1F;
                    case TROOPER -> 7.6F;
                    case HUNTRESS -> 7.2F;
                    case PRISONER -> 7.0F;
                    case RAIDER -> 6.7F;
                    case SCORPION -> 6.1F;
                };
            }
            float t = (e.hurtDuration - e.hurtTime + partial) / Math.min(duration, e.hurtDuration);
            if (t <= 0 || t >= 1) return;
            float move = smooth((now - bracedAt) / 145F);
            float weight = 7.6F / duration;
            float torso = impulse(t, 0) * weight * move;
            float head = impulse(t, 0.05F) * weight * (0.68F + 0.32F * move);
            CoreGeoBone waist = p.getBone("waist");
            CoreGeoBone neck = p.getBone("Head");
            a.add(waist, X, 0.14F * torso * front);
            a.add(waist, Y, 0.15F * torso * side);
            a.add(waist, Z, 0.068F * torso * side);
            a.add(neck, X, 0.16F * head * front);
            a.add(neck, Z, 0.14F * head * side);
            // 普通兵两手托着同一件装备，主要靠上身带动。
            float loose = weight * move * (p.getBone("fieldKit") == null ? 1F : 0.23F);
            float shoulder = impulse(t, 0.13F) * loose;
            float wrist = impulse(t, 0.24F) * loose;
            a.add(p.getBone("LArm"), X, shoulder * (0.072F + 0.068F * side));
            a.add(p.getBone("RArm"), X, shoulder * (0.072F - 0.068F * side));
            a.add(p.getBone(lich ? "LArmF" : "LH"), X, -0.128F * wrist);
            a.add(p.getBone(lich ? "RArmF" : "RH"), X, -0.12F * wrist);
            if (lich) a.add(p.getBone("banner"), X, 0.28F * impulse(t, 0.26F) * loose * front);
        }

        private void direction(AbstractKuva e) {
            front = 1F;
            side = ((hitEnd ^ e.getId()) & 2) == 0 ? 0.34F : -0.34F;
            var source = e.getLastDamageSource();
            Vec3 at = source == null ? null : source.getSourcePosition();
            if (at == null) return;
            double dx = at.x - e.getX(), dz = at.z - e.getZ();
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance < 0.01D) return;
            Vec3 facing = Vec3.directionFromRotation(0, e.yBodyRot);
            float lateral = (float) ((dx * facing.z - dz * facing.x) / distance);
            if (Math.abs(lateral) > 0.12F) side = lateral;
            front = (float) ((dx * facing.x + dz * facing.z) / distance);
        }
    }

    private static void react(AnimationProcessor<?> processor, AbstractKuva mob, boolean lich, Additive added) {
        KuvaAppearance look = KuvaAppearance.of(mob);
        int duration = switch (look) {
            case HEAVY, BASTION, MATRON -> 275;
            case RAIDER, SCORPION, HUNTRESS -> 182;
            default -> 225;
        };
        float neck = MercyClient.recoil(mob.getId(), 0, duration);
        float left = MercyClient.recoil(mob.getId(), 37, duration);
        if (neck == 0 && left == 0) return;
        float weight = 225F / duration;
        float kick = Math.abs(neck) * weight;
        added.add(processor.getBone("Head"), ROT_X, kick * 0.105F);
        added.add(processor.getBone("Head"), ROT_Z, neck * 0.123F * weight);
        added.add(processor.getBone("waist"), ROT_Y, neck * 0.032F);
        // 肩、腕的反应依次落后于颈部，双手仍沿原定动作撑地或挣脱。
        added.add(processor.getBone("LArm"), ROT_Z, -Math.abs(left) * 0.072F);
        added.add(processor.getBone(lich ? "LArmF" : "LH"), ROT_X, left * 0.105F * weight);
        added.add(processor.getBone(lich ? "RArmF" : "RH"), ROT_Z, -left * 0.084F);
        if (lich) added.add(processor.getBone("banner"), ROT_X, left * 0.26F);
    }

    /** 同一骨骼可能先叠视线和冲击，再被切换插值改写。按相反顺序还原，避免暂停时逐帧累加。 */
    static final class Additive {
        private static final int MAX = LICH_BONES.length * 6 + 64;
        private final WeakHashMap<KuvaBodyAnim, Motion> motions = new WeakHashMap<>();
        private final CoreGeoBone[] bone = new CoreGeoBone[MAX];
        private final int[] axis = new int[MAX];
        private final float[] written = new float[MAX];
        private final float[] before = new float[MAX];
        private int n;

        void restore() {
            for (int i = n - 1; i >= 0; i--) {
                CoreGeoBone b = bone[i];
                if (value(b, axis[i]) == written[i]) {
                    set(b, axis[i], before[i]);
                }
                bone[i] = null;
            }
            n = 0;
        }

        void add(@Nullable CoreGeoBone b, int ax, float radians) {
            if (b != null && radians != 0F) {
                float old = value(b, ax);
                replace(b, ax, old, old + radians);
            }
        }

        private void replace(CoreGeoBone b, int ax, float old, float v) {
            if (old == v || n == MAX) return;
            bone[n] = b;
            axis[n] = ax;
            before[n] = old;
            written[n++] = v;
            set(b, ax, v);
        }

        private static float value(CoreGeoBone b, int ax) {
            return switch (ax) {
                case X -> b.getRotX();
                case Y -> b.getRotY();
                case Z -> b.getRotZ();
                case 3 -> b.getPosX();
                case 4 -> b.getPosY();
                default -> b.getPosZ();
            };
        }

        private static void set(CoreGeoBone b, int ax, float v) {
            switch (ax) {
                case X -> b.setRotX(v);
                case Y -> b.setRotY(v);
                case Z -> b.setRotZ(v);
                case 3 -> b.setPosX(v);
                case 4 -> b.setPosY(v);
                default -> b.setPosZ(v);
            }
        }
    }

    /** 只在切换时插值，同时留下这一帧的可见姿势，下一次中断从这里接起。 */
    private static void fade(AnimationProcessor<?> processor, KuvaBodyAnim anim, String[] bones,
                             Additive added, long now) {
        int n = bones.length * 6;
        if (anim.cutPending) {
            anim.cutPending = false;
            if (anim.lastPose != null && anim.lastPose.length == n && anim.cutFadeMs > 0L) {
                if (anim.fromPose == null || anim.fromPose.length != n) {
                    anim.fromPose = new float[n];
                }
                System.arraycopy(anim.lastPose, 0, anim.fromPose, 0, n);
                anim.fadeStartMs = now;
                anim.fadeMs = anim.cutFadeMs;
            }
        }
        float u = 1.0F;
        if (anim.fadeMs > 0L) {
            long dt = now - anim.fadeStartMs;
            if (dt >= 0L && dt < anim.fadeMs) {
                u = smooth((float) dt / anim.fadeMs);
            } else {
                anim.fadeMs = 0L;
            }
        }
        float[] from = anim.fromPose;
        float[] last = anim.lastPose;
        if (last == null || last.length != n) {
            last = new float[n];
            anim.lastPose = last;
        }
        for (int i = 0; i < bones.length; i++) {
            CoreGeoBone b = processor.getBone(bones[i]);
            if (b == null) continue;
            for (int ax = 0; ax < 6; ax++) {
                int index = i * 6 + ax;
                float v = Additive.value(b, ax);
                if (u < 1.0F && from != null) {
                    float origin = from[index];
                    float delta = v - origin;
                    if (ax < 3 && Math.abs(delta) > Math.PI) {
                        delta = Mth.wrapDegrees(delta * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                    }
                    float blended = origin + u * delta;
                    added.replace(b, ax, v, blended);
                    v = blended;
                }
                last[index] = v;
            }
        }
    }

    private static void look(AnimationProcessor<?> processor, AnimationState<?> state, boolean lich, Additive added) {
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        CoreGeoBone head = processor.getBone("Head");
        if (data == null || head == null) {
            return;
        }
        // GeckoLib 给的两个角度已经换成骨骼的符号，直接加：yaw 正 = 朝自己右边，pitch 正 = 低头
        float yaw = Mth.clamp(Mth.wrapDegrees(data.netHeadYaw()), -MAX_YAW, MAX_YAW);
        float pitch = Mth.clamp(data.headPitch(), -MAX_PITCH, MAX_PITCH);
        if (lich) {
            CoreGeoBone waist = processor.getBone("waist");
            if (waist != null) {
                float share = yaw * LICH_WAIST_SHARE;
                added.add(waist, Y, share * Mth.DEG_TO_RAD);
                yaw -= share;
            }
        }
        added.add(head, X, pitch * Mth.DEG_TO_RAD);
        added.add(head, Y, yaw * Mth.DEG_TO_RAD);
    }
}
