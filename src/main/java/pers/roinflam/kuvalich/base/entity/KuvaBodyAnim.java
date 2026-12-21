package pers.roinflam.kuvalich.base.entity;

import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.mc112.geo.AnimationController;
import pers.roinflam.kuvalich.mc112.geo.AnimationState;
import pers.roinflam.kuvalich.mc112.geo.RawAnimation;
import software.bernie.geckolib3.core.PlayState;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 玄骸 / 奴仆的日常动画怎么挑：主控制器的走、跑、待机，和单独一层的起势 / 出手
 *
 * <p>动画文件由 {@code tools/anim/build_daily_anim.py} 生成，玄骸读 {@code kuva.animation.json}，奴仆读
 * {@code kuva_slave.animation.json}，片段名两边一样。</p>
 *
 * <p><b>起势 / 出手为什么单独一层</b>：主控制器只管走、跑、待机，腿一直是对的；出手那层（{@code attack} 控制器，排在最后）
 * 站着时连腿带根骨骼一起盖（蹲、跨步、重心往前送），边走边打时只盖上身（{@code _up} 片段），腿接着走。
 * 这层换片段、停下时都不靠 GeckoLib 的过渡（见下面的常量），由模型那边从上一帧画出来的姿势淡过去（{@code KuvaPoseLayer}），
 * 这里只记「切了一刀、淡多久」。</p>
 *
 * <p><b>时序</b>（服务端见 {@link KuvaMeleeGoal}）：同步数据「起势」置上 → 播 {@code ready_x}（站姿到蓄力姿势）再循环
 * {@code ready_x_hold}；挥臂包到 → 播 {@code attack_x}，出手帧和挥砍声、扫击弧对齐，伤害在那之后一帧结算。
 * 每次起势换一套出手，不和上一套重复。空手的玄骸、奴仆、幼体用通用的 a / b / c（出手帧 0.1333 s）；
 * 玄骸手里有武器时按武器的类别挑（{@link KuvaArms}，片段名 {@code ready_hammer_1} 这样），各类的出手帧不一样。</p>
 *
 * <p>两端都加载，不引用客户端类。状态全是客户端字段，每只实体一份；服务端也会建，但不用。</p>
 */
public final class KuvaBodyAnim {

    private enum Stage {
        NONE, READY, ATTACK
    }

    private static final String[] VARIANT = {"a", "b", "c"};
    private static final int FULL = 0, UPPER = 1;
    private static final int READY = 0, HOLD = 1, ATTACK = 2;

    private static final RawAnimation STAY = RawAnimation.begin().thenLoop("stay");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");

    /** [武器类别][站着 / 只管上身][起势 / 憋着 / 出手][套路] */
    private static final RawAnimation[][][][] CLIPS = new RawAnimation[KuvaArms.values().length][2][3][];

    static {
        for (KuvaArms arms : KuvaArms.values()) {
            for (int m = 0; m < 2; m++) {
                String suffix = m == FULL ? "" : "_up";
                RawAnimation[][] set = CLIPS[arms.ordinal()][m];
                for (int i = 0; i < 3; i++) {
                    set[i] = new RawAnimation[arms.variants];
                }
                for (int v = 0; v < arms.variants; v++) {
                    String k = arms.clip == null ? VARIANT[v] : arms.clip + "_" + (v + 1);
                    String hold = "ready_" + k + "_hold" + suffix;
                    set[READY][v] = RawAnimation.begin().thenPlay("ready_" + k + suffix).thenLoop(hold);
                    set[HOLD][v] = RawAnimation.begin().thenLoop(hold);
                    set[ATTACK][v] = RawAnimation.begin().thenPlay("attack_" + k + suffix);
                }
            }
        }
    }

    /** 走、跑、待机之间的过渡（tick）：玄骸沉，换得慢一点 */
    private static final int LICH_BLEND = 4;
    private static final int THRALL_BLEND = 3;
    /**
     * 蓄力片段摆到位要多久（毫秒）：到位了再挥臂只淡 {@value #WARM_FADE_MS} ms，没到位淡 {@value #COLD_FADE_MS} ms。
     * 玄骸的在 {@link KuvaArms#readyMs}，出手片段多久收回站姿在 {@link KuvaArms#attackMs}
     */
    private static final long THRALL_READY_MS = 380L;
    /** 出手片段在这一刻已经收回站姿，这层就此放手（毫秒，比最短的出手片段短一点） */
    private static final long THRALL_ATTACK_MS = 520L;
    /** 刀到了以后再过这么久（毫秒）：起势又亮了就直接接下一刀的蓄力；站着出手时开始挪步也在这时放手，腿交回走路 */
    private static final long AFTER_STRIKE_MS = 170L;
    /** 走 / 停至少保持这么久（毫秒）才换片段，免得速度在门槛上抖时来回切 */
    private static final long MOVE_DEBOUNCE_MS = 150L;

    // 走、跑片段是按这两个实际速度（格 / tick）算的步幅：闲逛 2.59 m/s、追击 5.29 m/s
    private static final float WALK_PACE = 0.1295F;
    private static final float RUN_PACE = 0.2643F;
    /** 快过上限换跑、慢过下限换回走：两个门槛之间走片段最快、跑片段最慢都还接得上 */
    private static final float RUN_ABOVE = 0.185F;
    private static final float WALK_BELOW = 0.15F;
    private static final float MIN_RATE = 0.6F;
    private static final float MAX_RATE = 1.3F;

    // 这层换片段一律不用 GeckoLib 的过渡：它拿来起插的姿势是本帧主控制器刚写的（走路 / 待机），不是画面上这层的姿势，
    // 起势接出手、出手接下一次起势都会先闪回站姿。改成每次换片段记一刀「切」，模型那边从上一帧画出来的姿势淡过去（毫秒）
    private static final long LICH_ENTER_FADE_MS = 120L;
    private static final long THRALL_ENTER_FADE_MS = 80L;
    private static final long WARM_FADE_MS = 40L;
    private static final long COLD_FADE_MS = 80L;
    private static final long SWITCH_FADE_MS = 150L;
    private static final long LICH_EXIT_FADE_MS = 200L;
    private static final long THRALL_EXIT_FADE_MS = 150L;

    private final AbstractKuva entity;
    private final boolean lich;

    private Stage stage = Stage.NONE;
    private long stageMs;
    private KuvaArms arms = KuvaArms.BARE;
    private int variant = -1;
    private boolean full;
    private int seenSwing;
    private boolean moving;
    private long movingChangedMs;
    private boolean layerActive;
    private boolean running;
    private long gaitChangedMs;
    private float pace;
    private int paceTick = -1;
    private float rate = 1.0F;

    /** 这层换了片段或停下（模型那边下一帧从上一帧画出来的姿势淡过去，然后清掉） */
    public boolean cutPending;
    /** 这一刀淡多久（毫秒） */
    public long cutFadeMs;
    /** 模型那边用：上一帧画出来的姿势、正在淡出的起点姿势（每根骨骼 6 个数：旋转 xyz、位移 xyz）和淡出开始的时刻 */
    public float[] lastPose;
    public float[] fromPose;
    public long fadeStartMs;
    public long fadeMs;

    KuvaBodyAnim(AbstractKuva entity) {
        this.entity = entity;
        this.lich = entity instanceof KuvaMasterEntity;
    }

    PlayState locomotion(AnimationState<?> state) {
        state.getController().transitionLength(this.lich ? LICH_BLEND : THRALL_BLEND);
        if (!state.isMoving()) {
            this.rate = 1.0F;
            return state.setAndContinue(STAY);
        }
        float v = pace();
        long now = AbstractKuva.CLIENT_CLOCK.getAsLong();
        boolean run = this.running ? v > WALK_BELOW : v > RUN_ABOVE;
        if (run != this.running && now - this.gaitChangedMs >= MOVE_DEBOUNCE_MS) {
            this.running = run;
            this.gaitChangedMs = now;
        }
        this.rate = Mth.clamp(v / (this.running ? RUN_PACE : WALK_PACE), MIN_RATE, MAX_RATE);
        return state.setAndContinue(this.running ? RUN : WALK);
    }

    /** 水平速度（格 / tick），每 tick 取一次、略微平滑：客户端的位置是分几步追过去的，单 tick 的位移会抖 */
    private float pace() {
        AbstractKuva e = this.entity;
        if (e.ticksExisted != this.paceTick) {
            float v = (float) Math.hypot(e.posX - e.prevPosX, e.posZ - e.prevPosZ);
            this.pace = this.paceTick < 0 || e.ticksExisted - this.paceTick > 5 ? v : this.pace + (v - this.pace) * 0.5F;
            this.paceTick = e.ticksExisted;
        }
        return this.pace;
    }

    /**
     * 主控制器。GeckoLib 把速度乘在「片段开头到现在」的总时长上，速度一变整段相位跟着跳；
     * 走、跑的速度每帧都在变，所以按帧累加。怜悯之击的片段仍走父类（它给的本来就是比值）
     */
    static final class Main extends AnimationController<AbstractKuva> {
        private double played;
        private double lastTick;
        private boolean stepping;

        Main(AbstractKuva entity, AnimationStateHandler<AbstractKuva> handler) {
            super(entity, "controller", 0, handler);
        }

        @Override
        protected double adjustTick(double tick) {
            if (this.shouldResetTick || this.animatable.mercyClip != null) {
                this.stepping = false;
                return super.adjustTick(tick);
            }
            if (!this.stepping) {
                this.stepping = true;
                this.played = Math.max(tick - this.tickOffset, 0);
            } else {
                this.played += Math.max(tick - this.lastTick, 0) * this.animatable.getBodyAnim().rate;
            }
            this.lastTick = tick;
            return this.played;
        }
    }

    /** 起势 / 出手这层 */
    PlayState attackLayer(AnimationState<?> state) {
        AnimationController<?> c = state.getController();
        c.transitionLength(0);
        AbstractKuva e = this.entity;
        if (e.getMercyState() != MercyState.NONE || e.getHealth() <= 0.0F) {
            this.stage = Stage.NONE;
            this.seenSwing = e.swingSeq;
            return stop();
        }
        long now = AbstractKuva.CLIENT_CLOCK.getAsLong();
        boolean movingNow = state.isMoving();
        if (movingNow != this.moving && now - this.movingChangedMs >= MOVE_DEBOUNCE_MS) {
            this.moving = movingNow;
            this.movingChangedMs = now;
        }

        if (e.swingSeq != this.seenSwing) {
            this.seenSwing = e.swingSeq;
            boolean warm = this.stage == Stage.READY
                    && now - this.stageMs >= (this.lich ? this.arms.readyMs : THRALL_READY_MS);
            if (this.stage != Stage.READY) {
                pickVariant();
                this.full = !this.moving;
            }
            this.stage = Stage.ATTACK;
            this.stageMs = now;
            c.forceAnimationReset();
            return play(state, clip(ATTACK), warm ? WARM_FADE_MS : COLD_FADE_MS);
        }

        boolean ready = e.isStrikeReady();
        boolean combo = false;
        if (this.stage == Stage.ATTACK) {
            long t = now - this.stageMs;
            boolean done = t >= (this.lich ? this.arms.attackMs : THRALL_ATTACK_MS)
                    || c.getAnimationState() == AnimationController.State.STOPPED;
            long after = this.arms.strikeMs() + AFTER_STRIKE_MS;
            if (this.full && this.moving && t >= after) {
                done = true;
            }
            combo = ready && t >= after;
            if (!done && !combo) {
                return play(state, null, 0L);
            }
            this.stage = Stage.NONE;
        }

        if (ready) {
            if (this.stage != Stage.READY) {
                this.stage = Stage.READY;
                this.stageMs = now;
                pickVariant();
                this.full = !this.moving;
                long fade = combo ? SWITCH_FADE_MS : this.lich ? LICH_ENTER_FADE_MS : THRALL_ENTER_FADE_MS;
                return play(state, clip(READY), fade);
            }
            // 憋着劲时开始走 / 停下：换成只管上身 / 连腿的循环，已经蓄好的姿势不重来
            if (this.full == this.moving) {
                this.full = !this.moving;
                return play(state, clip(HOLD), SWITCH_FADE_MS);
            }
            return play(state, null, 0L);
        }

        this.stage = Stage.NONE;
        return stop();
    }

    private PlayState play(AnimationState<?> state, RawAnimation anim, long fadeMs) {
        this.layerActive = true;
        if (anim == null) {
            return PlayState.CONTINUE;
        }
        cut(fadeMs);
        return state.setAndContinue(anim);
    }

    private PlayState stop() {
        if (this.layerActive) {
            this.layerActive = false;
            cut(this.lich ? LICH_EXIT_FADE_MS : THRALL_EXIT_FADE_MS);
        }
        return PlayState.STOP;
    }

    private void cut(long fadeMs) {
        this.cutPending = true;
        this.cutFadeMs = fadeMs;
    }

    private RawAnimation clip(int kind) {
        return CLIPS[this.arms.ordinal()][this.full ? FULL : UPPER][kind][this.variant];
    }

    private void pickVariant() {
        KuvaArms now = KuvaArms.of(this.entity);
        int n = now.variants;
        if (now != this.arms || this.variant < 0 || this.variant >= n) {
            this.variant = ThreadLocalRandom.current().nextInt(n);
        } else if (n > 1) {
            this.variant = (this.variant + 1 + ThreadLocalRandom.current().nextInt(n - 1)) % n;
        }
        this.arms = now;
    }
}
