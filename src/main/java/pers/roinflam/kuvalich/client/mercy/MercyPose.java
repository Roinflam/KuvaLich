package pers.roinflam.kuvalich.client.mercy;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.mc112.math.Quaternionf;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.mercy.MercyBeats;
import pers.roinflam.kuvalich.mercy.MercyCurve;
import pers.roinflam.kuvalich.mercy.MercyPlan;
import pers.roinflam.kuvalich.mercy.MercyVariant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 处决者的姿态：第三人称（自己按 F5、旁观者、运镜里）按关键帧覆盖人形模型各部件的角度，第一人称算两条胳膊的位置
 *
 * <p><b>每一刀的节奏</b>：蓄力（右肩往后拉、刀收到腰侧）→ 出刀（扭身送肩、上身前压、往前送一步）→ 刺中那一下的顿挫
 * → 拧刀 → 拔出来、顺势收回去蓄下一刀。左手全程抓 / 按住目标，出刀时往回拽，把它往刀上送。三刀一刀比一刀狠：
 * 第一刀短促，第二刀多上半步，第三刀整个人压上去（正面那套是举过头往下扎，背后那套是从身侧抡满再捅）。
 * 关键帧只管大动作，刺中的顿挫、拧刀时手上的抖、喘气是叠在上面算的（见 {@link #addLife}），
 * 所以停着的时候人也是活的。</p>
 *
 * <p><b>角度的约定</b>（表里都是度，语义值）：「扭」正值 = 右肩往前送、左肩往后带。原版挥砍刚开始时 {@code body.yRot}
 * 为正、右肩先往后拉（{@code rightArm.z = sin(body.yRot) × 5}，往后是 +z），所以模型里 {@code body.yRot = −扭}。
 * 「前倾」正值往前俯（和原版下蹲同号）；「蹲」0~1 在此之外再叠一层原版下蹲的偏移；「送」= 上身和胯往目标那边挪几个像素，
 * 落在后面的那条腿跟着斜过去、脚不动。手臂：「抬」= 从下垂往身前抬（90 水平前伸、180 举过头）；「偏」正值往身体中线偏、
 * 负值往外；「拧」= 绕手臂自己转（拧刀就是它）；「收」= 右肩往后收几个像素（胳膊不会弯，直刺的蓄力和拔刀
 * 靠整条胳膊往后缩、出刀时往前送）。「瞄」0~1：右臂往刀口那一点指的程度（刺中时 1，刀尖正对胸口 / 后背）；
 * 「抓」0~1：左手往抓握点指的程度（抓着时 1，身子怎么扭左手都还按在原处）。「够」= 两个点再往前挪几个像素
 * （目标被捅得退了半步，手跟过去）。「腿」正值往前摆。「点头」正值低头、「歪头」正值往右歪，叠在看向目标之上。</p>
 *
 * <p>抓握点、刀口按套路各一组，写在模型坐标里（像素，原点在脖子根，x 往左、y 往下、z 往后，和人形模型一样），
 * 是按目标倒地 / 被抓时的样子量的。头一律看向目标胸口。关键帧之间默认 {@code easeInOutSine}；出刀的帧用
 * {@code easeOutCubic}、从上一帧起 110 ms 内到位；拔刀用 {@code easeInQuad}（越拔越快）；抓上去那一下用 {@code easeOutBack}
 * 冲过一点再回来；切镜时直接摆好的帧不插值。手臂按「先定指向、再绕自己转」算成四元数，再拆回模型要的 ZYX 欧拉角。
 * 上面是旧写法。正面直刺已经换成新写法（{@link MercyCurve}）：帧间速度连续、出刀有预备、拔刀有过冲、各部位错峰起步、
 * 迈步单独一层、头有滞后、首尾和原版姿态混合；别的套路铺过来之前照旧，逐帧不变。</p>
 *
 * <p><b>整身轨道</b>：上面这些只动身上的部件，人钉在站位上，再怎么摆也是站桩。每一套另有一条整身轨道管整个人在哪、
 * 朝哪、翻到什么角度：「绕」= 绕目标转了多少度（0 是开始的站位，180 是目标身后）、「距」= 比站位离目标远多少格、
 * 「高」= 离地多少格、「转」= 在面向目标之上再转多少度、「翻」正值往前翻、「倾」往右倒。算出来是世界坐标，
 * 由 {@link MercyBodyRender} 在画玩家之前挪模型，所以每个客户端看到的都一样，和服务端把人放在哪无关。
 * 玄骸的几套人其实一直在站位上（切特写时轨道回到 0），结尾要和真实位置对上：判错被甩出去、蹬开空翻落地的地方都是
 * 服务端推到的位置；奴仆落到身后的两套本地玩家真的沿路线走（见 {@code MercyClient#roam}）。</p>
 *
 * <p>注在 {@code ModelBiped#setRotationAngles} 的末尾（见 {@code MixinHumanoidModelMercy}），玩家模型随后自己把袖子、
 * 裤腿、外套复制过去，皮肤外层跟着动；帽子层原版在 setRotationAngles 里已经复制过，这里改完头再复制一次。
 * 原版每帧不复位身子和头的 z、头的 zRot，这里挪过的模型记下来，下一个不在处决里的玩家用到它时先放回 0
 * （同一种皮肤的玩家共用一个模型）。</p>
 */
public final class MercyPose {

    // 一行关键帧里各值的下标
    private static final int TWIST = 0, LEAN = 1, SQUAT = 2, SHIFT = 3,
            R_RAISE = 4, R_YAW = 5, R_ROLL = 6, R_AIM = 7,
            L_RAISE = 8, L_YAW = 9, L_ROLL = 10, L_GRIP = 11, REACH = 12,
            R_LEG = 13, L_LEG = 14, NOD = 15, TILT = 16, R_PULL = 17, N = 18;
    // 第一人称一行：拳头位置（视角空间：x 右、y 上、z 朝前，格）、刃尖额外下俯、绕前臂拧
    private static final int FX = 0, FY = 1, FZ = 2, FPITCH = 3, FROLL = 4, FN = 5;
    // 整身一行：绕、距、高、转、翻、倾、藏（大于 0.5 时整个人不画）
    private static final int B_ANG = 0, B_DIST = 1, B_UP = 2, B_YAW = 3, B_FLIP = 4, B_ROLL = 5, B_HIDE = 6, BN = 7;
    /** 整身偏移在开头和结尾怎么和真实位置接上：这么多毫秒内渐变 */
    private static final int BODY_BLEND_MS = 200;

    private static final int SINE = MercyCurve.SINE, OUT = MercyCurve.OUT, SNAP = MercyCurve.SNAP, IN = MercyCurve.IN;
    // 新写法（正面直刺）才用的几种，见 MercyCurve
    private static final int CURVE = MercyCurve.CURVE, ANTIC = MercyCurve.ANTIC, OVER = MercyCurve.OVER,
            DECEL = MercyCurve.DECEL;
    private static final int OUT_MS = MercyCurve.OUT_MS;
    /**
     * 新写法各通道的起步延迟（毫秒，负的是提前）：胯和扭身比手臂早 45、躯干早 25、头早 75，手腕的拧晚 25。
     * 以手臂为 0，刀落下去的那一刻还是关键帧写的时刻；腿另由迈步那层管，也按 0
     */
    private static final int[] STAGGER = new int[N];

    static {
        STAGGER[TWIST] = -45;
        STAGGER[SQUAT] = -45;
        STAGGER[SHIFT] = -45;
        STAGGER[LEAN] = -25;
        STAGGER[R_ROLL] = 25;
        STAGGER[L_ROLL] = 25;
        STAGGER[NOD] = -75;
        STAGGER[TILT] = -75;
    }

    /** 新写法交还前这么久把姿态的权重淡到 0，和原版的站立 / 走路姿态混；开头同理从原版淡入 */
    private static final int BLEND_OUT_MS = 250, BLEND_IN_MS = 150;
    /** 头看向目标的一阶滞后 */
    private static final double HEAD_LAG_MS = 80.0D;
    private static final float NA = Float.NaN;
    private static final float DEG = (float) Math.PI / 180.0F;
    private static final double RAD_TO_DEG = 180.0D / Math.PI;

    /** 第一人称画胳膊的那一遍：模型由原版的 renderHand 自己摆，这里不要再改 */
    static boolean firstPersonPass;
    /** 1.12.2：画一个玩家时它的主模型套没套上姿态，{@link MercyBodyRender} 拿来查注入有没有被绕开 */
    @Nullable
    static ModelBase expect;
    static boolean posed;
    /** 只试注入通不通，不摆姿态 */
    static boolean probing;
    static boolean probeHit;

    /** 一个关键帧：{@code start} 小于 0 时按默认（出刀帧 t − 110，其余从上一帧起） */
    private @Desugar record Key(int t, int start, int mode, float[] v) {
    }

    /** 抓握点和刀口（模型坐标，像素） */
    private @Desugar record Anchors(float gx, float gy, float gz, float sx, float sy, float sz, float leftPress) {
        private Anchors(float gx, float gy, float gz, float sx, float sy, float sz) {
            this(gx, gy, gz, sx, sy, sz, 0);
        }
    }

    /**
     * 每一拍留给臂甲的空间。由躯干回让、肩收、双手在甲面上的偏移组成，单位为玩家模型像素。
     * 只调玩家的姿态，整身轨道仍由双方共用的站位、转向和落地时刻驱动。
     */
    private @Desugar record Contact(float seat, float shoulder, float rightX, float rightY, float leftX, float leftY, float leftPress) {
        private Contact(float seat, float shoulder, float rightX, float rightY, float leftX, float leftY) {
            this(seat, shoulder, rightX, rightY, leftX, leftY, 0);
        }

        private static final Contact REST = new Contact(0, 0, 0, 0, 0, 0);
        private static final Contact FRONT = new Contact(-5, 4, -1.5F, 3, -1, 2);
        private static final Contact BACK = new Contact(-1, 3, -1, -1.5F, 2, 9, 1.45F);

        static Contact[] sequence(MercyVariant variant) {
            return switch (variant) {
                case LICH_A -> new Contact[]{FRONT, new Contact(-6, 4.5F, -3.5F, 0.8F, 2, 2),
                        new Contact(-4.5F, 4, 0, -1.5F, -2, 7)};
                case LICH_B -> new Contact[]{BACK, new Contact(0.5F, 2.5F, -1, -4, 4, 8, 1.2F),
                        new Contact(-1.5F, 2.3F, 0.5F, -2.5F, 2, 6)};
                case LICH_C -> new Contact[]{new Contact(-3.7F, 3.5F, -4, -2, 5, 1),
                        new Contact(-5, 4, -3, -1, 4, 3), new Contact(-6, 4, -1, 1, 3, 6)};
                case LICH_D -> new Contact[]{FRONT, new Contact(-5.5F, 4, -4.5F, 1, -1, 5),
                        new Contact(-3.5F, 3, -0.5F, -3, -1, 3)};
                case LICH_E -> new Contact[]{BACK, new Contact(-1.5F, 2.5F, -0.5F, -1.5F, -3, 10),
                        new Contact(0, 1, 0, 0, 0, 0)};
                case LICH_F -> new Contact[]{new Contact(-0.5F, 1, -5.5F, 0.5F, -4, -2),
                        new Contact(-1.5F, 0.5F, -1.5F, -4.5F, -4, -2), new Contact(1.6F, 3, -6, -1, 1, 0, 2.25F)};
                case LICH_G -> new Contact[]{REST, new Contact(-3.5F, 3.5F, 0.5F, -1.5F, 0, 0),
                        new Contact(-1, 5, 0.5F, -1.5F, -6, -2, 2.25F)};
                case LICH_H -> new Contact[]{new Contact(1, -0.5F, 1, -2.5F, 0, 0),
                        new Contact(-1.5F, 1.5F, 2, -12, 0, 0), new Contact(-3.5F, 4, -0.5F, -3.5F, 0, 0)};
                case THRALL_1 -> new Contact[]{new Contact(-4.5F, 4, 0.5F, 1, 0, -3)};
                case THRALL_2 -> new Contact[]{new Contact(-4, 3.5F, -1, 1.5F, -2, -4)};
                case THRALL_3 -> new Contact[]{new Contact(-4.5F, 2, 1, -0.5F, -1, 0)};
                case THRALL_4 -> new Contact[]{new Contact(-5.5F, 4, 2, 1, 3, -2)};
                case THRALL_5 -> new Contact[]{REST};
            };
        }

        // 肩比手先收，拔开时随瞄准权重退出。顶住的两条分支在挣开前仍保持接触。
        float mix(long dt, int until, float aim) {
            float approach = sineEase((dt + 155) / 125.0F);
            float release = sineEase((until - dt) / 125.0F);
            return approach * release * sineEase((aim - 0.68F) / 0.27F);
        }
    }

    /** 一场处决的整条姿态轨道（开始时按计划位拼好） */
    static final class Track {
        private final Key[] keys;
        private final Key[] fpRight;
        private final Key[] fpLeft;
        /** 整身轨道 */
        private final Key[] body;
        private final int[] stabs;
        /** 每一刀顿挫的轻重：出结果的那一刀重 */
        private final float[] weight;
        private final Anchors anchors;
        private final Contact[] contacts;
        /** 这一段时间里改用另一套抓握点和刀口（踏背下刺往脚下扎的那一刀）；没有为 null */
        private Anchors alt;
        private int altFrom, altTo;
        /** 过了 altTo 以后再换的一套（踏背下刺闪到正面以后照正面直刺）；没有为 null，回到 anchors */
        private Anchors tail;
        /** 判错那一刀被顶住、手越抖越厉害的时段；没有为 −1 */
        private final int strainFrom, strainTo;
        /** 过了这一刻不再覆盖（交还后让原版的走路摆臂接手） */
        private final int endT;
        /** 按新写法排的（现在十套都是）：曲线、错峰、迈步、头的滞后、和原版混合都只对它生效 */
        private boolean v2;
        private MercyCurve.Keys curve, bodyCurve;
        @Nullable
        private MercyCurve.Keys fpCurveR, fpCurveL;
        /** 迈步那层：叠在两条腿上的摆角；没有为 null */
        @Nullable
        private MercyCurve.Keys feet;
        /** 感化收尾里头看向目标的权重（走开时朝前、回头时转过去）；别的场次为 null，一直看着 */
        @Nullable
        private MercyCurve.Keys lookW;
        /** 这一场抖动的幅度和相位（按场次种子） */
        private float shakeAmp = 1.0F, phaseA, phaseB;
        private long headT = Long.MIN_VALUE;
        private float headYaw, headPitch;

        private Track(Key[] keys, Key[] fpRight, Key[] fpLeft, Key[] body, int[] stabs, float[] weight, Anchors anchors,
                      int strainFrom, int strainTo, MercyVariant variant) {
            this.keys = keys;
            this.fpRight = fpRight;
            this.fpLeft = fpLeft;
            this.body = body;
            this.stabs = stabs;
            this.weight = weight;
            this.anchors = anchors;
            this.contacts = Contact.sequence(variant);
            this.strainFrom = strainFrom;
            this.strainTo = strainTo;
            this.endT = Math.max(keys[keys.length - 1].t, fpRight[fpRight.length - 1].t);
        }

        private Anchors anchorsAt(long t) {
            if (alt != null && t >= altFrom) {
                return t < altTo ? alt : tail != null ? tail : anchors;
            }
            return anchors;
        }
    }

    private MercyPose() {
    }

    // ==================== 关键帧的写法 ====================

    /** 一行姿态，没写的通道沿用上一行 */
    private static final class Row {
        private final float[] v = new float[N];

        private Row() {
            Arrays.fill(v, NA);
        }

        Row tw(float twist) {
            v[TWIST] = twist;
            return this;
        }

        Row ln(float lean) {
            v[LEAN] = lean;
            return this;
        }

        Row sq(float squat) {
            v[SQUAT] = squat;
            return this;
        }

        Row sh(float shift) {
            v[SHIFT] = shift;
            return this;
        }

        /** 右臂：抬、偏、拧 */
        Row r(float raise, float yaw, float roll) {
            v[R_RAISE] = raise;
            v[R_YAW] = yaw;
            v[R_ROLL] = roll;
            return this;
        }

        Row aim(float aim) {
            v[R_AIM] = aim;
            return this;
        }

        Row pull(float pull) {
            v[R_PULL] = pull;
            return this;
        }

        /** 左臂：抬、偏、拧 */
        Row l(float raise, float yaw, float roll) {
            v[L_RAISE] = raise;
            v[L_YAW] = yaw;
            v[L_ROLL] = roll;
            return this;
        }

        Row grip(float grip) {
            v[L_GRIP] = grip;
            return this;
        }

        Row reach(float reach) {
            v[REACH] = reach;
            return this;
        }

        Row legs(float right, float left) {
            v[R_LEG] = right;
            v[L_LEG] = left;
            return this;
        }

        Row hd(float nod, float tilt) {
            v[NOD] = nod;
            v[TILT] = tilt;
            return this;
        }
    }

    private static Row p() {
        return new Row();
    }

    /** 整身一行，没写的通道沿用上一行 */
    private static final class Move {
        private final float[] v = new float[BN];

        private Move() {
            Arrays.fill(v, NA);
        }

        Move ang(float deg) {
            v[B_ANG] = deg;
            return this;
        }

        Move dist(float blocks) {
            v[B_DIST] = blocks;
            return this;
        }

        Move up(float blocks) {
            v[B_UP] = blocks;
            return this;
        }

        Move yaw(float deg) {
            v[B_YAW] = deg;
            return this;
        }

        Move flip(float deg) {
            v[B_FLIP] = deg;
            return this;
        }

        Move roll(float deg) {
            v[B_ROLL] = deg;
            return this;
        }

        Move hide(boolean hidden) {
            v[B_HIDE] = hidden ? 1.0F : 0.0F;
            return this;
        }
    }

    private static Move m() {
        return new Move();
    }

    /** 站在站位上 */
    private static Move still() {
        return m().ang(0).dist(0).up(0).yaw(0).flip(0).roll(0).hide(false);
    }

    private static Key k(int t, int mode, Move move) {
        return new Key(t, -1, mode, move.v.clone());
    }

    private static Key k(int t, int start, int mode, Move move) {
        return new Key(t, start, mode, move.v.clone());
    }

    private static Key k(int t, int mode, Row row) {
        return new Key(t, -1, mode, row.v.clone());
    }

    private static Key k(int t, int start, int mode, Row row) {
        return new Key(t, start, mode, row.v.clone());
    }

    /** 同一行挪到另一个时刻 */
    private static Key at(Key key, int t, int mode) {
        return new Key(t, -1, mode, key.v.clone());
    }

    /** 第一人称一行 */
    private static Key f(int t, int mode, float x, float y, float z, float pitch, float roll) {
        return new Key(t, -1, mode, new float[]{x, y, z, pitch, roll});
    }

    /** 处决开始那一刻的站姿 */
    private static Row start() {
        return p().tw(0).ln(4).sq(0).sh(0).r(18, -35, 0).aim(0).pull(0).l(22, -30, 0).grip(0).reach(0)
                .legs(0, 0).hd(0, 0);
    }

    private static Row zero() {
        return p().tw(0).ln(0).sq(0).sh(0).r(0, 0, 0).aim(0).pull(0).l(0, 0, 0).grip(0).reach(0).legs(0, 0)
                .hd(0, 0);
    }

    /** 抓上去之前先往下一沉、收一下手（起手的预备） */
    private static Row gather() {
        return p().tw(-5).ln(9).sq(0.3F).sh(-0.5F).r(24, -35, 0).l(42, 10, 0).legs(-4, 6).hd(4, 0);
    }

    /** 收刀以后甩一下 */
    private static Row flick() {
        return p().tw(-16).ln(9).sq(0).sh(0.5F).r(22, -60, 30).aim(0).l(26, -10, 0).grip(0).legs(-10, 10).hd(2, 0);
    }

    /** 站定、刀还在手上，喘着气 */
    private static Row ready() {
        return p().tw(-4).ln(7).sq(0).sh(0).r(28, -32, 10).l(22, -15, 0).legs(-8, 8).hd(0, 0);
    }

    // ==================== 玄骸三套 ====================

    private static final Anchors ANCHOR_A = new Anchors(4, -2, -10, 0, 1, -13);
    private static final Anchors ANCHOR_B = new Anchors(2, -5, -11, 0, 4, -12);
    private static final Anchors ANCHOR_C = new Anchors(1, -1, -9, 0, -3, -9);
    /** 踏背下刺蹲在背上那一段：刀往脚下的后颈扎，左手揪住肩甲 */
    private static final Anchors ANCHOR_E = new Anchors(3, 8, -9, 0, 22, -9);
    /**
     * 折翼三段：左手一直攥着它的右手腕。第一刀从右肋后侧平着捅；拧到它脸贴地以后手腕压在低处、往下捅后腰；
     * 把它提起来以后手腕举到肩上，刀从腋下往上送
     */
    private static final Anchors ANCHOR_F1 = new Anchors(5, 2, -10, 0, 1, -13);
    private static final Anchors ANCHOR_F2 = new Anchors(6, 10, -9, 0, 12, -10);
    private static final Anchors ANCHOR_F3 = new Anchors(6, -5, -10, 0, -4, -13);
    /**
     * 断膝三方三段，刀口照候选量的入点：第一刀在右前下方的膝窝，第二刀平着在正前方偏右；第三刀被攥着手腕往右前方送，
     * 左手按在它攥过来的爪子上
     */
    private static final Anchors ANCHOR_G1 = new Anchors(4, 4, -12, -2, 6, -16);
    private static final Anchors ANCHOR_G2 = new Anchors(4, 2, -12, -3, 2, -15);
    private static final Anchors ANCHOR_G3 = new Anchors(-1, 8, -12, -6, 0, -15);
    /**
     * 三掠三刀，左手都不抓它：第一刀落在它左手边平着捅左肋；第二刀站在它背后，顺着折下去的后背往下扎；
     * 第三刀在它右前方，它直起身扑过来，刀往心口平着送、稍往上
     */
    private static final Anchors ANCHOR_H1 = new Anchors(5, 2, -10, 0, 2, -13);
    private static final Anchors ANCHOR_H2 = new Anchors(6, 10, -9, 0, 12, -11);
    private static final Anchors ANCHOR_H3 = new Anchors(5, -2, -10, 0, -3, -13);

    /** 蹲着落地、一只手撑开（翻滚和空翻的收势） */
    private static Row landed() {
        return p().tw(-6).ln(28).sq(1).sh(0).r(40, -38, 8).aim(0).pull(0).l(30, -30, 0).grip(0).legs(-24, 32).hd(4, 0);
    }

    /** 抱成一团 */
    private static Row tucked() {
        return p().tw(0).ln(36).sq(1).sh(0).r(72, -10, 0).aim(0).pull(0).l(72, -10, 0).grip(0).legs(72, 84).hd(10, 0);
    }

    /**
     * 正面直刺按新写法排：姿势和旧表差不多，节奏重排。第一刀快而狠，只蓄 90 ms；第二刀迈一步、拧得久；第三刀
     * 举过头蓄 280 ms 再扎。出刀先往回收一点再甩出去，拔刀越拔越快、顺势带过头再落回下一刀的蓄力位
     */
    private static List<Key> lichA2(MercyBeats.Lich b) {
        int s1 = b.stab(0), s2 = b.stab(1), s3 = b.stab(2);
        List<Key> t = new ArrayList<>(Compat.listOf(
                k(0, CURVE, start()),
                k(130, CURVE, gather()),
                k(310, OVER, p().tw(-10).ln(15).sq(0.1F).sh(1.5F).r(30, -30, 0).l(110, 20, 0).grip(1)
                        .legs(-16, 18).hd(0, 0)),
                k(420, CURVE, p().tw(-8).ln(11).sq(0.05F).sh(0.8F).r(36, -28, 0).hd(-2, 0)),
                k(s1 - 220, CURVE, p().tw(-24).ln(9).sq(0.15F).sh(-0.3F).r(80, -6, -15).aim(0.7F).pull(3.5F).hd(0, -3)),
                k(s1 - 90, CURVE, p().tw(-30).ln(7).sq(0.2F).sh(-0.6F).r(80, -8, -20).pull(4.5F).legs(-18, 20)),
                k(s1, ANTIC, p().tw(16).ln(17).sq(0.05F).sh(2.5F).r(85, 5, 0).aim(1).pull(-1.5F).legs(-20, 20).hd(3, 0)),
                k(s1 + 80, CURVE, p().tw(20).ln(19).sh(3).hd(5, 2)),
                k(s1 + 240, CURVE, p().tw(22).ln(18).sq(0.15F).r(NA, NA, 40).hd(4, 4)),
                k(s1 + 380, CURVE, p().tw(20).ln(17).sq(0.1F).r(NA, NA, 32)),
                k(s1 + 520, IN, p().tw(-16).ln(10).sq(0.1F).sh(0.6F).r(80, -8, -12).aim(0.6F).pull(3.4F).hd(0, -2)),
                k(s2 - 130, OVER, p().tw(-30).ln(7).sq(0.2F).sh(-0.3F).r(80, -10, -22).aim(0.7F).pull(4.5F)
                        .legs(-20, 22)),
                // 第二刀：迈步那层另算（见 feet），这里只管上身
                k(s2, ANTIC, p().tw(20).ln(21).sq(0.05F).sh(3.2F).r(88, 6, 0).aim(1).pull(-2).reach(2).legs(-22, 24)
                        .hd(4, 0)),
                k(s2 + 80, CURVE, p().tw(24).ln(23).sh(3.6F).hd(6, -2)),
                k(s2 + 240, CURVE, p().tw(26).ln(22).sq(0.15F).r(NA, NA, -40).hd(5, -4)),
                k(s2 + 400, CURVE, p().tw(28).ln(23).sq(0.2F).r(NA, NA, -48).hd(6, -5)),
                k(s2 + 500, CURVE, p().tw(25).ln(21).r(NA, NA, -36)),
                k(s2 + 580, IN, p().tw(-14).ln(8).sq(0.15F).sh(0.5F).r(100, -18, 0).aim(0.3F).pull(3).reach(4).hd(-2, 0)),
                // 第三刀：甩上头顶，顶在那儿再往后拧紧一点，猛扎下去。第二、三刀间隔改长以后甩上去和顶住分成两帧，
                // 不然一个 OVER 拖 400 多毫秒，甩的那一下就软了
                k(s3 - 420, OVER, p().tw(-28).ln(2).sq(0.25F).sh(-0.8F).r(148, -11, 0).aim(0).pull(1).hd(-5, 0)),
                k(s3 - 280, CURVE, p().tw(-33).ln(1).sq(0.32F).sh(-1.1F).r(155, -12, 0).aim(0).pull(1.6F).hd(-6, 0)),
                k(s3, ANTIC, p().tw(26).ln(30).sq(0.15F).sh(4).r(80, 8, 0).aim(1).pull(-1).reach(7).legs(-26, 28)
                        .hd(8, 0)),
                k(s3 + 90, CURVE, p().tw(30).ln(33).sq(0.3F).sh(4.5F).hd(10, 0))));
        t.add(k(s3 + 170, CURVE, p().tw(10).ln(22).sq(0.7F).sh(1).r(70, 6, 0).aim(0.3F).pull(0).l(60, 10, 0).grip(0)
                .legs(34, 58).hd(0, 0)));
        t.add(k(s3 + 260, OVER, p().tw(0).ln(-26).sq(0).sh(0).r(125, -18, 0).aim(0).l(125, -18, 0).legs(70, 78)
                .hd(-14, 0)));
        t.add(k(s3 + 520, CURVE, tucked()));
        t.add(k(s3 + 700, IN, landed()));
        // 落地往下一沉卸力
        t.add(k(s3 + 790, CURVE, landed().ln(32).hd(7, 0)));
        t.add(k(s3 + 980, OUT, flick()));
        t.add(k(s3 + 1250, CURVE, ready()));
        return t;
    }

    /** 第二刀的迈步：前腿（左）在刺入前 160 ms 抬、前 20 ms 落，后腿蹬一下；只叠在腿上 */
    private static List<Key> stepA2(int s2) {
        return Compat.listOf(
                k(0, CURVE, p().legs(0, 0)),
                k(s2 - 160, CURVE, p().legs(0, 0)),
                k(s2 - 90, CURVE, p().legs(-6, 18)),
                k(s2 - 20, IN, p().legs(0, 0)),
                k(s2 + 200, CURVE, p().legs(0, 0)));
    }

    /**
     * 背后锁颈按新写法排，节奏「长—短」：第一刀捅进后腰，拔出来以后整个人往后坐、左臂把它的脖子往上勒，憋住 400 来毫秒；
     * 第二刀扳着它的头捅，拧得短、拔得快，拔刀时松开脖子，原地拧身转一圈，转回来左手按住它的肩膀借势捅第三刀
     */
    private static List<Key> lichB2(MercyBeats.Lich b) {
        int s1 = b.stab(0), s2 = b.stab(1), s3 = b.stab(2);
        List<Key> t = new ArrayList<>(Compat.listOf(
                k(0, CURVE, start()),
                k(130, CURVE, gather()),
                k(310, OVER, p().tw(-8).ln(16).sq(0.1F).sh(1.5F).r(30, -30, 0).l(118, 15, 0).grip(1)
                        .legs(-14, 16).hd(2, 0)),
                k(420, CURVE, p().tw(-6).ln(12).sq(0.05F).sh(0.6F).hd(0, 0)),
                k(s1 - 220, CURVE, p().tw(-22).ln(11).sq(0.15F).sh(-0.3F).r(78, -10, -20).aim(0.6F).pull(3.5F).hd(0, 3)),
                k(s1 - 90, CURVE, p().tw(-28).ln(9).sq(0.2F).sh(-0.5F).r(78, -12, -25).pull(4.5F).legs(-16, 18)),
                k(s1, ANTIC, p().tw(14).ln(18).sq(0.05F).sh(2).r(82, 4, 0).aim(1).pull(-1.5F).legs(-18, 18).hd(4, 0)),
                k(s1 + 80, CURVE, p().tw(18).ln(20).sh(2.6F).hd(6, 0)),
                k(s1 + 240, CURVE, p().tw(20).ln(19).sq(0.15F).r(NA, NA, 40).hd(4, 3)),
                k(s1 + 380, CURVE, p().tw(18).ln(18).sq(0.1F).r(NA, NA, 32)),
                k(s1 + 520, IN, p().tw(-16).ln(10).sq(0.1F).sh(0.3F).r(76, -14, -12).aim(0.5F).pull(3.6F).hd(0, 0)),
                // 勒：往后一坐，左臂往上往回收，刀横在它腰后不动
                k(s1 + 640, OVER, p().tw(-10).ln(-4).sq(0.3F).sh(-1.3F).r(72, -18, -14).aim(0.4F).pull(3).l(128, 12, 0)
                        .reach(-3).legs(-20, 22).hd(-6, 0)),
                k(s1 + 820, CURVE, p().tw(-12).ln(-6).sq(0.34F).sh(-1.6F).l(131, 12, 0).reach(-3.6F).hd(-7, 2)),
                k(s2 - 240, CURVE, p().tw(-15).ln(-5).sq(0.34F).sh(-1.6F).r(76, -14, -22).aim(0.6F).pull(4).l(132, 12, 0)
                        .reach(-4).hd(-6, 3)),
                k(s2 - 110, CURVE, p().tw(-30).ln(4).sq(0.25F).sh(-0.6F).r(78, -14, -25).aim(0.7F).pull(4.6F).reach(-3)
                        .hd(-2, 0)),
                k(s2, ANTIC, p().tw(18).ln(20).sq(0.05F).sh(2.2F).r(86, 5, 0).aim(1).pull(-2).l(124, 14, 0).reach(-2)
                        .legs(-20, 22).hd(4, 0)),
                k(s2 + 80, CURVE, p().tw(22).ln(22).sh(2.8F).hd(6, -2)),
                k(s2 + 200, CURVE, p().tw(25).ln(21).sq(0.15F).r(NA, NA, -44).hd(5, -3)),
                k(s2 + 300, CURVE, p().tw(23).ln(20).r(NA, NA, -36)),
                // 拔刀同时松开脖子，刀顺着拔出来的方向甩到身侧，带着整个人转起来
                k(s2 + 380, IN, p().tw(-20).ln(8).sq(0.15F).sh(0.3F).r(60, -46, -10).aim(0).pull(2.5F).l(70, -10, 0)
                        .grip(0).reach(0).hd(0, 0)),
                k(s3 - 200, OVER, p().tw(-36).ln(9).sq(0.3F).sh(-0.6F).r(52, -64, -25).pull(1).l(46, -20, 0).hd(-2, 0)),
                k(s3 - 60, CURVE, p().tw(-38).ln(12).sq(0.3F).sh(-0.4F).r(50, -66, -28).l(100, 10, 0).grip(1).hd(0, 0)),
                k(s3, ANTIC, p().tw(28).ln(32).sq(0.1F).sh(4.5F).r(90, 8, 0).aim(1).pull(-1.5F).reach(5).l(112, 10, 0)
                        .legs(-26, 30).hd(8, 0)),
                k(s3 + 90, CURVE, p().tw(32).ln(33).sq(0.25F).sh(5).hd(10, 0))));
        // 它往前扑倒：松手，跟着往前压
        t.add(k(s3 + 280, CURVE, p().tw(20).ln(34).sq(0.35F).sh(5).r(60, 6, 0).aim(0).pull(0).l(60, 5, 0).grip(0)
                .legs(-24, 30).hd(14, 0)));
        t.add(k(s3 + 600, CURVE, p().tw(8).ln(16).sq(0.15F).sh(2).r(42, -10, 0).l(28, 0, 0).legs(-14, 14).hd(4, 0)));
        t.add(k(s3 + 900, OUT, flick()));
        t.add(k(s3 + 1250, CURVE, ready()));
        return t;
    }

    /** 背后锁颈的步子：转圈时右腿离地带一下，转回来左脚往前落一步踩实再扎第三刀；只叠在腿上 */
    private static List<Key> stepB2(int s2, int s3) {
        return Compat.listOf(
                k(0, CURVE, p().legs(0, 0)),
                k(s2 + 420, CURVE, p().legs(0, 0)),
                k(s2 + 560, CURVE, p().legs(-16, 6)),
                k(s3 - 240, CURVE, p().legs(0, 0)),
                k(s3 - 160, CURVE, p().legs(0, 0)),
                k(s3 - 90, CURVE, p().legs(-6, 20)),
                k(s3 - 20, IN, p().legs(0, 0)),
                k(s3 + 200, CURVE, p().legs(0, 0)));
    }

    /**
     * 贴身上挑按新写法排，节奏「连珠」：三刀间隔都贴着下限。每刀蹲低、刀尖朝上蓄 90 ms，整个人往上弹着挑进去，拧两下，
     * 拔刀顺势落回低位接着蓄下一刀；第三刀前压到最低憋一下，整个人顶起来，借着它往上一窜蹬开后空翻
     */
    private static List<Key> lichC2(MercyBeats.Lich b) {
        int s1 = b.stab(0), s2 = b.stab(1), s3 = b.stab(2);
        List<Key> t = new ArrayList<>(Compat.listOf(
                k(0, CURVE, start()),
                k(130, CURVE, p().tw(-4).ln(14).sq(0.5F).sh(-0.3F).r(22, -35, 0).l(40, 10, 0).legs(-8, 10).hd(2, 0)),
                // 冲进怀里，左掌根顶住胸口
                k(310, OVER, p().tw(-6).ln(27).sq(1).sh(2.4F).r(14, -30, 0).l(98, 15, 0).grip(1).legs(-18, 18).hd(-4, 0)),
                k(420, CURVE, p().ln(26).sh(1.8F).l(95, 15, 0).hd(-5, 0)),
                k(s1 - 200, CURVE, p().tw(-16).ln(30).sq(1).sh(1.2F).r(10, -34, -14).pull(1).hd(-6, 0)),
                k(s1 - 90, CURVE, p().tw(-22).ln(33).sq(1).sh(0.8F).r(2, -40, -22).pull(1.6F).legs(-20, 20).hd(-7, 0)),
                k(s1, ANTIC, p().tw(12).ln(14).sq(0.55F).sh(3).r(140, 6, 0).aim(1).pull(-1).legs(-20, 22).hd(-10, 0)),
                k(s1 + 80, CURVE, p().tw(15).ln(11).sq(0.45F).sh(3.5F).hd(-13, 0)),
                k(s1 + 200, CURVE, p().tw(16).ln(12).sq(0.5F).r(NA, NA, 40).hd(-11, 3)),
                k(s1 + 300, CURVE, p().tw(15).ln(13).sq(0.55F).r(NA, NA, 32)),
                // 拔出来顺势落回去，刀尖还朝上
                k(s1 + 380, IN, p().tw(-14).ln(27).sq(0.95F).sh(1.6F).r(14, -32, -10).aim(0).pull(0.8F).hd(-6, 0)),
                k(s2 - 200, CURVE, p().tw(-18).ln(31).sq(1).sh(1.2F).r(6, -36, -16).pull(1.2F)),
                k(s2 - 90, CURVE, p().tw(-24).ln(34).sq(1).sh(0.8F).r(0, -40, -22).pull(1.8F).hd(-7, 0)),
                k(s2, ANTIC, p().tw(16).ln(10).sq(0.45F).sh(3.6F).r(146, 6, 0).aim(1).pull(-1.2F).reach(1).legs(-22, 24)
                        .hd(-12, 0)),
                k(s2 + 80, CURVE, p().tw(19).ln(7).sq(0.4F).sh(4).hd(-15, 0)),
                k(s2 + 200, CURVE, p().tw(20).ln(9).sq(0.45F).r(NA, NA, -40).hd(-13, -3)),
                k(s2 + 300, CURVE, p().tw(19).ln(10).sq(0.5F).r(NA, NA, -34)),
                k(s2 + 380, IN, p().tw(-16).ln(29).sq(1).sh(1.4F).r(8, -34, -10).aim(0).pull(0.8F).reach(2).hd(-6, 0)),
                // 压到最低憋住，左手往下按着它的胸口借力
                k(s3 - 200, OVER, p().tw(-28).ln(37).sq(1).sh(0.4F).r(-8, -42, -24).pull(2.2F).l(84, 12, 0).hd(-9, 0)),
                k(s3 - 80, CURVE, p().tw(-27).ln(36).sq(1).sh(0.5F).r(-6, -41, -22).pull(2.4F).l(86, 12, 0).hd(-8, 0)),
                k(s3, ANTIC, p().tw(20).ln(2).sq(0.15F).sh(4).r(155, 6, 0).aim(1).pull(-1.5F).reach(3).l(108, 15, 0)
                        .legs(-26, 30).hd(-16, 0)),
                k(s3 + 90, CURVE, p().tw(23).ln(-3).sq(0).sh(4.6F).hd(-19, 0))));
        t.add(k(s3 + 170, CURVE, p().tw(10).ln(22).sq(0.7F).sh(1).r(70, 6, 0).aim(0.3F).pull(0).l(60, 10, 0).grip(0)
                .reach(0).legs(34, 58).hd(0, 0)));
        t.add(k(s3 + 260, OVER, p().tw(0).ln(-26).sq(0).sh(0).r(125, -18, 0).aim(0).l(125, -18, 0).legs(70, 78)
                .hd(-14, 0)));
        t.add(k(s3 + 520, CURVE, tucked()));
        t.add(k(s3 + 700, IN, landed()));
        t.add(k(s3 + 790, CURVE, landed().ln(32).hd(7, 0)));
        t.add(k(s3 + 980, OUT, flick()));
        t.add(k(s3 + 1250, CURVE, ready()));
        return t;
    }

    /** 贴身上挑、翻滚绕背的步子：第二、三刀各往前送一步（前腿刺入前 160 ms 抬、前 20 ms 落）；只叠在腿上 */
    private static List<Key> stepC2(int s2, int s3) {
        return Compat.listOf(
                k(0, CURVE, p().legs(0, 0)),
                k(s2 - 160, CURVE, p().legs(0, 0)),
                k(s2 - 90, CURVE, p().legs(-6, 18)),
                k(s2 - 20, IN, p().legs(0, 0)),
                k(s3 - 160, CURVE, p().legs(0, 0)),
                k(s3 - 90, CURVE, p().legs(-8, 22)),
                k(s3 - 20, IN, p().legs(0, 0)),
                k(s3 + 120, CURVE, p().legs(0, 0)));
    }

    /**
     * 翻滚绕背按新写法排，节奏「长—更长」：第一刀捅进去拧两下，拔出来把刀往外一甩，左手揪住它往回一拽，借势捅第二刀；
     * 第二刀拔刀往它左边一撕，压低一蹬，侧身扑出去贴着它翻滚半圈，单手撑地落在它身后，拧身起来左手按住它的肩捅第三刀
     */
    private static List<Key> lichD2(MercyBeats.Lich b) {
        int s1 = b.stab(0), s2 = b.stab(1), s3 = b.stab(2);
        List<Key> t = new ArrayList<>(Compat.listOf(
                k(0, CURVE, start()),
                k(130, CURVE, gather()),
                k(310, OVER, p().tw(-10).ln(15).sq(0.1F).sh(1.5F).r(30, -30, 0).l(110, 20, 0).grip(1)
                        .legs(-16, 18).hd(0, 0)),
                k(420, CURVE, p().tw(-8).ln(11).sq(0.05F).sh(0.8F).r(36, -28, 0).hd(-2, 0)),
                k(s1 - 220, CURVE, p().tw(-24).ln(9).sq(0.15F).sh(-0.3F).r(80, -6, -15).aim(0.7F).pull(3.5F).hd(0, -3)),
                k(s1 - 90, CURVE, p().tw(-30).ln(7).sq(0.2F).sh(-0.6F).r(80, -8, -20).pull(4.5F).legs(-18, 20)),
                k(s1, ANTIC, p().tw(16).ln(17).sq(0.05F).sh(2.5F).r(85, 5, 0).aim(1).pull(-1.5F).legs(-20, 20).hd(3, 0)),
                k(s1 + 80, CURVE, p().tw(20).ln(19).sh(3).hd(5, 2)),
                k(s1 + 240, CURVE, p().tw(22).ln(18).sq(0.15F).r(NA, NA, 40).hd(4, 4)),
                k(s1 + 380, CURVE, p().tw(21).ln(18).sq(0.15F).r(NA, NA, 46).hd(4, 5)),
                // 拔出来往外一甩：刀甩到身侧，左手松开
                k(s1 + 520, IN, p().tw(-20).ln(9).sq(0.1F).sh(0.2F).r(62, -40, -10).aim(0.2F).pull(2).l(70, 0, 0).grip(0)
                        .hd(0, -2)),
                k(s1 + 660, OVER, p().tw(-34).ln(5).sq(0.2F).sh(-0.4F).r(40, -80, 22).aim(0).pull(0.5F).l(52, -6, 0)
                        .legs(-12, 14).hd(-2, 0)),
                // 揪住它往回一拽，顺手把刀收回来对着它
                k(s1 + 820, OVER, p().tw(-14).ln(12).sq(0.15F).sh(0.4F).r(66, -30, -12).aim(0.5F).pull(3).l(116, 18, 0)
                        .grip(1).reach(-2).hd(0, -2)),
                k(s2 - 130, OVER, p().tw(-30).ln(7).sq(0.2F).sh(-0.4F).r(80, -10, -22).aim(0.7F).pull(4.6F).l(112, 18, 0)
                        .reach(-1).legs(-20, 22)),
                k(s2, ANTIC, p().tw(20).ln(21).sq(0.05F).sh(3.2F).r(88, 6, 0).aim(1).pull(-2).reach(2).legs(-22, 24)
                        .hd(4, 0)),
                k(s2 + 80, CURVE, p().tw(24).ln(23).sh(3.6F).hd(6, -2)),
                k(s2 + 200, CURVE, p().tw(26).ln(22).sq(0.15F).r(NA, NA, -44).hd(5, -4)),
                k(s2 + 300, CURVE, p().tw(24).ln(21).r(NA, NA, -36)),
                // 往外一撕：刀顺着拔出来的方向甩到身后，左手在它肩上一撑
                k(s2 + 380, IN, p().tw(-30).ln(14).sq(0.3F).sh(0.4F).r(58, -70, -10).aim(0).pull(1.5F).l(96, -10, 0)
                        .grip(0).reach(0).legs(-14, 18).hd(0, 0)),
                // 压低，两臂往后一收，蹬出去时整个人抻直往前扑
                k(s2 + 460, OVER, p().tw(-16).ln(32).sq(0.9F).sh(0.6F).r(30, -56, 0).pull(0).l(40, 4, 0).legs(-30, 40)
                        .hd(6, 0)),
                k(s2 + 540, CURVE, p().tw(-4).ln(36).sq(0.4F).sh(1.5F).r(110, -20, 0).l(110, 10, 0).legs(10, -24)
                        .hd(-8, 0)),
                k(s2 + 620, CURVE, tucked()),
                k(s2 + 860, CURVE, tucked()),
                // 落地：一只手撑地、往下一沉，滑一下
                k(s3 - 360, IN, landed()),
                k(s3 - 280, CURVE, landed().ln(34).hd(8, 0)),
                // 拧身起来，左手按住它的肩，刀往后拉满
                k(s3 - 170, OVER, p().tw(-34).ln(14).sq(0.4F).sh(-0.6F).r(78, -14, -24).aim(0.7F).pull(4.6F).l(108, 18, 0)
                        .grip(0.8F).legs(-18, 22).hd(0, 0)),
                k(s3 - 70, CURVE, p().tw(-37).ln(12).sq(0.45F).sh(-0.8F).r(78, -16, -26).aim(0.75F).pull(5).l(112, 18, 0)
                        .grip(1).hd(-1, 0)),
                k(s3, ANTIC, p().tw(26).ln(28).sq(0.1F).sh(4.2F).r(88, 8, 0).aim(1).pull(-1.5F).reach(4).l(112, 14, 0)
                        .legs(-26, 30).hd(7, 0)),
                k(s3 + 90, CURVE, p().tw(30).ln(31).sq(0.25F).sh(4.6F).hd(9, 0))));
        // 它往前扑倒：松手，跟着往前压
        t.add(k(s3 + 300, CURVE, p().tw(18).ln(30).sq(0.3F).sh(3.5F).r(60, 6, 0).aim(0).pull(0).l(54, 5, 0).grip(0)
                .reach(0).legs(-22, 28).hd(12, 0)));
        t.add(k(s3 + 620, CURVE, p().tw(8).ln(14).sq(0.15F).sh(1.5F).r(42, -10, 0).l(28, 0, 0).legs(-14, 14).hd(4, 0)));
        t.add(k(s3 + 900, OUT, flick()));
        t.add(k(s3 + 1250, CURVE, ready()));
        return t;
    }

    /**
     * 踏背下刺按新写法排，节奏「慢—慢」：从背后扣住它的肩捅进后腰，拔刀甩过头顶，往下一蹲、蹬地前空翻，落在它折下去的
     * 后背上蹲住，左手揪住肩甲，刀举过头往脚下的后颈扎第二刀；拔出来化作一道红光（这一段不画人），在它正面现身就是蓄满的
     * 一刀，捅进胸口，两脚蹬着它往后空翻
     */
    private static List<Key> lichE2(MercyBeats.Lich b) {
        int s1 = b.stab(0), s2 = b.stab(1), s3 = b.stab(2);
        List<Key> t = new ArrayList<>(Compat.listOf(
                k(0, CURVE, start()),
                k(130, CURVE, gather()),
                k(310, OVER, p().tw(-8).ln(16).sq(0.1F).sh(1.5F).r(30, -30, 0).l(118, 15, 0).grip(1)
                        .legs(-14, 16).hd(2, 0)),
                k(420, CURVE, p().tw(-6).ln(12).sq(0.05F).sh(0.6F).hd(0, 0)),
                k(s1 - 220, CURVE, p().tw(-22).ln(11).sq(0.15F).sh(-0.3F).r(78, -10, -20).aim(0.6F).pull(3.5F).hd(0, 3)),
                k(s1 - 90, CURVE, p().tw(-28).ln(9).sq(0.2F).sh(-0.5F).r(78, -12, -25).pull(4.5F).legs(-16, 18)),
                k(s1, ANTIC, p().tw(14).ln(18).sq(0.05F).sh(2).r(82, 4, 0).aim(1).pull(-1.5F).legs(-18, 18).hd(4, 0)),
                k(s1 + 80, CURVE, p().tw(18).ln(20).sh(2.6F).hd(6, 0)),
                k(s1 + 200, CURVE, p().tw(20).ln(19).sq(0.15F).r(NA, NA, 40).hd(4, 3)),
                k(s1 + 300, CURVE, p().tw(18).ln(18).sq(0.1F).r(NA, NA, 32)),
                // 拔刀顺势甩过头顶，松开肩
                k(s1 + 380, IN, p().tw(-10).ln(14).sq(0.3F).sh(0.2F).r(150, -14, 0).aim(0).pull(1).l(60, 10, 0).grip(0)
                        .reach(0).legs(-16, 20).hd(-4, 0)),
                // 往下一蹲，两臂往后收
                k(s1 + 460, OVER, p().tw(-6).ln(30).sq(1).sh(-0.4F).r(40, -50, 0).pull(0).l(30, -20, 0).legs(-34, 46)
                        .hd(8, 0)),
                // 蹬地：整个人抻直往上窜，两臂往上带
                k(s1 + 540, CURVE, p().tw(-2).ln(-8).sq(0).sh(1).r(165, -10, 0).l(150, 10, 0).legs(-30, 6).hd(-12, 0)),
                k(s1 + 640, CURVE, tucked()),
                k(s1 + 780, CURVE, tucked()),
                // 落在背上：膝盖一沉卸力，左手揪住肩甲
                k(s2 - 240, IN, p().tw(-10).ln(26).sq(1).sh(0.3F).r(70, -20, 0).aim(0).pull(0).l(80, 10, 0).grip(0.6F)
                        .legs(-28, 40).hd(6, 0)),
                k(s2 - 180, OVER, p().tw(-12).ln(32).sq(1).sh(0).r(110, -14, 0).l(92, 10, 0).grip(1).legs(-30, 44)
                        .hd(10, 0)),
                // 刀举过头，刀尖朝下对着后颈
                k(s2 - 70, CURVE, p().tw(-14).ln(16).sq(1).sh(0.6F).r(176, -8, 0).aim(0).pull(1.2F).l(92, 10, 0)
                        .hd(-8, 0)),
                k(s2, ANTIC, p().tw(14).ln(40).sq(1).sh(1.5F).r(96, 4, 0).aim(1).pull(-1.5F).hd(16, 0)),
                k(s2 + 80, CURVE, p().tw(16).ln(43).hd(18, 0)),
                k(s2 + 200, CURVE, p().tw(18).ln(42).r(NA, NA, 40).hd(16, 3)),
                k(s2 + 300, CURVE, p().tw(17).ln(41).r(NA, NA, 34)),
                // 拔出来、松开肩甲，刀甩到身侧，之后化光不画
                k(s2 + 380, IN, p().tw(-8).ln(18).sq(0.8F).sh(0.3F).r(150, -12, 0).aim(0).pull(1).l(70, 10, 0).grip(0)
                        .hd(-6, 0)),
                k(s2 + 460, CURVE, p().tw(-14).ln(24).sq(0.9F).r(60, -60, 0).pull(0.5F).l(50, -10, 0).hd(0, 0)),
                // 现身就是蓄满的架势
                k(b.appear, SNAP, p().tw(-30).ln(9).sq(0.25F).sh(-0.4F).r(80, -10, -20).aim(0.6F).pull(4.5F)
                        .l(60, 10, 0).grip(0).reach(0).legs(-16, 20).hd(0, -2)),
                k(s3 - 110, CURVE, p().tw(-34).ln(8).sq(0.3F).sh(-0.6F).r(80, -10, -24).aim(0.7F).pull(5)),
                k(s3, ANTIC, p().tw(26).ln(24).sq(0.05F).sh(3.8F).r(88, 6, 0).aim(1).pull(-2).reach(3).legs(-24, 26)
                        .hd(5, 0)),
                k(s3 + 90, CURVE, p().tw(30).ln(27).sh(4.2F).hd(7, 0))));
        // 蹬开它往后空翻
        t.add(k(s3 + 170, CURVE, p().tw(10).ln(22).sq(0.7F).sh(1).r(70, 6, 0).aim(0.3F).pull(0).l(60, 10, 0).grip(0)
                .reach(0).legs(34, 58).hd(0, 0)));
        t.add(k(s3 + 260, OVER, p().tw(0).ln(-26).sq(0).sh(0).r(125, -18, 0).aim(0).l(125, -18, 0).legs(70, 78)
                .hd(-14, 0)));
        t.add(k(s3 + 520, CURVE, tucked()));
        t.add(k(s3 + 700, IN, landed()));
        t.add(k(s3 + 790, CURVE, landed().ln(32).hd(7, 0)));
        t.add(k(s3 + 980, OUT, flick()));
        t.add(k(s3 + 1250, CURVE, ready()));
        return t;
    }

    /**
     * 折翼按新写法排：它跪着朝人挥右臂，左手扣住手腕，借这条胳膊把身子甩平，从它右手边外侧荡到右后方（整身轨道），
     * 落地就是第一刀的蓄。拔刀以后攥着手腕往上别、跟进两步压下去，它脸快贴地时往下一砸；刀举过头往下捅后腰。
     * 拔刀的同时沉下去，右脚踩上它的后腰窜起来，落到它右手边深蹲，起成低弓步，刀先进一半顿住，再一下送到底。
     * 扣着手腕的那只手到第三刀拔出来才松
     */
    private static List<Key> lichF2(MercyBeats.Lich b) {
        int s1 = b.stab(0), s2 = b.stab(1), s3 = b.stab(2);
        List<Key> t = new ArrayList<>(Compat.listOf(
                k(0, CURVE, start()),
                // 它挥臂过来：左手迎上去，往下一沉扣住手腕
                k(s1 - 850, CURVE, p().tw(-6).ln(6).l(60, 10, 0).hd(-4, 0)),
                k(s1 - 760, CURVE, gather()),
                k(s1 - 700, OVER, p().tw(-12).ln(12).sq(0.35F).sh(0.5F).r(30, -40, 0).l(118, 18, 0).grip(1)
                        .legs(-14, 22).hd(-6, 0)),
                k(s1 - 660, CURVE, p().tw(-8).ln(16).sq(0.45F).legs(-20, 28).hd(-4, 0)),
                // 荡起来：身子甩平，刀手收在肋侧，两腿一前一后拖着
                k(s1 - 560, CURVE, p().tw(4).ln(-4).sq(0).sh(0).r(50, -50, 20).l(150, 10, 0).grip(0.6F).legs(-10, -30)
                        .hd(-20, 0)),
                k(s1 - 410, CURVE, p().tw(10).ln(0).r(40, -60, 30).l(140, 6, 0).legs(14, -28).hd(-24, 0)),
                k(s1 - 290, CURVE, p().tw(-10).ln(14).sq(0.4F).r(50, -40, 10).l(110, 14, 0).grip(1).legs(-24, 34)
                        .hd(-6, 0)),
                // 落地往下一沉，起来就是蓄
                k(s1 - 240, IN, p().tw(-18).ln(24).sq(0.85F).sh(-0.3F).r(60, -30, -10).l(100, 16, 0).legs(-30, 36)
                        .hd(4, 0)),
                k(s1 - 170, CURVE, p().tw(-24).ln(16).sq(0.55F).sh(-0.5F).r(80, -6, -18).aim(0.7F).pull(4)
                        .legs(-28, 32).hd(0, -2)),
                k(s1 - 70, CURVE, p().tw(-30).ln(10).sq(0.45F).sh(-0.7F).r(80, -8, -22).aim(0.75F).pull(4.8F)
                        .hd(-1, -2)),
                k(s1, ANTIC, p().tw(18).ln(16).sq(0.4F).sh(2.5F).r(85, 5, 0).aim(1).pull(-1.5F).legs(-30, 32).hd(3, 0)),
                k(s1 + 80, CURVE, p().tw(21).ln(18).sh(3).hd(5, 2)),
                k(s1 + 190, CURVE, p().tw(22).ln(17).r(NA, NA, 30).hd(4, 3)),
                k(s1 + 260, IN, p().tw(-10).ln(12).sq(0.35F).sh(0.4F).r(70, -30, -10).aim(0.4F).pull(3.2F).hd(0, -2)),
                // 拧：攥着手腕往上别、跟进两步压上去，拧到底往下一砸
                k(s1 + 390, CURVE, p().tw(-18).ln(18).sq(0.3F).r(60, -45, 10).aim(0.2F).pull(2).l(96, 22, 0)
                        .legs(-16, 24).hd(4, 0)),
                k(s1 + 600, CURVE, p().tw(-14).ln(24).sq(0.35F).l(82, 26, 0).legs(-22, 14).hd(8, 0)),
                k(s1 + 820, OVER, p().tw(-20).ln(32).sq(0.55F).sh(1).r(56, -50, 14).l(52, 24, 0).legs(-26, 30)
                        .hd(12, 0)),
                k(s1 + 1100, CURVE, p().tw(-22).ln(30).sq(0.55F).l(48, 24, 0).hd(10, 0)),
                // 刀举过头，往下捅后腰
                k(s2 - 260, CURVE, p().tw(-16).ln(14).sq(0.5F).sh(-0.4F).r(150, -12, 0).aim(0).pull(1).hd(-2, 0)),
                k(s2 - 70, CURVE, p().tw(-20).ln(10).sq(0.52F).sh(-0.6F).r(162, -10, 0).pull(1.5F).hd(-4, 0)),
                k(s2, ANTIC, p().tw(12).ln(38).sq(0.6F).sh(1.5F).r(96, 4, 0).aim(1).pull(-1.5F).l(46, 24, 0).hd(14, 0)),
                k(s2 + 80, CURVE, p().tw(14).ln(41).hd(16, 0)),
                k(s2 + 200, CURVE, p().tw(15).ln(40).r(NA, NA, 34).hd(15, 2)),
                k(s2 + 240, IN, p().tw(-8).ln(20).sq(0.6F).sh(0.3F).r(165, -14, 0).aim(0).pull(1).hd(-6, 0)),
                // 踏背：沉下去、右脚踩上后腰、蹬直窜起来、空中收腿、落到它右手边深蹲
                k(s2 + 330, CURVE, p().tw(-6).ln(24).sq(0.9F).sh(-0.4F).r(70, -50, 0).pull(0).l(70, 20, 0)
                        .legs(-26, 38).hd(8, 0)),
                k(s2 + 440, CURVE, p().tw(0).ln(10).sq(0.3F).sh(0).r(110, -30, 0).l(100, 16, 0).legs(62, -10).hd(-8, 0)),
                k(s2 + 510, CURVE, p().tw(4).ln(-6).sq(0).r(130, -20, 0).l(150, 10, 0).legs(-10, 20).hd(-12, 0)),
                k(s2 + 640, CURVE, p().tw(0).ln(18).sq(0.6F).r(90, -30, 0).l(130, 12, 0).legs(56, 70).hd(4, 0)),
                k(s2 + 800, IN, p().tw(-10).ln(26).sq(1).sh(-0.3F).r(60, -30, 0).l(110, 18, 0).legs(-34, 40).hd(6, 0)),
                // 起成低弓步，把它的胳膊往上一提，刀收到肋侧
                k(s2 + 910, CURVE, p().tw(-30).ln(10).sq(0.5F).sh(-0.6F).r(78, -12, -24).aim(0.7F).pull(4.6F)
                        .l(150, 6, 0).legs(-30, 32).hd(0, -2)),
                k(s3 - 240, CURVE, p().tw(-33).ln(9).sq(0.5F).sh(-0.7F).r(78, -12, -26).aim(0.75F).pull(5).hd(-1, -2)),
                // 先进一半顿住，再一下送到底
                k(s3 - 140, ANTIC, p().tw(2).ln(12).sq(0.45F).sh(1.2F).r(84, 0, 0).aim(1).pull(1.5F).hd(2, 0)),
                k(s3 - 40, CURVE, p().tw(4).ln(13).sh(1.3F).pull(1.2F).hd(3, 0)),
                k(s3, OUT, p().tw(26).ln(22).sq(0.35F).sh(3.8F).r(88, 8, 0).aim(1).pull(-2).reach(3).legs(-30, 32)
                        .hd(6, 0)),
                k(s3 + 90, CURVE, p().tw(30).ln(24).sh(4.1F).hd(8, 0)),
                k(s3 + 250, CURVE, p().tw(29).ln(23).r(NA, NA, 30).hd(7, 3))));
        // 拔刀撒手，它往左前方扑倒；退一步站稳
        t.add(k(s3 + 290, IN, p().tw(-14).ln(8).sq(0.3F).sh(0).r(60, -36, -8).aim(0.2F).pull(2.5F).l(60, 10, 0).grip(0)
                .reach(0).hd(0, 0)));
        t.add(k(s3 + 470, CURVE, p().tw(-10).ln(6).sq(0.15F).legs(10, -10)));
        t.add(k(s3 + 700, OUT, flick()));
        t.add(k(s3 + 1000, CURVE, ready()));
        return t;
    }

    /**
     * 断膝三方按新写法排：它从跪着扑起来抡右手砸下来，处决者蹬地滑铲，从它右手边外侧擦过去（整身轨道），刹住转身就是
     * 低弓步，刀举过肩往下捅它往前迈的右腿膝窝。拔刀往下一沉、左手按住它后腰，团身从背上侧翻过去，单膝落在它左后方，
     * 起身平着捅后心。拔刀它扭身回扫，他扑出去前滚，从臂下钻到它右前方起身，刀手送出去被它攥住，两人僵住；
     * 左手压下它的爪子、抽刀收到肋侧、跟上半步，停一拍，先进一半顿住、再一下送到底
     */
    private static List<Key> lichG2(MercyBeats.Lich b) {
        int s1 = b.stab(0), s2 = b.stab(1), s3 = b.stab(2);
        List<Key> t = new ArrayList<>(Compat.listOf(
                k(0, CURVE, start()),
                k(s1 - 1100, CURVE, p().tw(-6).ln(12).sq(0.5F).sh(-0.5F).r(30, -30, 0).l(40, -20, 0).legs(-10, 14)
                        .hd(4, 0)),
                // 滑铲：整个人往后仰着贴地擦过去（仰角在整身轨道里），两腿在前，左手往后撑着
                k(s1 - 1030, OVER, p().tw(-10).ln(-6).sq(0.6F).sh(0).r(40, -30, 0).l(-20, -30, 0).legs(20, 60)
                        .hd(-6, 0)),
                k(s1 - 940, CURVE, p().tw(-12).ln(-4).sq(0.7F).r(45, -30, 0).l(-35, -25, 0).legs(30, 68).hd(-8, 0)),
                k(s1 - 740, CURVE, p().tw(-14).ln(0).sq(0.7F).r(42, -35, -10).l(-40, -20, 0).legs(24, 62).hd(-6, 0)),
                // 左脚蹭着地刹住、转身，右脚撤到后面落成低弓步
                k(s1 - 620, CURVE, p().tw(-10).ln(4).sq(0.75F).r(40, -34, -30).l(-20, -15, 0).legs(18, 56).hd(-4, 0)),
                k(s1 - 440, CURVE, p().tw(-8).ln(8).sq(0.8F).r(50, -30, -60).l(20, -6, 0).legs(-12, 48).hd(0, 0)),
                k(s1 - 290, IN, p().tw(-4).ln(10).sq(0.85F).sh(-0.3F).r(70, -20, -40).l(46, 6, 0).legs(-34, 40)
                        .hd(2, 0)),
                // 刀举过肩，往下扎膝窝
                k(s1 - 140, CURVE, p().tw(-22).ln(8).sq(0.85F).sh(-0.6F).r(150, -12, -10).aim(0).pull(3).l(68, 10, 0)
                        .hd(0, -2)),
                k(s1 - 70, CURVE, p().tw(-26).ln(6).sh(-0.8F).r(158, -10, -10).pull(3.5F).l(70, 10, 0).hd(-1, -2)),
                k(s1, ANTIC, p().tw(14).ln(22).sq(0.9F).sh(2.2F).r(60, 5, 0).aim(1).pull(-1.5F).l(40, -20, 0)
                        .legs(-34, 40).hd(10, 0)),
                k(s1 + 80, CURVE, p().tw(17).ln(24).sh(2.6F).hd(12, 0)),
                k(s1 + 190, CURVE, p().tw(18).ln(23).r(NA, NA, 30).hd(11, 3)),
                // 拔刀往下一沉，蹬地、左手按到它后腰上，团身侧翻（翻的那一圈在整身轨道里）
                k(s1 + 260, IN, p().tw(-10).ln(14).sq(0.8F).sh(0.4F).r(70, -30, -10).aim(0.3F).pull(3).l(60, 0, 0)
                        .hd(2, 0)),
                k(s1 + 340, CURVE, p().tw(-6).ln(22).sq(1).sh(-0.4F).r(50, -40, 0).aim(0).pull(1).l(80, 10, 0)
                        .legs(-20, 30).hd(6, 0)),
                k(s1 + 400, OVER, p().tw(0).ln(10).sq(0.3F).sh(0).r(40, -50, 10).pull(0).l(112, 6, 0).legs(-10, 20)
                        .hd(0, 0)),
                k(s1 + 470, CURVE, tucked().l(120, 0, 0)),
                k(s1 + 640, CURVE, tucked()),
                k(s1 + 820, CURVE, p().tw(-4).ln(24).sq(0.9F).r(50, -40, 0).l(40, -30, 0).legs(-30, 40).hd(4, 0)),
                // 单膝落地缓冲，起来就是第二刀的蓄
                k(s1 + 910, IN, landed()),
                k(s2 - 200, CURVE, landed().ln(20).sq(0.85F)),
                k(s2 - 140, CURVE, p().tw(-26).ln(14).sq(0.75F).sh(-0.6F).r(80, -8, -20).aim(0.7F).pull(4.6F)
                        .l(50, 10, 0).legs(-30, 36).hd(0, -2)),
                k(s2 - 70, CURVE, p().tw(-30).ln(12).sh(-0.8F).r(82, -8, -24).aim(0.75F).pull(5).hd(-1, -2)),
                k(s2, ANTIC, p().tw(18).ln(18).sq(0.7F).sh(2.6F).r(88, 5, 0).aim(1).pull(-1.6F).l(30, -20, 0)
                        .legs(-30, 36).hd(4, 0)),
                k(s2 + 80, CURVE, p().tw(21).ln(20).sh(3).hd(6, 1)),
                k(s2 + 180, CURVE, p().tw(22).ln(19).r(NA, NA, 32).hd(5, 3)),
                // 拔刀压低，两手往前一扑，团身前滚（滚的那一圈在整身轨道里），起身时刀手往前送
                k(s2 + 240, IN, p().tw(-12).ln(16).sq(0.6F).sh(0.3F).r(70, -30, -10).aim(0.3F).pull(2.5F).l(30, -10, 0)
                        .hd(2, 0)),
                k(s2 + 320, CURVE, p().tw(-4).ln(30).sq(0.95F).sh(-0.4F).r(50, -20, 0).aim(0).pull(0).l(50, -10, 0)
                        .legs(-26, 30).hd(8, 0)),
                k(s2 + 380, OVER, p().tw(0).ln(40).sq(0.2F).sh(0).r(150, -10, 0).l(150, -10, 0).legs(-30, -10)
                        .hd(-4, 0)),
                k(s2 + 440, CURVE, tucked()),
                k(s2 + 680, CURVE, tucked()),
                k(s2 + 760, IN, landed().tw(-10)),
                k(s2 + 870, CURVE, p().tw(-8).ln(10).sq(0.5F).sh(0.6F).r(88, -6, -10).aim(0.9F).pull(-0.5F)
                        .l(40, 10, 0).legs(-26, 34).hd(0, 0)),
                // 手腕被攥住，一顿，两人僵着
                k(s2 + 940, OVER, p().tw(-4).ln(8).sq(0.45F).sh(0.2F).r(92, -4, -10).pull(-1).l(46, 16, 0).hd(-2, 0)),
                k(s2 + 1180, CURVE, p().tw(-6).ln(10).sq(0.5F).sh(0.4F).r(90, -6, -12).pull(-0.6F).l(60, 24, 0)
                        .grip(0.6F).hd(0, 0)),
                // 左手压下它的爪子，抽刀收到肋侧，前脚、后脚各挪一小步跟上
                k(s2 + 1300, CURVE, p().tw(-14).ln(12).r(76, -10, -20).aim(0.6F).pull(3).l(70, 20, 0).grip(1)
                        .legs(-14, 40).hd(0, -2)),
                k(s2 + 1490, CURVE, p().tw(-18).ln(12).sq(0.55F).r(78, -12, -24).aim(0.7F).pull(4.2F).legs(-34, 28)),
                k(s2 + 1690, CURVE, p().tw(-22).ln(10).sh(-0.4F).r(78, -12, -26).aim(0.75F).pull(4.8F).legs(-30, 34)
                        .hd(-1, -2)),
                // 停一拍，先进一半顿住，再一下送到底
                k(s3 - 650, CURVE, p().tw(-24).sh(-0.6F).pull(5)),
                k(s3 - 200, CURVE, p().tw(-26).ln(9).sh(-0.7F).r(78, -12, -28).pull(5.2F).hd(-1, -3)),
                k(s3 - 140, ANTIC, p().tw(2).ln(12).sq(0.5F).sh(1.2F).r(84, 0, 0).aim(1).pull(1.5F).hd(2, 0)),
                k(s3 - 40, CURVE, p().tw(4).ln(13).sh(1.3F).pull(1.2F).hd(3, 0)),
                k(s3, OUT, p().tw(26).ln(20).sq(0.45F).sh(3.6F).r(88, 8, 0).aim(1).pull(-2).reach(2).legs(-30, 34)
                        .hd(6, 0)),
                k(s3 + 90, CURVE, p().tw(29).ln(22).sh(3.9F).hd(8, 0)),
                k(s3 + 210, CURVE, p().tw(28).ln(21).r(NA, NA, 30).hd(7, 3))));
        // 沿原路拔出来、撒手，它侧倒砸地；退一步站稳
        t.add(k(s3 + 290, IN, p().tw(-14).ln(8).sq(0.3F).sh(0).r(60, -36, -8).aim(0.2F).pull(2.5F).l(40, -10, 0).grip(0)
                .reach(0).hd(0, 0)));
        t.add(k(s3 + 470, CURVE, p().tw(-10).ln(6).sq(0.15F).legs(10, -10)));
        t.add(k(s3 + 770, OUT, flick()));
        t.add(k(s3 + 1040, CURVE, ready()));
        return t;
    }

    /**
     * 三掠按新写法排，换位都在整身轨道里（见 {@link #bodyH2}），这里只管身上：一掠蹬出去时刀手甩在身后、左手往前探，
     * 两腿一前一后拖着，落地深蹲就是第一刀的蓄；二掠右腿抬起来踩它后腰，蹬开后团身后空翻，落地弓步举刀往下扎后背；
     * 三掠腾空时两腿剪开、左手扬起，落地弓步，第三刀先进一半顿住、再一下送到底；拔刀后原地小跳转身背对它，甩刀
     */
    private static List<Key> lichH2(MercyBeats.Lich b) {
        int s1 = b.stab(0), s2 = b.stab(1), s3 = b.stab(2);
        List<Key> t = new ArrayList<>(Compat.listOf(
                k(0, CURVE, start()),
                // 压低、往下一沉，蹬出去
                k(s1 - 680, CURVE, p().tw(-10).ln(14).sq(0.5F).sh(-0.6F).r(-40, -14, -4).aim(0).pull(0).l(44, 10, 0)
                        .legs(-34, 40).hd(-10, 0)),
                k(s1 - 600, OVER, p().tw(0).ln(10).sq(0.2F).sh(0).r(-58, -10, -14).l(62, 10, 0).legs(-40, 52).hd(-14, 0)),
                // 贴地平飞：刀手甩在身后，左手往前探，左腿收在前面、右腿拖在后面，抬头盯着它
                k(s1 - 520, CURVE, p().tw(-4).ln(0).sq(0).r(-62, -10, -26).l(72, 8, 0).legs(-30, 70).hd(-34, 0)),
                k(s1 - 340, CURVE, p().tw(-2).r(-60, -36, -70).l(70, 2, 0).legs(-28, 74).hd(-34, 0)),
                k(s1 - 270, CURVE, p().tw(0).ln(6).sq(0.4F).r(-40, -52, -80).l(24, 0, 0).legs(-10, 60).hd(-12, 0)),
                // 左脚落地钉住、深蹲，起来就是蓄
                k(s1 - 220, IN, p().tw(-14).ln(16).sq(0.85F).sh(-0.3F).r(40, -50, -30).l(40, 4, 0).legs(-38, 50)
                        .hd(0, 0)),
                k(s1 - 140, CURVE, p().tw(-24).ln(10).sq(0.55F).sh(-0.6F).r(80, -8, -20).aim(0.7F).pull(4.6F)
                        .l(64, 6, 0).legs(-36, 44).hd(0, -2)),
                k(s1 - 70, CURVE, p().tw(-28).ln(8).sq(0.5F).sh(-0.7F).r(80, -8, -22).aim(0.75F).pull(5).hd(-1, -2)),
                k(s1, ANTIC, p().tw(18).ln(16).sq(0.45F).sh(2.5F).r(85, 5, 0).aim(1).pull(-1.5F).l(36, -10, 0)
                        .legs(-38, 48).hd(3, 0)),
                k(s1 + 80, CURVE, p().tw(21).ln(18).sh(3).hd(5, 2)),
                k(s1 + 170, CURVE, p().tw(22).ln(17).r(NA, NA, 30).hd(4, 3)),
                k(s1 + 210, IN, p().tw(-10).ln(6).sq(0.35F).sh(0.3F).r(60, -30, -10).aim(0.3F).pull(3).l(30, -30, 0)
                        .hd(0, -2)),
                // 停一拍
                k(s1 + 330, CURVE, p().tw(-6).ln(4).sq(0.3F).sh(0).r(30, -20, 10).aim(0).pull(0).l(48, 0, 0)
                        .legs(-30, 40).hd(0, 0)),
                // 二掠：沉下去、蹬地扑起来，右腿抬起来踩它后腰
                k(s2 - 760, CURVE, p().tw(-4).ln(12).sq(0.7F).r(10, -20, 20).l(52, 14, 0).legs(-30, 50).hd(-4, 0)),
                k(s2 - 690, OVER, p().tw(0).ln(0).sq(0.2F).r(-12, -20, 44).l(98, 28, 0).legs(16, 14).hd(-5, 0)),
                k(s2 - 610, CURVE, p().sq(0).r(-10, -20, 54).l(110, 30, 0).legs(88, -12).hd(-4, 0)),
                k(s2 - 550, IN, p().ln(-8).r(0, 6, 60).l(-24, 24, 0).legs(100, -14).hd(-2, 0)),
                // 蹬开，团身后空翻
                k(s2 - 500, CURVE, p().ln(0).r(18, 40, 66).l(-26, 14, 0).legs(76, 38).hd(14, 0)),
                k(s2 - 460, CURVE, p().ln(10).r(22, 56, 70).l(-34, 4, 0).legs(92, 94).hd(20, 0)),
                k(s2 - 360, CURVE, p().r(6, 8, 76).l(52, -6, 0).legs(94, 98).hd(20, 0)),
                k(s2 - 310, CURVE, p().ln(6).sq(0.3F).r(0, -8, 78).l(50, -8, 0).legs(22, 80).hd(6, 0)),
                // 落地弓步，刀举起来往下扎
                k(s2 - 260, IN, p().tw(-8).ln(14).sq(0.8F).sh(-0.3F).r(30, -10, 40).l(50, -10, 0).legs(-24, 58)
                        .hd(4, 0)),
                k(s2 - 140, CURVE, p().tw(-18).ln(8).sq(0.5F).sh(-0.5F).r(122, -10, 0).aim(0.5F).pull(2).l(36, -10, 0)
                        .legs(-38, 60).hd(4, 0)),
                k(s2 - 70, CURVE, p().tw(-20).ln(6).sq(0.52F).sh(-0.6F).r(132, -8, 0).pull(2.5F).hd(2, 0)),
                k(s2, ANTIC, p().tw(12).ln(30).sq(0.55F).sh(1.8F).r(96, 4, 0).aim(1).pull(-1.5F).hd(14, 0)),
                k(s2 + 80, CURVE, p().tw(14).ln(33).hd(16, 0)),
                k(s2 + 160, CURVE, p().tw(15).ln(32).r(NA, NA, 30).hd(15, 2)),
                k(s2 + 180, IN, p().tw(-8).ln(14).sq(0.5F).sh(0.3F).r(100, -14, 0).aim(0).pull(1).hd(-4, 0)),
                // 三掠：沉下去、一蹬腾空，侧躺着转一圈半，两腿剪开、左手扬起
                k(s2 + 230, CURVE, p().tw(-4).ln(16).sq(0.85F).sh(0).r(20, 30, 40).pull(0).l(10, -10, 0).legs(-35, 72)
                        .hd(-6, 0)),
                k(s2 + 290, OVER, p().tw(0).ln(0).sq(0.1F).r(4, 14, 24).l(40, -20, 0).legs(14, 48).hd(-10, 0)),
                k(s2 + 340, CURVE, p().sq(0).r(40, 20, 10).l(124, -44, 0).legs(40, 2).hd(-14, 0)),
                k(s2 + 390, CURVE, p().r(44, 60, 0).l(94, -50, 0).legs(40, -24).hd(-2, 0)),
                k(s2 + 490, CURVE, p().r(8, 10, -22).l(70, -40, 0).legs(40, -24).hd(0, 0)),
                k(s2 + 590, CURVE, p().r(-8, -16, -38).l(62, -18, 0).legs(10, 30).hd(0, 0)),
                k(s2 + 650, CURVE, p().ln(6).sq(0.3F).r(-10, -20, -50).l(60, 4, 0).legs(-18, 66).hd(0, 0)),
                // 落在它右前方，弓步，刀收到肋侧
                k(s3 - 350, IN, p().tw(-10).ln(14).sq(0.85F).sh(-0.3F).r(50, -40, -40).l(66, 8, 0).legs(-28, 56)
                        .hd(2, 0)),
                k(s3 - 280, CURVE, p().tw(-26).ln(10).sq(0.5F).sh(-0.6F).r(80, -10, -22).aim(0.7F).pull(4.6F)
                        .l(70, 10, 0).legs(-33, 48).hd(0, -2)),
                k(s3 - 220, CURVE, p().tw(-30).ln(9).sq(0.5F).sh(-0.7F).r(80, -12, -24).aim(0.75F).pull(5).hd(-1, -2)),
                // 先进一半顿住，再一下送到底
                k(s3 - 150, ANTIC, p().tw(2).ln(12).sq(0.45F).sh(1.2F).r(84, 0, 0).aim(1).pull(1.5F).hd(2, 0)),
                k(s3 - 80, CURVE, p().tw(4).ln(13).sh(1.3F).pull(1.2F).hd(3, 0)),
                k(s3, OUT, p().tw(26).ln(20).sq(0.4F).sh(3.8F).r(88, 8, 0).aim(1).pull(-2).reach(3).l(48, -12, 0)
                        .legs(-34, 50).hd(6, 0)),
                k(s3 + 90, CURVE, p().tw(29).ln(22).sh(4.1F).hd(8, 0)),
                k(s3 + 230, CURVE, p().tw(28).ln(21).r(NA, NA, 30).hd(7, 3))));
        // 拔刀，刀垂到身侧，小跳转身背对它，落地甩刀
        t.add(k(s3 + 270, IN, p().tw(-10).ln(6).sq(0.3F).sh(0).r(60, -40, -20).aim(0.2F).pull(2.5F).l(30, -24, 0)
                .reach(0).hd(0, 0)));
        t.add(k(s3 + 330, CURVE, p().tw(-4).ln(4).sq(0.5F).r(28, -40, -10).aim(0).pull(0).l(30, -12, 0).legs(-20, 40)
                .hd(-2, 0)));
        t.add(k(s3 + 420, CURVE, p().ln(0).sq(0).r(-14, -10, 0).l(30, -10, 0).legs(8, 38).hd(-2, 0)));
        t.add(k(s3 + 530, IN, p().ln(4).sq(0.4F).r(10, -20, 4).legs(-12, 14).hd(0, 0)));
        t.add(k(s3 + 670, OUT, flick()));
        t.add(k(s3 + 1000, CURVE, ready()));
        return t;
    }

    /**
     * 跪地特写这一段：刀刚扎进去、刃身还有一截露在外面。拿 {@link #plunged} 拍特写，拳头已经贴到（站得近的套路是埋进）
     * 目标身上，刀整根在它身体里，镜头里只剩刀柄和手。这里上身往后仰、肩往前送，胳膊抬平、稍往里收，拳头停在
     * 目标身前，刃身从拳头一路斜着扎进它腹部，从特写那一侧看得见。处决者站得越近（A 1.25、B 1.10、C 0.95 格），
     * 往后让得越多；左手按在它头盔上。这几行是对着特写机位摆的，改了要回特写里看刀还在不在画面里
     */
    private static Row closeup(MercyVariant v) {
        float give = -1.5F - (1.25F - v.standDist) * 14.0F;
        return p().tw(6).ln(5).sq(0.14F).sh(give).r(80, 12, -12).aim(0).pull(1.8F)
                .l(117, -5, 9).grip(0).reach(0).legs(-12, 17).hd(-7, -3);
    }

    /** 刀没入跪着的玄骸胸口、左手按在它头盔上（第三人称收尾），切镜时直接摆好 */
    private static Row plunged(MercyVariant v) {
        float give = -0.6F - (1.25F - v.standDist) * 14.0F;
        return p().tw(9).ln(11).sq(0.22F).sh(give).r(72, 8, 16).aim(0).pull(0.8F)
                .l(111, -2, 3).grip(0).reach(0).legs(-16, 22).hd(-3, -3);
    }

    // ==================== 奴仆五套 ====================

    private static final Anchors ANCHOR_T1 = new Anchors(4, 3, -10, 0, 6, -11);
    private static final Anchors ANCHOR_T2 = new Anchors(-2, 4, -9, 0, 7, -10);
    private static final Anchors ANCHOR_T3 = new Anchors(0, 10, -10, 0, 12, -11);

    /** 飞跃下刺翻到最高点时整身离地多高（格） */
    private static final float T5_APEX = 2.2F;
    /** 飞跃下刺头朝下那一刻，刀尖比整身位置低多少（格）：支点 0.85 格处翻过来，肩到了身位上方 0.4，再往下一条胳膊加一截刀 */
    private static final float T5_TIP_DROP = 0.6F;
    /** 奴仆几套出刀时往前送的距离（0.12~0.22 格，取中），缩锚点时算目标中心在哪用 */
    private static final float THRALL_LUNGE = 0.17F;

    /**
     * 目标比动作原本按的那只小（{@code scale} < 1）时的抓握点和刀口。目标是绕自己的脚底中心缩的，点也照着缩：
     * 高度按离地多高缩，前后按离目标中心多远缩（目标中心在处决者前方「站距 − 出刀前送」处），左右按离中轴多远缩。
     * 锚点是玩家模型坐标（像素，y 朝下、脚底是 24，往前是 −z），换算成格要乘玩家的 0.9375，两边一除就约掉了
     */
    private static Anchors scaled(Anchors a, MercyVariant v, float scale) {
        if (scale >= 0.999F) {
            return a;
        }
        float center = -(v.standDist - THRALL_LUNGE) * 16.0F / 0.9375F;
        return new Anchors(a.gx * scale, 24.0F - scale * (24.0F - a.gy), center + scale * (a.gz - center),
                a.sx * scale, 24.0F - scale * (24.0F - a.sy), center + scale * (a.sz - center));
    }

    /** 收刀后站定：刀垂在身侧，喘一口（奴仆几套交还前那一下） */
    private static Row settled() {
        return p().tw(0).ln(4).sq(0).sh(0).r(18, -30, 0).aim(0).pull(0).l(20, -15, 0).grip(0).reach(0).legs(-3, 3)
                .hd(0, 0);
    }

    /**
     * 抓肩直刺，「拽—刺—长拧」：一把揪住肩往回拽直（OVER 带一下），刀往后一收猛捅进胸口，拧刀拧满 480 ms，
     * 拔刀越拔越快、左手顺势一把推开
     */
    private static List<Key> thrall1() {
        int s = MercyVariant.THRALL_1.stabMs(0);
        return Compat.listOf(
                k(0, CURVE, start()),
                k(110, CURVE, gather()),
                k(280, OVER, p().tw(-8).ln(17).sq(0.1F).sh(1.5F).r(30, -30, 0).l(72, 20, 0).grip(1).legs(-14, 16)
                        .hd(4, 0)),
                k(380, CURVE, p().tw(-7).ln(15).sh(1.1F).hd(3, 0)),
                // 揪着肩把它拽直
                k(560, OVER, p().tw(-12).ln(12).sq(0).sh(0.6F).r(40, -34, -10).reach(-2).hd(2, 0)),
                k(s - 200, CURVE, p().tw(-21).ln(11).sq(0.1F).sh(0.2F).r(56, -8, -18).aim(0.6F).pull(3.2F).hd(1, -2)),
                k(s - 90, CURVE, p().tw(-29).ln(10).sq(0.2F).sh(-0.4F).r(62, -10, -26).pull(4.6F).legs(-16, 18)),
                k(s, ANTIC, p().tw(16).ln(22).sq(0.1F).sh(2.5F).r(62, 5, 0).aim(1).pull(-1.5F).legs(-18, 20).hd(6, 0)),
                k(s + 80, CURVE, p().tw(20).ln(24).sh(3).hd(8, 0)),
                k(s + 240, CURVE, p().tw(22).ln(23).sq(0.2F).r(NA, NA, 42).hd(6, 3)),
                k(s + 380, CURVE, p().tw(21).ln(23).sq(0.18F).r(NA, NA, 47).hd(6, 4)),
                k(1380, CURVE, p().tw(20).ln(22).r(NA, NA, 36)),
                // 拔刀、左手一把推开
                k(1440, IN, p().tw(-18).ln(6).sq(0).sh(1).r(50, -30, -10).aim(0.3F).pull(3).l(96, 15, 0).grip(0)
                        .hd(-2, 0)),
                k(1540, OVER, p().tw(-21).ln(4).sh(1.5F).l(94, 10, 0)),
                k(1760, OUT, flick().tw(-8).ln(6).legs(-8, 8)),
                k(2000, CURVE, settled()),
                k(MercyBeats.thrall(MercyVariant.THRALL_1).end, CURVE, zero()));
    }

    /**
     * 锁喉背刺，「勒—憋—快刺—踹」：左臂从后面勒住脖子往后拽，憋住 300 ms 不动，刀只收 150 ms 就捅进后背，
     * 拧一下就松手提膝，一脚蹬出去
     */
    private static List<Key> thrall2() {
        int s = MercyVariant.THRALL_2.stabMs(0);
        return Compat.listOf(
                k(0, CURVE, start()),
                k(110, CURVE, gather()),
                k(300, OVER, p().tw(-6).ln(16).sq(0.1F).sh(1.5F).r(28, -30, 0).l(86, 40, 0).grip(1).legs(-12, 14)
                        .hd(4, 0)),
                k(400, CURVE, p().ln(14).sh(1.0F)),
                // 往后勒，憋住
                k(620, OVER, p().tw(-10).ln(7).sq(0.1F).sh(0.4F).reach(-2).hd(0, 4)),
                k(s - 150, CURVE, p().tw(-13).ln(6).sq(0.12F).sh(0.2F).r(40, -24, -12).hd(0, 5)),
                k(s - 60, CURVE, p().tw(-28).ln(9).sq(0.2F).r(58, -10, -26).aim(0.6F).pull(4.6F)),
                k(s, ANTIC, p().tw(16).ln(20).sq(0.1F).sh(2).r(58, 5, 0).aim(1).pull(-1.5F).reach(0).legs(-16, 18)
                        .hd(6, 0)),
                k(s + 80, CURVE, p().tw(20).ln(22).sh(2.5F).hd(8, 0)),
                k(s + 240, CURVE, p().tw(22).sq(0.2F).r(NA, NA, 42).hd(6, 3)),
                k(1380, CURVE, p().tw(20).r(NA, NA, 36)),
                // 松手、提膝，一脚蹬出去
                k(1450, IN, p().tw(-6).ln(-4).sq(0).sh(0).r(40, -30, -10).aim(0).pull(1).l(40, -10, 0).grip(0)
                        .legs(65, -4).hd(0, 0)),
                k(1530, OVER, p().tw(-4).ln(-8).sh(1.5F).legs(52, -8)),
                k(1700, CURVE, p().tw(-2).ln(4).sh(0.5F).legs(8, 0)),
                k(1850, OUT, flick().tw(-10).ln(6).sh(0).l(30, -15, 0).legs(-6, 6)),
                k(2050, CURVE, settled()),
                k(MercyBeats.thrall(MercyVariant.THRALL_2).end, CURVE, zero()));
    }

    /**
     * 压颈下刺，「压—再压—甩上头—砸」：左手按住后颈压下去，它往上顶时再压一下，刀甩过头顶顶住 120 ms，
     * 一下砸进后颈、压着拧，抽刀时横着把它推翻
     */
    private static List<Key> thrall3() {
        int s = MercyVariant.THRALL_3.stabMs(0);
        return Compat.listOf(
                k(0, CURVE, start()),
                k(110, CURVE, gather()),
                k(300, OVER, p().tw(-4).ln(22).sq(0.15F).sh(1.5F).r(32, -30, 0).l(60, 20, 0).grip(1).legs(-12, 14)
                        .hd(6, 0)),
                k(400, CURVE, p().ln(21)),
                // 它往上顶，再压一下
                k(600, CURVE, p().ln(19).sq(0.2F).hd(5, 0)),
                k(680, OVER, p().ln(25).sq(0.3F).reach(1).hd(8, 0)),
                // 刀甩过头
                k(s - 260, OVER, p().tw(-10).ln(8).sq(0.05F).sh(0.6F).r(160, -8, 0).hd(-5, 0)),
                k(s - 120, CURVE, p().tw(-13).ln(4).sq(0).sh(0.4F).r(170, -8, 0).hd(-7, 0)),
                k(s, ANTIC, p().tw(12).ln(30).sq(0.42F).sh(2.5F).r(40, 5, 0).aim(1).legs(-16, 18).hd(10, 0)),
                k(s + 80, CURVE, p().ln(33).sq(0.48F).hd(12, 0)),
                k(s + 260, CURVE, p().tw(14).r(NA, NA, 36).hd(10, 3)),
                k(1440, CURVE, p().tw(12).r(NA, NA, 30)),
                // 抽刀、横着一推
                k(1530, IN, p().tw(-16).ln(14).sq(0.1F).sh(1.6F).r(55, -30, -10).aim(0).l(82, -12, 0).grip(0)
                        .hd(2, 0)),
                k(1640, OVER, p().tw(-19).ln(10).sh(1.9F).l(76, -26, 0)),
                k(1850, OUT, flick().tw(-10).ln(6).sh(0.5F).l(30, -15, 0).legs(-6, 6)),
                k(2050, CURVE, settled()),
                k(MercyBeats.thrall(MercyVariant.THRALL_3).end, CURVE, zero()));
    }

    /**
     * 穿胸绕背，「揪—快刺—抽刀就滚」：揪住肩一刀捅穿、不拧，拔刀的同时压低蹬出去，抱成一团沿着它滚半圈，
     * 落在身后往下一沉卸力；滚的这几帧都用 CURVE，挨着别的模式的帧速度按 0 接，滚到一半会停一下
     */
    private static List<Key> thrall4() {
        int s = MercyVariant.THRALL_4.stabMs(0);
        return Compat.listOf(
                k(0, CURVE, start()),
                k(110, CURVE, gather()),
                k(270, OVER, p().tw(-8).ln(19).sq(0.1F).sh(1.5F).r(30, -30, 0).l(72, 20, 0).grip(1).legs(-14, 16)
                        .hd(4, 0)),
                k(370, CURVE, p().ln(17).sh(1.1F).hd(3, 0)),
                k(s - 200, CURVE, p().tw(-22).ln(12).sq(0.12F).sh(0.2F).r(58, -8, -18).aim(0.6F).pull(3.3F).hd(2, -2)),
                k(s - 90, CURVE, p().tw(-29).ln(11).sq(0.2F).sh(-0.3F).r(62, -10, -26).pull(4.6F).legs(-16, 18)),
                k(s, ANTIC, p().tw(18).ln(24).sq(0.1F).sh(3).r(62, 5, 0).aim(1).pull(-1.5F).legs(-20, 22).hd(6, 0)),
                k(s + 80, CURVE, p().tw(22).ln(26).sh(3.4F).hd(8, 0)),
                k(s + 190, IN, p().tw(-28).ln(10).sq(0.25F).sh(0.6F).r(66, -52, 0).aim(0).pull(2).l(92, -10, 0).grip(0)
                        .legs(-14, 18).hd(0, 0)),
                k(s + 270, CURVE, p().tw(-10).ln(26).sq(0.85F).sh(0).r(44, -30, 0).pull(0).l(40, 0, 0).legs(14, -10)
                        .hd(6, 0)),
                k(s + 360, CURVE, tucked()),
                k(s + 620, CURVE, tucked()),
                k(s + 760, IN, landed()),
                k(s + 850, CURVE, landed().ln(32).hd(7, 0)),
                k(1800, OUT, flick()),
                k(2050, CURVE, settled()),
                k(MercyBeats.thrall(MercyVariant.THRALL_4).end, CURVE, zero()));
    }

    /**
     * 飞跃下刺，「蹲—跃—倒挂扎」：往下一蹲蓄力，蹬地两臂往上甩跃起，从它头顶往前翻，倒着的时候刀往回一收再扎进后颈，
     * 抱团翻过去落在身后，往下一沉卸力，再转回来看着它倒下
     */
    private static List<Key> thrall5() {
        int s = MercyVariant.THRALL_5.stabMs(0);
        return Compat.listOf(
                k(0, CURVE, start()),
                k(120, CURVE, p().tw(-6).ln(14).sq(0.7F).sh(-0.5F).r(20, -40, 0).l(20, -30, 0).legs(-10, 12).hd(4, 0)),
                k(280, OVER, p().tw(0).ln(4).sq(0).sh(0).r(112, -20, 0).l(60, -20, 0).legs(-22, 32).hd(-8, 0)),
                k(560, CURVE, p().ln(30).sq(0.8F).r(165, -10, 0).l(100, -10, 0).legs(50, 70).hd(8, 0)),
                k(s - 110, CURVE, p().tw(-9).ln(23).sq(0.5F).r(148, 12, -28).pull(2).l(91, -25, 8).legs(34, 54)),
                // 倒悬到顶时把腕刃收向中线，两种身高共用同一个肩轴。
                k(s - 40, CURVE, p().tw(1).ln(5).sq(0.05F).sh(-2.6F).r(158, 76, 46).pull(1.6F).legs(32, 51)),
                k(s, DECEL, p().tw(8).ln(0).sq(0).sh(-2.85F).r(167, 113, 53).pull(1).legs(22, 44).hd(-6, 0)),
                k(s + 50, CURVE, p().tw(14).ln(2).sh(-2.85F).r(176, 70, 17).pull(2).l(54, -44, 20).hd(-4, 0)),
                k(s + 130, CURVE, p().tw(22).ln(22).sh(0).r(129, 4, -36).pull(0).legs(49, 62)),
                k(s + 240, CURVE, tucked()),
                k(s + 480, IN, landed()),
                k(s + 570, CURVE, landed().ln(32).hd(7, 0)),
                k(1560, CURVE, p().tw(0).ln(26).sq(0.9F).r(50, -30, 0).l(30, -20, 0).legs(-14, 22).hd(2, 0)),
                k(1800, OUT, flick()),
                k(2050, CURVE, settled()),
                k(MercyBeats.thrall(MercyVariant.THRALL_5).end, CURVE, zero()));
    }

    private static List<Key> tableOf(MercyVariant v) {
        return switch (v) {
            case LICH_A -> lichA2(MercyBeats.lich(v));
            case LICH_B -> lichB2(MercyBeats.lich(v));
            case LICH_C -> lichC2(MercyBeats.lich(v));
            case LICH_D -> lichD2(MercyBeats.lich(v));
            case LICH_E -> lichE2(MercyBeats.lich(v));
            case LICH_F -> lichF2(MercyBeats.lich(v));
            case LICH_G -> lichG2(MercyBeats.lich(v));
            case LICH_H -> lichH2(MercyBeats.lich(v));
            case THRALL_1 -> thrall1();
            case THRALL_2 -> thrall2();
            case THRALL_3 -> thrall3();
            case THRALL_4 -> thrall4();
            case THRALL_5 -> thrall5();
        };
    }

    // ==================== 整身轨道 ====================

    /**
     * 踏背下刺：蹲在它后背上的位置。它折着腰，肩胛那一块在身体中心往前约 0.85 格、离地 1.6 格，再往后背就塌下去了
     * （中心往前 0.4 格只有 1.4 格高，站在那儿脚底下悬空）；
     * 闪到正面后的站距：人现身之前它已经直起身跪着（同正面直刺第二刀，往后挫了半格），出刀那一下离它中心
     * 1.0 格：它跪着时大腿往前伸，再近手臂会插进大腿里
     */
    private static final float E_BACK_DIST = -1.95F, E_BACK_UP = 1.62F, E_FRONT_DIST = 0.3F;

    /** 蹬开目标往后空翻一圈，落在站位外 {@code land} 格（上半身是贴身上挑、踏背下刺第三刀后那几帧） */
    private static void hop(List<Key> b, int s, float near, float base, float land) {
        b.add(k(s + 170, SINE, m().dist(near).up(base + 0.3F)));
        b.add(k(s + 260, OUT, m().dist(near + 0.2F).up(base + 0.7F).flip(-40)));
        b.add(k(s + 520, SINE, m().dist((near + land) * 0.5F).up(base * 0.5F + 0.85F).flip(-200)));
        b.add(k(s + 700, IN, m().dist(land).up(0).flip(-360)));
    }

    private static List<Key> startedBody() {
        List<Key> b = new ArrayList<>();
        b.add(k(0, SINE, still()));
        return b;
    }

    /**
     * 正面直刺新写法的脚下。往前送超过 0.25 格必须迈步，不够的只压重心不挪人：第一刀不挪；第二刀迈一步送 0.36 格，
     * 人跟着落脚走、先快后慢，之后就站在前面不退回去（退回去又得迈一步）；第三刀只再压 0.15 格
     */
    private static List<Key> bodyA2(MercyBeats.Lich beats) {
        int s1 = beats.stab(0), s2 = beats.stab(1), s3 = beats.stab(2);
        List<Key> b = startedBody();
        b.add(k(s1 - 90, CURVE, m().dist(0.04F).up(-0.01F)));
        b.add(k(s1, ANTIC, m().dist(-0.08F).up(-0.06F)));
        b.add(k(s1 + 300, CURVE, m().dist(-0.06F).up(-0.03F)));
        b.add(k(s1 + 520, CURVE, m().dist(0.02F).up(0)));
        b.add(k(s2 - 160, CURVE, m().dist(0.06F).up(0)));
        b.add(k(s2 - 20, DECEL, m().dist(-0.3F).up(-0.04F)));
        b.add(k(s2, CURVE, m().dist(-0.34F).up(-0.06F)));
        b.add(k(s2 + 400, CURVE, m().dist(-0.33F).up(-0.03F)));
        // 刀举过头顶时重心往后、人往上提一点，扎下去再一起压
        b.add(k(s3 - 300, CURVE, m().dist(-0.28F).up(0.015F)));
        b.add(k(s3 - 120, CURVE, m().dist(-0.29F).up(0)));
        b.add(k(s3, IN, m().dist(-0.45F).up(-0.06F)));
        b.add(k(s3 + 90, CURVE, m().dist(-0.5F)));
        hop(b, s3, -0.5F, 0.0F, 1.5F);
        return b;
    }

    /**
     * 背后锁颈新写法的脚下：前两刀都不到 0.25 格，只压重心；勒脖子时往后坐 0.1 格。原地转一圈（转速两头慢中间快，
     * 转回来正好赶上出刀），落脚那一步送 0.4 格扎第三刀，它往前扑倒再跟半步不到
     */
    private static List<Key> bodyB2(MercyBeats.Lich beats) {
        int s1 = beats.stab(0), s2 = beats.stab(1), s3 = beats.stab(2);
        List<Key> b = startedBody();
        b.add(k(s1 - 90, CURVE, m().dist(0.04F).up(-0.01F)));
        b.add(k(s1, ANTIC, m().dist(-0.1F).up(-0.06F)));
        b.add(k(s1 + 300, CURVE, m().dist(-0.08F).up(-0.03F)));
        b.add(k(s1 + 520, CURVE, m().dist(0.0F).up(0)));
        b.add(k(s1 + 700, CURVE, m().dist(0.1F).up(0.01F)));
        b.add(k(s2 - 240, CURVE, m().dist(0.12F).up(0)));
        b.add(k(s2 - 110, CURVE, m().dist(0.1F).up(-0.01F)));
        b.add(k(s2, ANTIC, m().dist(-0.12F).up(-0.05F)));
        b.add(k(s2 + 300, CURVE, m().dist(-0.08F).up(-0.02F)));
        b.add(k(s2 + 400, CURVE, m().dist(-0.05F).up(0).yaw(0)));
        b.add(k(s2 + 520, CURVE, m().dist(-0.04F).yaw(-70)));
        b.add(k(s3 - 160, CURVE, m().dist(-0.06F).yaw(-290)));
        // 这几帧都用 CURVE：挨着别的模式的帧速度按 0 接，转到一半会停一下
        b.add(k(s3 - 20, CURVE, m().dist(-0.4F).up(-0.04F).yaw(-360)));
        b.add(k(s3, CURVE, m().dist(-0.45F).up(-0.06F)));
        b.add(k(s3 + 90, CURVE, m().dist(-0.5F)));
        b.add(k(s3 + 280, CURVE, m().dist(-0.62F).up(0)));
        b.add(k(s3 + 600, CURVE, m().dist(-0.5F)));
        return b;
    }

    /**
     * 贴身上挑新写法的脚下：第一刀只往上弹不挪人；第二刀送一步 0.26 格；第三刀前压到最低，刺入送一步再往上顶 0.3 格，
     * 接着蹬着它往上一窜后空翻
     */
    private static List<Key> bodyC2(MercyBeats.Lich beats) {
        int s1 = beats.stab(0), s2 = beats.stab(1), s3 = beats.stab(2);
        List<Key> b = startedBody();
        b.add(k(s1 - 90, CURVE, m().dist(0.04F).up(-0.08F)));
        b.add(k(s1, ANTIC, m().dist(-0.12F).up(0.04F)));
        b.add(k(s1 + 300, CURVE, m().dist(-0.1F).up(0.02F)));
        b.add(k(s1 + 380, CURVE, m().dist(-0.02F).up(-0.06F)));
        b.add(k(s2 - 200, CURVE, m().dist(0.04F).up(-0.1F)));
        b.add(k(s2 - 90, CURVE, m().dist(0.06F).up(-0.1F)));
        b.add(k(s2, ANTIC, m().dist(-0.2F).up(0.08F)));
        b.add(k(s2 + 300, CURVE, m().dist(-0.18F).up(0.05F)));
        b.add(k(s2 + 380, CURVE, m().dist(-0.1F).up(-0.06F)));
        b.add(k(s3 - 200, CURVE, m().dist(-0.05F).up(-0.14F)));
        b.add(k(s3 - 80, CURVE, m().dist(-0.06F).up(-0.13F)));
        b.add(k(s3, ANTIC, m().dist(-0.4F).up(0.3F)));
        b.add(k(s3 + 90, CURVE, m().dist(-0.42F).up(0.34F)));
        hop(b, s3, -0.35F, 0.9F, 1.5F);
        return b;
    }

    /**
     * 翻滚绕背新写法的脚下：前两刀照正面直刺压重心，第一刀甩刀时往后让一点、拽它时贴回去，第二刀迈一步送 0.32 格。
     * 拔刀往下压 0.14 格，蹬地侧身扑出去，贴着它翻滚半圈（440 ms，最高离地 0.4 格），落地往外滑一小段、拧身对着它的后背。
     * 落在身后比正面远半格：它第二刀以后往后挫了半格，正好挫到这一侧。翻滚这几帧都用 CURVE，挨着别的模式的帧速度按 0 接，
     * 滚到一半会停一下
     */
    private static List<Key> bodyD2(MercyBeats.Lich beats) {
        int s1 = beats.stab(0), s2 = beats.stab(1), s3 = beats.stab(2);
        List<Key> b = startedBody();
        b.add(k(s1 - 90, CURVE, m().dist(0.04F).up(-0.01F)));
        b.add(k(s1, ANTIC, m().dist(-0.08F).up(-0.06F)));
        b.add(k(s1 + 300, CURVE, m().dist(-0.06F).up(-0.03F)));
        b.add(k(s1 + 520, CURVE, m().dist(0.04F).up(0)));
        b.add(k(s1 + 660, CURVE, m().dist(0.12F).up(0.01F)));
        b.add(k(s1 + 820, CURVE, m().dist(0.05F).up(0)));
        b.add(k(s2 - 160, CURVE, m().dist(0.06F).up(0)));
        b.add(k(s2 - 20, DECEL, m().dist(-0.28F).up(-0.04F)));
        b.add(k(s2, CURVE, m().dist(-0.32F).up(-0.06F)));
        b.add(k(s2 + 300, CURVE, m().dist(-0.3F).up(-0.03F)));
        b.add(k(s2 + 380, CURVE, m().ang(0).dist(-0.22F).up(-0.05F).yaw(0).flip(0)));
        b.add(k(s2 + 460, CURVE, m().ang(4).dist(-0.12F).up(-0.14F).yaw(22)));
        b.add(k(s2 + 540, CURVE, m().ang(26).dist(0.2F).up(0.32F).yaw(72).flip(40)));
        b.add(k(s2 + 700, CURVE, m().ang(88).dist(0.42F).up(0.4F).yaw(84).flip(190)));
        b.add(k(s2 + 860, CURVE, m().ang(146).dist(0.45F).up(0.16F).yaw(84).flip(320)));
        b.add(k(s3 - 360, CURVE, m().ang(170).dist(0.55F).up(0).yaw(62).flip(360)));
        b.add(k(s3 - 280, CURVE, m().ang(177).dist(0.63F).up(-0.1F).yaw(34)));
        b.add(k(s3 - 170, CURVE, m().ang(180).dist(0.63F).up(-0.03F).yaw(0)));
        b.add(k(s3 - 70, CURVE, m().dist(0.66F).up(-0.02F)));
        b.add(k(s3, ANTIC, m().dist(0.22F).up(-0.06F)));
        b.add(k(s3 + 90, CURVE, m().dist(0.16F)));
        // 它往前扑倒，跟上去半步
        b.add(k(s3 + 300, CURVE, m().dist(-0.18F).up(0)));
        b.add(k(s3 + 620, CURVE, m().dist(-0.05F)));
        return b;
    }

    /**
     * 踏背下刺新写法的脚下：第一刀只压重心，拔刀后往下蹲 0.16 格，蹬地往前上方窜、前空翻一圈（320 ms，最高离地
     * {@code E_BACK_UP + 0.65}），落在它后背上往下一沉卸力。化光那段人不画，趁这时候挪到正面、翻转归零。
     * 空翻这几帧都用 CURVE，挨着别的模式的帧速度按 0 接，翻到一半会停一下
     */
    private static List<Key> bodyE2(MercyBeats.Lich beats) {
        int s1 = beats.stab(0), s2 = beats.stab(1), s3 = beats.stab(2);
        List<Key> b = startedBody();
        b.add(k(s1 - 90, CURVE, m().dist(0.04F).up(-0.01F)));
        b.add(k(s1, ANTIC, m().dist(-0.1F).up(-0.06F)));
        b.add(k(s1 + 300, CURVE, m().dist(-0.08F).up(-0.03F)));
        b.add(k(s1 + 380, CURVE, m().dist(-0.02F).up(0).flip(0)));
        b.add(k(s1 + 460, CURVE, m().dist(0.04F).up(-0.16F)));
        b.add(k(s1 + 540, CURVE, m().dist(-0.3F).up(0.35F).flip(20)));
        b.add(k(s1 + 700, CURVE, m().dist(-1.2F).up(E_BACK_UP + 0.65F).flip(190)));
        b.add(k(s2 - 240, CURVE, m().dist(E_BACK_DIST).up(E_BACK_UP).flip(360)));
        b.add(k(s2 - 180, CURVE, m().up(E_BACK_UP - 0.12F)));
        b.add(k(s2 - 70, CURVE, m().up(E_BACK_UP + 0.02F)));
        b.add(k(s2, ANTIC, m().up(E_BACK_UP - 0.1F)));
        b.add(k(s2 + 300, CURVE, m().up(E_BACK_UP - 0.06F)));
        b.add(k(s2 + 380, CURVE, m().up(E_BACK_UP + 0.04F)));
        b.add(k(beats.blink, SNAP, m().hide(true)));
        b.add(k(beats.appear - 10, CURVE, m().ang(180).dist(E_FRONT_DIST).up(0).flip(0)));
        b.add(k(beats.appear, SNAP, m().hide(false)));
        b.add(k(s3 - 110, CURVE, m().dist(E_FRONT_DIST + 0.06F).up(-0.03F)));
        b.add(k(s3, ANTIC, m().dist(E_FRONT_DIST - 0.4F).up(-0.06F)));
        b.add(k(s3 + 90, CURVE, m().dist(E_FRONT_DIST - 0.45F)));
        hop(b, s3, E_FRONT_DIST - 0.4F, 0.0F, E_FRONT_DIST - 0.4F + 1.5F);
        return b;
    }

    /** 折翼开场站在它右前方，比站位远这么多（荡身绕得开，见 {@link #bodyF2}） */
    private static final float F_START_DIST = 0.8F;

    /**
     * 折翼的整身轨道照候选的整身路线取（10 ms 一点的路线挑出这些帧）：开场站在它右前方 2 格，蹬地后身子往前倒平
     * （翻 74°）、离地 0.9 格，绕着它右肩外侧荡到右后方；拧的两步跟进 0.75 格；踏背时右脚踩上它的后腰（离它中心 0.2 格、
     * 离地 1.25 格），窜高再落到它右手边 1.66 格。荡身、踏背这几帧都用 CURVE，挨着别的模式的帧速度按 0 接，半路会停一下
     */
    private static List<Key> bodyF2(MercyBeats.Lich beats) {
        int s1 = beats.stab(0), s2 = beats.stab(1), s3 = beats.stab(2);
        List<Key> b = new ArrayList<>();
        b.add(k(0, SINE, still().dist(F_START_DIST)));
        b.add(k(s1 - 760, CURVE, m().dist(F_START_DIST + 0.04F)));
        b.add(k(s1 - 660, CURVE, m().ang(-2).up(0).yaw(5)));
        b.add(k(s1 - 610, CURVE, m().ang(-4.4F).dist(0.9F).up(0.38F).yaw(-20).flip(15).roll(-6.5F)));
        b.add(k(s1 - 560, CURVE, m().ang(-14.6F).dist(1.12F).up(0.65F).yaw(-1).flip(60.6F).roll(-10.5F)));
        b.add(k(s1 - 510, CURVE, m().ang(-32).dist(1.33F).up(0.81F).yaw(19.5F).flip(71.8F).roll(-16.4F)));
        b.add(k(s1 - 460, CURVE, m().ang(-50.7F).dist(1.36F).up(0.87F).yaw(35.8F).flip(72.7F).roll(-21.8F)));
        b.add(k(s1 - 410, CURVE, m().ang(-69.4F).dist(1.22F).up(0.83F).yaw(48.3F).flip(73.8F).roll(-18.8F)));
        b.add(k(s1 - 360, CURVE, m().ang(-87.9F).dist(0.96F).up(0.69F).yaw(56.1F).flip(57).roll(-10.6F)));
        b.add(k(s1 - 310, CURVE, m().ang(-106).dist(0.65F).up(0.44F).yaw(51.4F).flip(25.4F).roll(-4.6F)));
        b.add(k(s1 - 260, CURVE, m().ang(-122.6F).dist(0.37F).up(0.09F).yaw(-1.3F).flip(0.9F).roll(0)));
        b.add(k(s1 - 210, CURVE, m().ang(-127.1F).dist(0.31F).up(-0.08F).yaw(-10.1F).flip(0)));
        b.add(k(s1 + 290, CURVE, m().up(-0.08F)));
        // 拧：跟进两步
        b.add(k(s1 + 390, CURVE, m().ang(-127.1F).dist(0.31F).up(-0.01F).yaw(-10)));
        b.add(k(s1 + 490, CURVE, m().ang(-124.9F).dist(0.22F).up(-0.05F).yaw(0.1F)));
        b.add(k(s1 + 590, CURVE, m().ang(-121.9F).dist(0.26F).up(-0.02F).yaw(12.7F)));
        b.add(k(s1 + 690, CURVE, m().ang(-117.3F).dist(-0.1F).up(0.09F).yaw(16.9F)));
        b.add(k(s1 + 790, CURVE, m().ang(-117.3F).dist(-0.44F).up(0.03F).yaw(2)));
        b.add(k(s1 + 890, CURVE, m().ang(-122.5F).dist(-0.42F).up(0.05F).yaw(-15.3F)));
        b.add(k(s1 + 990, CURVE, m().ang(-120.8F).dist(-0.32F).up(0.07F).yaw(-13.8F)));
        b.add(k(s2 + 240, CURVE, m().ang(-121.1F).dist(-0.34F).up(0.07F).yaw(-14.1F)));
        // 踏背
        b.add(k(s2 + 270, CURVE, m().ang(-124.5F).dist(-0.32F).up(0).yaw(-28.8F)));
        b.add(k(s2 + 300, CURVE, m().ang(-130.1F).dist(-0.13F).up(0.02F).yaw(-76.5F)));
        b.add(k(s2 + 330, CURVE, m().ang(-129.1F).dist(-0.04F).up(0.01F).yaw(-99.2F)));
        b.add(k(s2 + 360, CURVE, m().ang(-128.4F).dist(-0.31F).up(0.49F).yaw(-108.5F).flip(4.9F)));
        b.add(k(s2 + 390, CURVE, m().ang(-126.7F).dist(-0.5F).up(0.86F).yaw(-141.9F).flip(7.2F)));
        b.add(k(s2 + 420, CURVE, m().ang(-124.9F).dist(-0.65F).up(1.14F).yaw(-168.7F).flip(8)));
        b.add(k(s2 + 450, CURVE, m().ang(-123.9F).dist(-0.8F).up(1.27F).yaw(-171.2F).flip(7.4F)));
        b.add(k(s2 + 480, CURVE, m().ang(-123.2F).dist(-0.93F).up(1.18F).yaw(-170.5F).flip(5.7F)));
        b.add(k(s2 + 510, CURVE, m().ang(-122.1F).dist(-1.03F).up(1.25F).yaw(-169.4F).flip(4)));
        b.add(k(s2 + 540, CURVE, m().ang(-101.4F).dist(-0.89F).up(1.36F).yaw(-147.1F).flip(2.5F)));
        b.add(k(s2 + 570, CURVE, m().ang(-93.4F).dist(-0.56F).up(1.39F).yaw(-130.6F).flip(-1.3F)));
        b.add(k(s2 + 600, CURVE, m().ang(-91.2F).dist(-0.29F).up(1.37F).yaw(-111.1F).flip(-5.4F)));
        b.add(k(s2 + 630, CURVE, m().ang(-90.4F).dist(-0.07F).up(1.3F).yaw(-86.6F).flip(-7.8F)));
        b.add(k(s2 + 660, CURVE, m().ang(-90.1F).dist(0.1F).up(1.18F).yaw(-60.8F).flip(-7.7F)));
        b.add(k(s2 + 690, CURVE, m().ang(-90).dist(0.22F).up(1.0F).yaw(-38.7F).flip(-6.2F)));
        b.add(k(s2 + 720, CURVE, m().dist(0.32F).up(0.78F).yaw(-24.2F).flip(-4)));
        b.add(k(s2 + 750, CURVE, m().dist(0.38F).up(0.5F).yaw(-18.4F).flip(-1.8F)));
        b.add(k(s2 + 780, CURVE, m().dist(0.41F).up(0.17F).yaw(-17.9F).flip(-0.3F)));
        b.add(k(s2 + 810, CURVE, m().ang(-89.8F).dist(0.42F).up(-0.08F).yaw(-17.8F).flip(0)));
        b.add(k(s3 + 390, CURVE, m().ang(-89.7F).dist(0.4F).up(-0.08F)));
        // 拔刀后退一步
        b.add(k(s3 + 490, CURVE, m().ang(-89).dist(0.46F).up(0.02F).yaw(-17)));
        b.add(k(s3 + 640, CURVE, m().ang(-87.5F).dist(0.63F).up(0.06F).yaw(-15.5F)));
        b.add(k(s3 + 790, CURVE, m().ang(-88.4F).dist(0.53F).up(0).yaw(-16.4F)));
        return b;
    }

    /** 断膝三方开场站在它正前方偏右，比站位远这么多（滑铲擦过去要有冲劲，见 {@link #bodyG2}） */
    private static final float G_START_DIST = 0.6F;

    /**
     * 断膝三方的整身轨道照候选的整身路线取（10 ms 一点挑出这些帧）：滑铲时整个人往后仰 40°，从它右手边外侧擦到右后方，
     * 刹住时一边转过来；越背侧翻绕前后轴转一整圈、最高离地 1.68 格，从它后背上方翻到左后方；前滚往前翻一整圈，
     * 沿着它身后绕到右前方，起身时往左拧 150° 对着它。前滚那几帧的高度按这边团身的身量重配过，候选的模型带膝盖、团得更紧
     */
    private static List<Key> bodyG2(MercyBeats.Lich beats) {
        int s1 = beats.stab(0), s2 = beats.stab(1), s3 = beats.stab(2);
        List<Key> b = new ArrayList<>();
        b.add(k(0, SINE, still().ang(-3.7F).dist(G_START_DIST)));
        b.add(k(s1 - 1040, CURVE, m().ang(-4.5F).dist(G_START_DIST + 0.07F)));
        b.add(k(s1 - 990, CURVE, m().ang(-7.08F).dist(0.59F).up(-0.03F).yaw(-7.08F).flip(-0.91F).roll(0)));
        b.add(k(s1 - 940, CURVE, m().ang(-32.87F).dist(0.3F).up(-0.01F).yaw(-32.12F).flip(-12).roll(-1.12F)));
        b.add(k(s1 - 890, CURVE, m().ang(-56.85F).dist(0.21F).up(-0.07F).yaw(-53.6F).flip(-32).roll(-4.88F)));
        b.add(k(s1 - 840, CURVE, m().ang(-74.31F).dist(0.22F).up(-0.08F).yaw(-68.45F).flip(-39.87F).roll(-6.93F)));
        b.add(k(s1 - 790, CURVE, m().ang(-87.69F).dist(0.25F).up(-0.06F).yaw(-78.19F).flip(-41).roll(-7.75F)));
        b.add(k(s1 - 740, CURVE, m().ang(-97.97F).dist(0.24F).up(-0.04F).yaw(-80.97F).flip(-36).roll(-6.5F)));
        b.add(k(s1 - 690, CURVE, m().ang(-106.05F).dist(0.19F).up(-0.04F).yaw(-79.45F).flip(-23.8F).roll(-4.2F)));
        b.add(k(s1 - 640, CURVE, m().ang(-113.31F).dist(0.12F).up(-0.05F).yaw(-75.71F).flip(-14.8F).roll(-1.2F)));
        b.add(k(s1 - 590, CURVE, m().ang(-117.87F).dist(0.01F).up(-0.06F).yaw(-72.98F).flip(-12.82F).roll(0)));
        b.add(k(s1 - 540, CURVE, m().ang(-120.31F).dist(-0.11F).up(-0.05F).yaw(-58.79F).flip(-7).roll(0)));
        b.add(k(s1 - 490, CURVE, m().ang(-122.65F).dist(-0.21F).up(-0.03F).yaw(-33.92F).flip(-1.18F).roll(0)));
        b.add(k(s1 - 440, CURVE, m().ang(-124.68F).dist(-0.27F).up(-0.04F).yaw(-5.44F).flip(0).roll(0)));
        b.add(k(s1 - 390, CURVE, m().ang(-126.16F).dist(-0.32F).up(-0.06F).yaw(18.68F).flip(0).roll(0)));
        b.add(k(s1 - 340, CURVE, m().ang(-127.33F).dist(-0.34F).up(-0.07F).yaw(31.38F).flip(0).roll(0)));
        b.add(k(s1 - 290, CURVE, m().ang(-127.22F).dist(-0.34F).up(-0.07F).yaw(32.78F).flip(0).roll(0)));
        b.add(k(s1 + 260, CURVE, m().ang(-127.33F).dist(-0.35F).up(-0.08F).yaw(32.67F).flip(0).roll(0)));
        b.add(k(s1 + 290, CURVE, m().ang(-127.2F).dist(-0.34F).up(-0.08F).yaw(32.61F).flip(0).roll(0.24F)));
        b.add(k(s1 + 320, CURVE, m().ang(-126.22F).dist(-0.3F).up(0.02F).yaw(31.3F).flip(0).roll(3.31F)));
        b.add(k(s1 + 350, CURVE, m().ang(-123.92F).dist(-0.27F).up(0.04F).yaw(30.78F).flip(0).roll(7.06F)));
        b.add(k(s1 + 380, CURVE, m().ang(-123.19F).dist(-0.27F).up(0.16F).yaw(30.82F).flip(0).roll(7.75F)));
        b.add(k(s1 + 410, CURVE, m().ang(-120.4F).dist(-0.43F).up(0.5F).yaw(34.03F).flip(0).roll(-8.1F)));
        b.add(k(s1 + 440, CURVE, m().ang(-115.21F).dist(-0.65F).up(0.79F).yaw(40.65F).flip(0).roll(-36.09F)));
        b.add(k(s1 + 470, CURVE, m().ang(-109.52F).dist(-0.83F).up(1.04F).yaw(48.76F).flip(0).roll(-62.86F)));
        b.add(k(s1 + 500, CURVE, m().ang(-103.7F).dist(-0.97F).up(1.25F).yaw(57.55F).flip(0).roll(-91.13F)));
        b.add(k(s1 + 530, CURVE, m().ang(-98.83F).dist(-1.09F).up(1.42F).yaw(65.28F).flip(0).roll(-119.93F)));
        b.add(k(s1 + 560, CURVE, m().ang(-100.84F).dist(-1.18F).up(1.55F).yaw(65.4F).flip(0).roll(-148.74F)));
        b.add(k(s1 + 590, CURVE, m().ang(-218.23F).dist(-1.22F).up(1.63F).yaw(-50.92F).flip(0).roll(-177.55F)));
        b.add(k(s2 - 600, CURVE, m().ang(-239.29F).dist(-1.15F).up(1.68F).yaw(-71.79F).flip(0).roll(-206.36F)));
        b.add(k(s2 - 570, CURVE, m().ang(-237.03F).dist(-1.07F).up(1.68F).yaw(-69.37F).flip(0).roll(-231.54F)));
        b.add(k(s2 - 540, CURVE, m().ang(-233.01F).dist(-1).up(1.63F).yaw(-64.4F).flip(0).roll(-255.17F)));
        b.add(k(s2 - 510, CURVE, m().ang(-229.03F).dist(-0.93F).up(1.55F).yaw(-58.43F).flip(0).roll(-278.8F)));
        b.add(k(s2 - 480, CURVE, m().ang(-225.51F).dist(-0.86F).up(1.43F).yaw(-52.03F).flip(0).roll(-302.43F)));
        b.add(k(s2 - 450, CURVE, m().ang(-222.54F).dist(-0.79F).up(1.26F).yaw(-45.73F).flip(0).roll(-326.06F)));
        b.add(k(s2 - 420, CURVE, m().ang(-220.14F).dist(-0.74F).up(1.05F).yaw(-40.08F).flip(0).roll(-347.41F)));
        b.add(k(s2 - 390, CURVE, m().ang(-218.29F).dist(-0.69F).up(0.8F).yaw(-35.61F).flip(0).roll(-355.14F)));
        b.add(k(s2 - 360, CURVE, m().ang(-216.97F).dist(-0.65F).up(0.5F).yaw(-32.65F).flip(0).roll(-356.82F)));
        b.add(k(s2 - 330, CURVE, m().ang(-216.19F).dist(-0.63F).up(0.17F).yaw(-31.24F).flip(0).roll(-359.8F)));
        b.add(k(s2 - 300, CURVE, m().ang(-216.01F).dist(-0.62F).up(-0.08F).yaw(-31.01F).flip(0).roll(-360)));
        b.add(k(s2 + 240, CURVE, m().ang(-216.01F).dist(-0.62F).up(-0.08F).yaw(-31.01F).flip(0).roll(-360)));
        b.add(k(s2 + 260, CURVE, m().ang(-215.93F).dist(-0.62F).up(-0.07F).yaw(-30.46F).flip(-0.24F).roll(-360)));
        b.add(k(s2 + 290, CURVE, m().ang(-213.99F).dist(-0.62F).up(0.01F).yaw(-22.58F).flip(-3.31F).roll(-360)));
        b.add(k(s2 + 320, CURVE, m().ang(-211.51F).dist(-0.58F).up(0.03F).yaw(-12.8F).flip(-7.06F).roll(-360)));
        b.add(k(s2 + 350, CURVE, m().ang(-211.06F).dist(-0.58F).up(0.05F).yaw(-9.52F).flip(-7.66F).roll(-360)));
        b.add(k(s2 + 380, CURVE, m().ang(-193.92F).dist(-0.61F).up(0.12F).yaw(41.51F).flip(13.99F).roll(-360)));
        b.add(k(s2 + 410, CURVE, m().ang(-161.55F).dist(-0.52F).up(0.3F).yaw(120.25F).flip(58.39F).roll(-360)));
        b.add(k(s2 + 440, CURVE, m().ang(-138.89F).dist(-0.31F).up(0.36F).yaw(149.55F).flip(97.1F).roll(-360)));
        b.add(k(s2 + 470, CURVE, m().ang(-125.45F).dist(-0.12F).up(0.4F).yaw(159).flip(150).roll(-360)));
        b.add(k(s2 + 500, CURVE, m().ang(-115.45F).dist(0.03F).up(0.38F).yaw(155.79F).flip(210).roll(-360)));
        b.add(k(s2 + 530, CURVE, m().ang(-106.88F).dist(0.13F).up(0.3F).yaw(142.85F).flip(258.5F).roll(-360)));
        b.add(k(s2 + 560, CURVE, m().ang(-99.09F).dist(0.2F).up(0.24F).yaw(125.91F).flip(284).roll(-360)));
        b.add(k(s2 + 590, CURVE, m().ang(-91.99F).dist(0.26F).up(0.16F).yaw(111.5F).flip(309.5F).roll(-360)));
        b.add(k(s2 + 620, CURVE, m().ang(-85.84F).dist(0.3F).up(0.08F).yaw(104.44F).flip(335).roll(-360)));
        b.add(k(s2 + 650, CURVE, m().ang(-81.11F).dist(0.34F).up(0.03F).yaw(105.17F).flip(349.45F).roll(-360)));
        b.add(k(s2 + 680, CURVE, m().ang(-78.69F).dist(0.36F).up(0).yaw(107.51F).flip(356.88F).roll(-360)));
        b.add(k(s2 + 710, CURVE, m().ang(-78.64F).dist(0.36F).up(-0.07F).yaw(58.73F).flip(359.61F).roll(-360)));
        b.add(k(s2 + 740, CURVE, m().ang(-78.6F).dist(0.36F).up(-0.03F).yaw(25.22F).flip(360).roll(-360)));
        b.add(k(s2 + 770, CURVE, m().ang(-78.57F).dist(0.35F).up(0.07F).yaw(4.1F).flip(360).roll(-360)));
        b.add(k(s2 + 800, CURVE, m().ang(-78.55F).dist(0.35F).up(0.11F).yaw(-7.49F).flip(360).roll(-360)));
        b.add(k(s2 + 830, CURVE, m().ang(-78.53F).dist(0.35F).up(0.08F).yaw(-12.4F).flip(360).roll(-360)));
        b.add(k(s2 + 860, CURVE, m().ang(-78.96F).dist(0.3F).up(-0.03F).yaw(-13.94F).flip(360).roll(-360)));
        b.add(k(s2 + 890, CURVE, m().ang(-78.89F).dist(0.31F).up(-0.01F).yaw(-13.89F).flip(360).roll(-360)));
        b.add(k(s2 + 1190, CURVE, m().ang(-79.03F).dist(0.29F).up(-0.01F).yaw(-14.03F).flip(360).roll(-360)));
        b.add(k(s3 - 1140, CURVE, m().ang(-79.29F).dist(0.26F).up(-0.01F).yaw(-14.29F).flip(360).roll(-360)));
        b.add(k(s3 - 1090, CURVE, m().ang(-79.04F).dist(0.29F).up(-0.01F).yaw(-14.03F).flip(360).roll(-360)));
        b.add(k(s3 - 1040, CURVE, m().ang(-79.56F).dist(0.24F).up(-0.05F).yaw(-14.53F).flip(360).roll(-360)));
        b.add(k(s3 - 990, CURVE, m().ang(-79.22F).dist(0.27F).up(-0.02F).yaw(-14.14F).flip(360).roll(-360)));
        b.add(k(s3 - 940, CURVE, m().ang(-79.11F).dist(0.28F).up(-0.01F).yaw(-14.01F).flip(360).roll(-360)));
        b.add(k(s3 - 890, CURVE, m().ang(-79.67F).dist(0.22F).up(-0.03F).yaw(-14.57F).flip(360).roll(-360)));
        b.add(k(s3 - 840, CURVE, m().ang(-80.3F).dist(0.16F).up(0).yaw(-15.21F).flip(360).roll(-360)));
        b.add(k(s3 - 790, CURVE, m().ang(-80.78F).dist(0.12F).up(0.03F).yaw(-15.73F).flip(360).roll(-360)));
        b.add(k(s3 - 740, CURVE, m().ang(-81.08F).dist(0.1F).up(0.05F).yaw(-16.07F).flip(360).roll(-360)));
        b.add(k(s3 - 690, CURVE, m().ang(-80.19F).dist(0.17F).up(0.01F).yaw(-15.19F).flip(360).roll(-360)));
        b.add(k(s3 - 640, CURVE, m().ang(-80.14F).dist(0.18F).up(0.01F).yaw(-15.14F).flip(360).roll(-360)));
        b.add(k(s3 + 510, CURVE, m().ang(-79.55F).dist(0.23F).up(0.01F).yaw(-14.55F).flip(360).roll(-360)));
        b.add(k(s3 + 560, CURVE, m().ang(-78.3F).dist(0.37F).up(0.08F).yaw(-13.3F).flip(360).roll(-360)));
        b.add(k(s3 + 610, CURVE, m().ang(-78.09F).dist(0.4F).up(0.08F).yaw(-13.09F).flip(360).roll(-360)));
        b.add(k(s3 + 660, CURVE, m().ang(-77.9F).dist(0.42F).up(0.09F).yaw(-12.9F).flip(360).roll(-360)));
        b.add(k(s3 + 710, CURVE, m().ang(-77.94F).dist(0.42F).up(0.09F).yaw(-12.94F).flip(360).roll(-360)));
        b.add(k(s3 + 760, CURVE, m().ang(-78.97F).dist(0.3F).up(0.04F).yaw(-13.97F).flip(360).roll(-360)));
        b.add(k(s3 + 810, CURVE, m().ang(-79.33F).dist(0.26F).up(0).yaw(-14.33F).flip(360).roll(-360)));
        b.add(k(s3 + 860, CURVE, m().ang(-79.11F).dist(0.28F).up(0.07F).yaw(-14.11F).flip(360).roll(-360)));
        b.add(k(s3 + 910, CURVE, m().ang(-78.79F).dist(0.32F).up(0.03F).yaw(-13.79F).flip(360).roll(-360)));
        return b;
    }

    /** 三掠开场站在它左前方，比站位远这么多（候选的起手站位 (1.19, 2.08)） */
    private static final float H_START_DIST = 1.19F;

    /**
     * 三掠的整身轨道照候选的整身路线取（10 ms 一点的路线里挑帧，空中转身那段 10 ms 一帧，别的 20 ms）。
     * 角度都是展开的：越顶时绕着它转、又在空中转一圈半，「转」到落地是 730°，之后判错 / 挣开甩回去要从这里接
     */
    private static List<Key> bodyH2(MercyBeats.Lich beats) {
        int s1 = beats.stab(0), s2 = beats.stab(1), s3 = beats.stab(2);
        List<Key> b = new ArrayList<>();
        b.add(k(0, SINE, still().dist(H_START_DIST)));
        // 蹬之前往后坐一下
        b.add(k(s1 - 680, CURVE, m().ang(-0.59F).dist(1.21F).up(-0.03F).yaw(-0.36F).flip(0).roll(0)));
        b.add(k(s1 - 640, CURVE, m().ang(-0.77F).dist(1.23F).up(-0.05F).yaw(-0.55F).flip(0).roll(0)));
        b.add(k(s1 - 600, CURVE, m().ang(-0.45F).dist(1.2F).up(-0.06F).yaw(-0.22F).flip(0).roll(0)));
        // 一掠：往前趴 58°、离地 0.14 格平飞，从它左爪底下擦过它左侧，左脚落地绕着脚拧过来
        b.add(k(s1 - 580, CURVE, m().ang(-2.52F).dist(1.16F).up(-0.03F).yaw(-2.24F).flip(40.81F).roll(0)));
        b.add(k(s1 - 560, CURVE, m().ang(-2.11F).dist(1.1F).up(0.01F).yaw(-1.51F).flip(55.85F).roll(0)));
        b.add(k(s1 - 540, CURVE, m().ang(0.6F).dist(1.01F).up(0.05F).yaw(1.97F).flip(58).roll(0)));
        b.add(k(s1 - 520, CURVE, m().ang(4.22F).dist(0.89F).up(0.08F).yaw(6.87F).flip(58).roll(0)));
        b.add(k(s1 - 500, CURVE, m().ang(8.91F).dist(0.76F).up(0.1F).yaw(13.34F).flip(58).roll(0)));
        b.add(k(s1 - 480, CURVE, m().ang(14.94F).dist(0.61F).up(0.12F).yaw(21.55F).flip(58).roll(0)));
        b.add(k(s1 - 460, CURVE, m().ang(21.88F).dist(0.47F).up(0.13F).yaw(30.97F).flip(58).roll(0)));
        b.add(k(s1 - 440, CURVE, m().ang(29.36F).dist(0.35F).up(0.14F).yaw(41.05F).flip(58).roll(0)));
        b.add(k(s1 - 420, CURVE, m().ang(37.26F).dist(0.27F).up(0.14F).yaw(51.51F).flip(58).roll(0)));
        b.add(k(s1 - 400, CURVE, m().ang(45.39F).dist(0.21F).up(0.14F).yaw(61.98F).flip(58).roll(0)));
        b.add(k(s1 - 380, CURVE, m().ang(53.45F).dist(0.17F).up(0.13F).yaw(72.04F).flip(58).roll(0)));
        b.add(k(s1 - 360, CURVE, m().ang(61.17F).dist(0.16F).up(0.12F).yaw(81.29F).flip(58).roll(0)));
        b.add(k(s1 - 340, CURVE, m().ang(68.27F).dist(0.17F).up(0.1F).yaw(89.41F).flip(58).roll(0)));
        b.add(k(s1 - 320, CURVE, m().ang(74.57F).dist(0.19F).up(0.07F).yaw(96.24F).flip(58).roll(0)));
        b.add(k(s1 - 300, CURVE, m().ang(79.98F).dist(0.22F).up(0.04F).yaw(101.81F).flip(58).roll(0)));
        b.add(k(s1 - 280, CURVE, m().ang(84.44F).dist(0.26F).up(0.01F).yaw(104.8F).flip(32.67F).roll(0)));
        b.add(k(s1 - 260, CURVE, m().ang(87.95F).dist(0.29F).up(-0.03F).yaw(84.52F).flip(23.33F).roll(0)));
        b.add(k(s1 - 240, CURVE, m().ang(87.19F).dist(0.19F).up(0.01F).yaw(42.47F).flip(22).roll(0)));
        b.add(k(s1 - 220, CURVE, m().ang(86).dist(0.18F).up(-0.04F).yaw(17.48F).flip(5.5F).roll(0)));
        b.add(k(s1 - 200, CURVE, m().ang(85.94F).dist(0.18F).up(-0.08F).yaw(15.94F).flip(0).roll(0)));
        // 二掠：扑到它背后，右脚踩上后腰（往后仰 44°），蹬开往后弹，后空翻一圈落在它正后方
        b.add(k(s1 + 440, CURVE, m().ang(85.91F).dist(0.18F).up(-0.07F).yaw(15.91F).flip(0).roll(0)));
        b.add(k(s1 + 460, CURVE, m().ang(85.69F).dist(0.2F).up(-0.05F).yaw(15.69F).flip(0).roll(0)));
        b.add(k(s1 + 480, CURVE, m().ang(85.42F).dist(0.22F).up(-0.03F).yaw(15.42F).flip(0).roll(0)));
        b.add(k(s1 + 500, CURVE, m().ang(84.63F).dist(0.3F).up(0.05F).yaw(14.63F).flip(0).roll(0)));
        b.add(k(s1 + 520, CURVE, m().ang(82.33F).dist(0.57F).up(0.23F).yaw(8.74F).flip(-19.9F).roll(0)));
        b.add(k(s1 + 540, CURVE, m().ang(94.56F).dist(0.37F).up(0.42F).yaw(4.02F).flip(-32.66F).roll(0)));
        b.add(k(s1 + 560, CURVE, m().ang(105.45F).dist(0.17F).up(0.59F).yaw(-11.33F).flip(-39.87F).roll(0)));
        b.add(k(s1 + 580, CURVE, m().ang(114.51F).dist(-0.03F).up(0.73F).yaw(-25.18F).flip(-43.11F).roll(0)));
        b.add(k(s2 - 590, CURVE, m().ang(122.66F).dist(-0.23F).up(0.86F).yaw(-26.82F).flip(-43.97F).roll(0)));
        b.add(k(s2 - 570, CURVE, m().ang(130.34F).dist(-0.39F).up(0.97F).yaw(-19.66F).flip(-44.75F).roll(0)));
        b.add(k(s2 - 550, CURVE, m().ang(136.13F).dist(-0.47F).up(1.05F).yaw(-13.87F).flip(-46.25F).roll(0)));
        b.add(k(s2 - 530, CURVE, m().ang(138.79F).dist(-0.42F).up(1.12F).yaw(-11.21F).flip(-47.75F).roll(0)));
        b.add(k(s2 - 510, CURVE, m().ang(142.56F).dist(-0.18F).up(1.17F).yaw(-7.44F).flip(-49.25F).roll(0)));
        b.add(k(s2 - 490, CURVE, m().ang(145.05F).dist(0.07F).up(1.2F).yaw(-4.96F).flip(-53.24F).roll(0)));
        b.add(k(s2 - 470, CURVE, m().ang(147.02F).dist(0).up(1.21F).yaw(-3.19F).flip(-98.17F).roll(0)));
        b.add(k(s2 - 450, CURVE, m().ang(149.04F).dist(-0.06F).up(1.21F).yaw(-1.77F).flip(-138.56F).roll(0)));
        b.add(k(s2 - 430, CURVE, m().ang(151.06F).dist(-0.12F).up(1.18F).yaw(-0.82F).flip(-178.94F).roll(0)));
        b.add(k(s2 - 410, CURVE, m().ang(153.05F).dist(-0.17F).up(1.13F).yaw(-0.28F).flip(-217.81F).roll(0)));
        b.add(k(s2 - 390, CURVE, m().ang(154.98F).dist(-0.22F).up(1.06F).yaw(-0.02F).flip(-256.4F).roll(0)));
        b.add(k(s2 - 370, CURVE, m().ang(156.83F).dist(-0.26F).up(0.98F).yaw(0.16F).flip(-295).roll(0)));
        b.add(k(s2 - 350, CURVE, m().ang(158.56F).dist(-0.3F).up(0.87F).yaw(0.44F).flip(-331.32F).roll(0)));
        b.add(k(s2 - 330, CURVE, m().ang(160.13F).dist(-0.32F).up(0.75F).yaw(0.94F).flip(-343.67F).roll(0)));
        b.add(k(s2 - 310, CURVE, m().ang(161.49F).dist(-0.35F).up(0.6F).yaw(1.69F).flip(-346.77F).roll(0)));
        b.add(k(s2 - 290, CURVE, m().ang(162.61F).dist(-0.36F).up(0.44F).yaw(2.61F).flip(-355.18F).roll(0)));
        b.add(k(s2 - 270, CURVE, m().ang(163.43F).dist(-0.38F).up(0.25F).yaw(3.43F).flip(-358.96F).roll(0)));
        b.add(k(s2 - 250, CURVE, m().ang(163.93F).dist(-0.38F).up(0.05F).yaw(3.93F).flip(-359.96F).roll(0)));
        b.add(k(s2 - 230, CURVE, m().ang(164.04F).dist(-0.38F).up(-0.06F).yaw(4.04F).flip(-360).roll(0)));
        // 三掠：一蹬腾空 2.4 格，侧躺 64° 转一圈半，从它头顶越过去落到它右前方
        b.add(k(s2 + 230, CURVE, m().ang(163.94F).dist(-0.36F).up(-0.07F).yaw(3.94F).flip(-360).roll(0)));
        b.add(k(s2 + 250, CURVE, m().ang(163.83F).dist(-0.33F).up(-0.05F).yaw(3.83F).flip(-360).roll(0)));
        b.add(k(s2 + 270, CURVE, m().ang(163.85F).dist(-0.34F).up(-0.06F).yaw(3.85F).flip(-360).roll(0)));
        b.add(k(s2 + 290, CURVE, m().ang(163.6F).dist(-0.28F).up(0.37F).yaw(3.6F).flip(-347.33F).roll(0)));
        b.add(k(s2 + 310, CURVE, m().ang(165.42F).dist(-0.24F).up(0.76F).yaw(6.45F).flip(-342.67F).roll(21.12F)));
        b.add(k(s2 + 330, CURVE, m().ang(165.19F).dist(-0.26F).up(1.1F).yaw(14.15F).flip(-342).roll(48.38F)));
        b.add(k(s2 + 350, CURVE, m().ang(167.58F).dist(-0.33F).up(1.41F).yaw(17.74F).flip(-342.08F).roll(60.62F)));
        b.add(k(s2 + 370, CURVE, m().ang(176.55F).dist(-0.44F).up(1.67F).yaw(30.48F).flip(-342.32F).roll(63.88F)));
        b.add(k(s2 + 380, CURVE, m().ang(182.43F).dist(-0.51F).up(1.79F).yaw(41.29F).flip(-342.5F).roll(64)));
        b.add(k(s2 + 390, CURVE, m().ang(171.95F).dist(-0.7F).up(1.9F).yaw(38.42F).flip(-342.71F).roll(64)));
        b.add(k(s2 + 400, CURVE, m().ang(175.4F).dist(-0.91F).up(2).yaw(52.43F).flip(-342.96F).roll(64)));
        b.add(k(s2 + 410, CURVE, m().ang(195.23F).dist(-0.99F).up(2.09F).yaw(85.96F).flip(-343.24F).roll(64)));
        b.add(k(s2 + 420, CURVE, m().ang(229.27F).dist(-1.02F).up(2.17F).yaw(136.87F).flip(-343.55F).roll(64)));
        b.add(k(s2 + 430, CURVE, m().ang(259.87F).dist(-0.94F).up(2.23F).yaw(187.48F).flip(-343.89F).roll(64)));
        b.add(k(s2 + 440, CURVE, m().ang(272.9F).dist(-0.77F).up(2.29F).yaw(223.5F).flip(-344.25F).roll(64)));
        b.add(k(s2 + 450, CURVE, m().ang(274.8F).dist(-0.59F).up(2.34F).yaw(251.14F).flip(-344.63F).roll(64)));
        b.add(k(s2 + 460, CURVE, m().ang(271.77F).dist(-0.41F).up(2.38F).yaw(276.31F).flip(-345.03F).roll(64)));
        b.add(k(s2 + 470, CURVE, m().ang(266.46F).dist(-0.28F).up(2.41F).yaw(301.29F).flip(-345.44F).roll(64)));
        b.add(k(s2 + 480, CURVE, m().ang(260.27F).dist(-0.2F).up(2.43F).yaw(327.06F).flip(-345.86F).roll(64)));
        b.add(k(s2 + 490, CURVE, m().ang(254.28F).dist(-0.21F).up(2.44F).yaw(354.26F).flip(-346.29F).roll(64)));
        b.add(k(s2 + 500, CURVE, m().ang(250.21F).dist(-0.28F).up(2.44F).yaw(384.12F).flip(-346.71F).roll(64)));
        b.add(k(s2 + 510, CURVE, m().ang(250.28F).dist(-0.4F).up(2.43F).yaw(418.38F).flip(-347.14F).roll(64)));
        b.add(k(s2 + 520, CURVE, m().ang(257.18F).dist(-0.51F).up(2.41F).yaw(459.2F).flip(-347.56F).roll(64)));
        b.add(k(s2 + 530, CURVE, m().ang(269.87F).dist(-0.55F).up(2.38F).yaw(505.08F).flip(-347.97F).roll(64)));
        b.add(k(s3 - 530, CURVE, m().ang(281.75F).dist(-0.47F).up(2.34F).yaw(548.92F).flip(-348.37F).roll(64)));
        b.add(k(s3 - 520, CURVE, m().ang(287.86F).dist(-0.32F).up(2.29F).yaw(585.32F).flip(-348.75F).roll(64)));
        b.add(k(s3 - 510, CURVE, m().ang(288.82F).dist(-0.17F).up(2.23F).yaw(614.48F).flip(-349.11F).roll(64)));
        b.add(k(s3 - 500, CURVE, m().ang(287.45F).dist(-0.04F).up(2.16F).yaw(638.85F).flip(-349.45F).roll(64)));
        b.add(k(s3 - 490, CURVE, m().ang(285.34F).dist(0.05F).up(2.08F).yaw(659.73F).flip(-349.76F).roll(64)));
        b.add(k(s3 - 480, CURVE, m().ang(283.26F).dist(0.11F).up(1.99F).yaw(677.65F).flip(-350.04F).roll(64)));
        b.add(k(s3 - 460, CURVE, m().ang(280.67F).dist(0.17F).up(1.79F).yaw(705.64F).flip(-350.5F).roll(56.51F)));
        b.add(k(s3 - 440, CURVE, m().ang(279.6F).dist(0.2F).up(1.54F).yaw(722.74F).flip(-350.82F).roll(37.56F)));
        b.add(k(s3 - 420, CURVE, m().ang(280.43F).dist(0.22F).up(1.25F).yaw(731.21F).flip(-350.98F).roll(16)));
        b.add(k(s3 - 400, CURVE, m().ang(282.01F).dist(0.24F).up(0.93F).yaw(734.01F).flip(-354.79F).roll(1.93F)));
        b.add(k(s3 - 380, CURVE, m().ang(283.04F).dist(0.24F).up(0.56F).yaw(735.04F).flip(-358.88F).roll(0)));
        b.add(k(s3 - 360, CURVE, m().ang(280.99F).dist(0.14F).up(0.15F).yaw(732.99F).flip(-359.96F).roll(0)));
        b.add(k(s3 - 340, CURVE, m().ang(278.85F).dist(0.2F).up(-0.06F).yaw(730.85F).flip(-360).roll(0)));
        b.add(k(s3 - 320, CURVE, m().ang(278.85F).dist(0.2F).up(-0.08F).yaw(730.85F).flip(-360).roll(0)));
        // 收势：原地小跳转身 180° 背对它
        b.add(k(s3 + 320, CURVE, m().ang(278.83F).dist(0.2F).up(-0.06F).yaw(730.83F).flip(-360).roll(0)));
        b.add(k(s3 + 340, CURVE, m().ang(278.25F).dist(0.28F).up(0.01F).yaw(730.25F).flip(-360).roll(0)));
        b.add(k(s3 + 360, CURVE, m().ang(278.08F).dist(0.31F).up(-0.04F).yaw(730.08F).flip(-360).roll(0)));
        b.add(k(s3 + 380, CURVE, m().ang(277.81F).dist(0.35F).up(0.09F).yaw(729.81F).flip(-360).roll(0)));
        b.add(k(s3 + 400, CURVE, m().ang(277.9F).dist(0.35F).up(0.15F).yaw(728.99F).flip(-360).roll(0)));
        b.add(k(s3 + 420, CURVE, m().ang(278.09F).dist(0.37F).up(0.18F).yaw(711.46F).flip(-360).roll(0)));
        b.add(k(s3 + 440, CURVE, m().ang(278.25F).dist(0.4F).up(0.2F).yaw(667.86F).flip(-360).roll(0)));
        b.add(k(s3 + 460, CURVE, m().ang(278.38F).dist(0.42F).up(0.2F).yaw(612.77F).flip(-360).roll(0)));
        b.add(k(s3 + 480, CURVE, m().ang(278.49F).dist(0.44F).up(0.18F).yaw(569.12F).flip(-360).roll(0)));
        b.add(k(s3 + 500, CURVE, m().ang(278.57F).dist(0.45F).up(0.15F).yaw(551.49F).flip(-360).roll(0)));
        b.add(k(s3 + 520, CURVE, m().ang(278.65F).dist(0.46F).up(0.09F).yaw(550.65F).flip(-360).roll(0)));
        b.add(k(s3 + 540, CURVE, m().ang(278.68F).dist(0.45F).up(0.06F).yaw(550.68F).flip(-360).roll(0)));
        return b;
    }

    // ==================== 感化收尾「背身而去」 ====================

    /**
     * 感化收尾往哪走：{@code bearing} = 整段绕目标转多少度（0 是照原样从站位往后跃、背对它走开），{@code hop} = 后跃跃出
     * 几成，{@code walk} = 走开那几步走出几成。客户端按地形挑（选完感化时查，见 {@code MercyClient}），整身轨道和机位都按它摆
     */
    @Desugar record ConvertRoom(float bearing, float hop, float walk) {
        static final ConvertRoom FULL = new ConvertRoom(0.0F, 1.0F, 1.0F);
    }

    /**
     * 候选里人站的位置（目标坐标：x 它左手边、z 它前方，格）和朝向（0 朝 +z）。后跃落在候选开场的站位，
     * 之后重心压左脚、以左脚为轴转过身，右脚落在前方，接着三步走开（候选里这一段是匀速的）
     */
    private static final float CV_X0 = 0.28F, CV_Z0 = 2.70F, CV_FACE0 = 174.1F;
    private static final float CV_SHIFT_X = 0.265F, CV_SHIFT_Z = 2.551F;
    private static final float CV_TURN_X = 0.001F, CV_TURN_Z = 2.794F, CV_FACE1 = 368.0F;
    private static final float CV_END_X = -0.172F, CV_END_Z = 4.032F;
    /** 回头时髋跟着转多少（上身再拧 30°、头转到 75°） */
    private static final float CV_LOOK_HIP = 20.0F;

    /** 候选坐标里的一点按这一场的走法挪过去，写成整身一行（相对站位） */
    private static Move cvAt(MercyVariant v, ConvertRoom room, float x, float z, float face, boolean afterTurn) {
        if (afterTurn) {
            x = CV_TURN_X + (x - CV_TURN_X) * room.walk();
            z = CV_TURN_Z + (z - CV_TURN_Z) * room.walk();
        }
        // 后跃不跃满：整条往目标那边收
        z -= (1.0F - room.hop()) * (CV_Z0 - v.standDist);
        double ang = Math.toDegrees(Math.atan2(x, z));
        double r = Math.sqrt(x * x + z * z);
        // 面向目标时的朝向（候选的写法：0 朝 +z、往 −x 转是正）；转身要转过 180°，「转」不折回 ±180，免得插值往回绕
        double toward = 180.0D - ang;
        return m().ang((float) ang + room.bearing()).dist((float) r - v.standDist).yaw(face - (float) toward)
                .up(0).flip(0).roll(0);
    }

    /**
     * 整身：拔刀那一下往后一扯，蹲下蹬地往后跃开（身子后仰、离地 0.4 格），落在候选的站位上蹲住；
     * 之后重心压到左脚、绕左脚转过身、三步走开、停住，回头时髋跟着转过来一点，雾散了再转回去。走开是真走，本地处决者
     * 跟着整身轨道挪，到交还时人就在走到的地方
     */
    private static void convertBody(List<Key> b, MercyVariant v, MercyBeats.Lich lb, ConvertRoom room) {
        Move land = cvAt(v, room, CV_X0, CV_Z0, CV_FACE0, false);
        float landDist = land.v[B_DIST];
        float landAng = land.v[B_ANG];
        b.add(k(lb.convertYank, CURVE, m().dist(0.05F)));
        b.add(k(lb.convertHop, ANTIC, m().dist(0.1F).up(-0.08F)));
        b.add(k(lb.convertHop + 110, CURVE, m().ang(landAng * 0.35F).dist(landDist * 0.45F).up(0.42F).flip(-14)));
        b.add(k(lb.convertLand - 50, CURVE, m().ang(landAng * 0.9F).dist(landDist * 0.92F).up(0.14F).flip(-5)));
        b.add(k(lb.convertLand, IN, land.up(-0.09F)));
        b.add(k(lb.convertLand + 130, CURVE, m().up(0)));
        b.add(k(lb.convertPivot - 160, CURVE, cvAt(v, room, CV_X0, CV_Z0, CV_FACE0, false)));
        b.add(k(lb.convertPivot, CURVE, cvAt(v, room, CV_SHIFT_X, CV_SHIFT_Z, CV_FACE0, false)));
        // 绕左脚转：转到后半段身子往新的前方挪
        int turnEnd = lb.convertStep(0);
        for (int i = 1; i <= 4; i++) {
            float u = i / 4.0F;
            float e = u * u * (3.0F - 2.0F * u);
            float x = CV_SHIFT_X + (CV_TURN_X - CV_SHIFT_X) * e;
            float z = CV_SHIFT_Z + (CV_TURN_Z - CV_SHIFT_Z) * e * e;
            b.add(k(lb.convertPivot + (turnEnd - lb.convertPivot) * i / 4, CURVE,
                    cvAt(v, room, x, z, CV_FACE0 + (CV_FACE1 - CV_FACE0) * e, false)));
        }
        // 匀速走开，最后半步收住
        int n = lb.convertStepCount();
        int stop = lb.convertStep(n - 2) + 120;
        for (int i = 1; i < n; i++) {
            boolean lastStep = i == n - 1;
            int t = lastStep ? stop : lb.convertStep(i);
            float u = (t - turnEnd) / (float) (stop - turnEnd);
            b.add(k(t, lastStep ? DECEL : CURVE, cvAt(v, room, CV_TURN_X + (CV_END_X - CV_TURN_X) * u,
                    CV_TURN_Z + (CV_END_Z - CV_TURN_Z) * u, CV_FACE1, true)));
        }
        Move end = cvAt(v, room, CV_END_X, CV_END_Z, CV_FACE1, true);
        b.add(k(lb.convertLook, CURVE, end));
        b.add(k(lb.convertLook + 340, CURVE, m().yaw(end.v[B_YAW] + CV_LOOK_HIP)));
        b.add(k(lb.convertMist + 900, CURVE, m()));
        b.add(k(lb.convertMist + 1340, CURVE, m().yaw(end.v[B_YAW])));
    }

    /** 一只脚迈出去：先往后提、过髋下、往前送，落地。腿模型不会弯，摆角照候选的大腿角减一半膝角 */
    private static void cvSwing(List<Key> out, boolean right, int t0, int t1, float to) {
        int d = t1 - t0;
        float fwd = to > 0.0F ? to + 8.0F : 10.0F;
        out.add(k(t0 + d / 5, CURVE, right ? p().legs(-34, NA) : p().legs(NA, -34)));
        out.add(k(t0 + d * 2 / 5, CURVE, right ? p().legs(-6, NA) : p().legs(NA, -6)));
        out.add(k(t0 + d * 7 / 10, CURVE, right ? p().legs(fwd, NA) : p().legs(NA, fwd)));
        out.add(k(t1, IN, right ? p().legs(to, NA) : p().legs(NA, to)));
    }

    /**
     * 上身：特写那一刻刀插在它胸口。往前一送、猛地拔出来（左手推它的肩借力），蹲下蹬地往后跃，空中收腿，落地蹲住；
     * 前臂往上一抬、往下一甩，刀弹回腕里。重心压左脚、转身、三步走开（手脚交替摆，肩反着拧），收脚停住、膝软一下；
     * 停稳后回头看它，上身往那边拧 30°，雾散了再转回去
     */
    private static void convertPose(List<Key> out, MercyBeats.Lich lb) {
        out.add(k(lb.convertYank - 70, ANTIC, p().tw(16).ln(4).sq(0.2F).r(84, 12, 0).pull(-1).l(118, -4, 0)));
        out.add(k(lb.convertYank, OUT, p().tw(-26).ln(-12).sq(0.15F).sh(-1).r(36, -42, -12).aim(0).pull(4)
                .l(100, 12, 0).legs(-6, 8).hd(-8, 0)));
        out.add(k(lb.convertHop, ANTIC, p().tw(-18).ln(16).sq(0.65F).sh(0).r(48, -52, 18).pull(2).l(64, -10, 0)
                .legs(-20, 26).hd(2, 0)));
        out.add(k(lb.convertHop + 110, OUT, p().tw(-6).ln(-16).sq(0).sh(-1).r(72, -62, 30).pull(0).l(84, -40, 0)
                .legs(34, 52).hd(-10, 0)));
        out.add(k(lb.convertLand - 40, CURVE, p().tw(-8).ln(4).sq(0.2F).r(60, -56, 26).l(60, -30, 0).legs(14, 24)
                .hd(-2, 0)));
        out.add(k(lb.convertLand, IN, p().tw(-10).ln(22).sq(0.8F).sh(0).r(40, -50, 20).l(40, -20, 0).legs(-24, 30)
                .hd(4, 0)));
        // 收刀：前臂往上一抬，往下一甩
        out.add(k(lb.convertSnap - 120, CURVE, p().tw(-8).ln(12).sq(0.45F).r(78, -30, 0).l(30, -18, 0).legs(-12, 16)
                .hd(2, 0)));
        out.add(k(lb.convertSnap + 60, OUT, p().tw(-4).ln(6).sq(0.15F).r(-8, -42, 6).legs(-6, 8).hd(0, 0)));
        out.add(k(lb.convertSnap + 150, CURVE, p().ln(5).sq(0).r(14, -30, 0).l(22, -15, 0).legs(-2, 2)));
        // 重心压到左脚：右腿往后伸直，上身直起来
        int pivot = lb.convertPivot;
        out.add(k(pivot - 160, CURVE, p().tw(-2).ln(4).l(26, -18, 0)));
        out.add(k(pivot, CURVE, p().tw(0).ln(3).legs(-22, 0).l(12, -12, 0)));
        // 转身：右脚绕过来落在前方（第一步），肩先往右多拧一点
        int d = lb.convertStep(0) - pivot;
        out.add(k(pivot + d / 5, CURVE, p().legs(-34, NA).tw(6)));
        out.add(k(pivot + d * 2 / 5, CURVE, p().legs(-6, NA).tw(10).l(26, -12, 0).r(-14, -30, 0)));
        out.add(k(pivot + d * 7 / 10, CURVE, p().legs(29, NA).tw(2)));
        out.add(k(lb.convertStep(0), IN, p().legs(21, 0).tw(-5)));
        // 走：支撑的那条腿从身前转到身后，迈的那条照 cvSwing；手和对侧的腿一起往前
        boolean right = false;
        int n = lb.convertStepCount();
        for (int i = 1; i < n; i++) {
            int t0 = lb.convertStep(i - 1), t1 = lb.convertStep(i);
            boolean lastStep = i == n - 1;
            float other = lastStep ? 0.0F : -21.0F;
            // 迈的那条腿 t0 时在身后（上一步落地时的支撑腿），支撑腿从身前（刚落地）往后转
            cvSwing(out, right, t0, t1, lastStep ? 0.0F : 21.0F);
            int mid = (t0 + t1) / 2;
            Row r = right ? p().legs(NA, (21.0F + other) * 0.5F) : p().legs((21.0F + other) * 0.5F, NA);
            if (!lastStep) {
                r = right ? r.l(26, -12, 0).r(-14, -30, 0).tw(-5) : r.l(-12, -12, 0).r(22, -30, 0).tw(5);
            }
            out.add(k(mid, CURVE, r));
            out.add(k(t1 + 1, CURVE, right ? p().legs(NA, other) : p().legs(other, NA)));
            right = !right;
        }
        // 停住：两手垂回身侧，膝软一下再站直
        int stop = lb.convertStep(n - 1);
        out.add(k(stop + 40, CURVE, p().tw(0).ln(3).sq(0).l(10, -10, 0).r(8, -30, 0).legs(0, 0).hd(2, 0)));
        out.add(k(stop + 150, IN, p().sq(0.28F).ln(6)));
        out.add(k(stop + 330, CURVE, p().sq(0).ln(2).hd(0, 0)));
        // 回头
        out.add(k(lb.convertLook, CURVE, p().tw(0)));
        out.add(k(lb.convertLook + 320, CURVE, p().tw(-30).hd(-3, -3).sh(-0.3F).l(22, 4, 8)));
        out.add(k(lb.convertBow + 270, CURVE, p().tw(-30).hd(10, 0).l(33, 13, 12)));
        out.add(k(lb.convertMist + 140, CURVE, p().tw(-28).hd(2, -2).l(17, -9, 0)));
        out.add(k(lb.convertMist + 900, CURVE, p().tw(-26).hd(2, 0).l(10, -10, 0)));
        out.add(k(lb.convertMist + 1340, CURVE, p().tw(-2).hd(0, 0).sh(0)));
        out.add(k(lb.convertEnd, CURVE, p().tw(0)));
    }

    private static final Body FIT = new Body();

    /**
     * 这条感化收尾的路线放不放得下：每 40 ms 一点，处决者的站立碰撞箱不碰方块、离站位水平不超过 {@code reach} 格，
     * 落地以后脚下有地。只换一下 {@code e.pose} 来取整身位置，查完换回去
     */
    static boolean convertFits(MercyClient.Exec e, Track tr, World level, Entity who, double reach) {
        MercyBeats.Lich lb = MercyBeats.lich(e.variant);
        Track saved = e.pose;
        e.pose = tr;
        try {
            for (int t = lb.closeup; t < e.handbackMs; t += 40) {
                if (!body(e, t, FIT)) {
                    continue;
                }
                double dx = FIT.x - e.pe.x, dz = FIT.z - e.pe.z;
                if (dx * dx + dz * dz > reach * reach) {
                    return false;
                }
                double y = Math.max(FIT.y, e.pe.y);
                if (!noCollision(level, who, standingBox(who, FIT.x, y + 0.02D, FIT.z).shrink(0.04D))) {
                    return false;
                }
                if (t >= lb.convertLand && FIT.y - e.pe.y < 0.05D && noCollision(level, who,
                        new AxisAlignedBB(FIT.x - 0.2D, y - 0.4D, FIT.z - 0.2D, FIT.x + 0.2D, y - 0.02D, FIT.z + 0.2D))) {
                    return false;
                }
            }
            return true;
        } finally {
            e.pose = saved;
        }
    }

    // 1.12.2 没有按姿势取的尺寸：玩家站着固定 0.6 × 1.8，别的实体就是它自己的宽高
    private static AxisAlignedBB standingBox(Entity who, double x, double y, double z) {
        boolean player = who instanceof EntityPlayer;
        double hw = (player ? 0.6D : who.width) / 2.0D;
        double h = player ? 1.8D : who.height;
        return new AxisAlignedBB(x - hw, y, z - hw, x + hw, y + h, z + hw);
    }

    private static boolean noCollision(World level, Entity who, AxisAlignedBB box) {
        return level.getCollisionBoxes(who, box).isEmpty();
    }

    /** 头看向目标的权重：转身时先转开，走路时朝前，停稳以后回头，雾散了再转回去 */
    private static MercyCurve.Keys convertLook(MercyBeats.Lich lb) {
        int[][] rows = {{0, 100}, {lb.convertPivot - 40, 100}, {lb.convertPivot + 260, 0}, {lb.convertLook, 0},
                {lb.convertLook + 260, 100}, {lb.convertMist + 900, 100}, {lb.convertMist + 1260, 0}};
        int n = rows.length;
        int[] t = new int[n];
        int[] start = new int[n];
        int[] mode = new int[n];
        float[][] v = new float[n][1];
        for (int i = 0; i < n; i++) {
            t[i] = rows[i][0];
            start[i] = -1;
            mode[i] = SINE;
            v[i][0] = rows[i][1] / 100.0F;
        }
        return new MercyCurve.Keys(t, start, mode, v);
    }

    /**
     * 奴仆前三套的脚下：都不到 0.25 格，只压重心。出刀前往后让一点，刺入送过去，拧刀时稍往回松，推开 / 蹬开那一下
     * 往后坐过头 0.05 格再站回站位
     */
    private static List<Key> bodyThrall(int s, float reach, int back) {
        List<Key> b = startedBody();
        b.add(k(s - 90, CURVE, m().dist(0.06F).up(-0.01F)));
        b.add(k(s, ANTIC, m().dist(-reach).up(-0.05F)));
        b.add(k(s + 80, CURVE, m().dist(-reach - 0.04F)));
        b.add(k(s + 300, CURVE, m().dist(-reach - 0.02F).up(-0.03F)));
        b.add(k(back - 120, CURVE, m().dist(-reach + 0.03F).up(-0.03F)));
        b.add(k(back, IN, m().dist(0.05F).up(0)));
        b.add(k(back + 220, CURVE, m().dist(0)));
        return b;
    }

    /**
     * 穿胸绕背：捅进去，拔刀时压低 0.08 格蹬出去，贴着它翻滚半圈（最高离地 0.3 格），落在身后。
     * 翻滚这几帧都用 CURVE；最后一帧就是落地，服务端在这之后才把站位换过去，时刻别动
     */
    private static List<Key> bodyT4() {
        int s = MercyVariant.THRALL_4.stabMs(0);
        List<Key> b = startedBody();
        b.add(k(s - 90, CURVE, m().dist(0.06F).up(-0.01F)));
        b.add(k(s, ANTIC, m().dist(-0.22F).up(-0.05F)));
        b.add(k(s + 80, CURVE, m().dist(-0.26F)));
        // 拔刀时人先往后让：它被带着往前一栽，人不让开第一人称会贴到它脸上
        b.add(k(s + 190, CURVE, m().ang(0).dist(0.02F).up(0).yaw(0).flip(0)));
        b.add(k(s + 270, CURVE, m().ang(10).dist(0.1F).up(-0.08F).yaw(35)));
        b.add(k(s + 360, CURVE, m().ang(42).dist(0.2F).up(0.22F).yaw(80).flip(45)));
        b.add(k(s + 500, CURVE, m().ang(95).dist(0.24F).up(0.3F).flip(180)));
        b.add(k(s + 620, CURVE, m().ang(138).dist(0.2F).up(0.18F).flip(310)));
        b.add(k(s + 740, CURVE, m().ang(174).dist(0.06F).up(-0.04F).yaw(30).flip(360)));
        b.add(k(MercyBeats.thrall(MercyVariant.THRALL_4).land, CURVE, m().ang(180).dist(0).up(0).yaw(0)));
        return b;
    }

    /**
     * 飞跃下刺：从站位直直翻过它头顶，落在身后，再转回来看着它倒下
     *
     * <p>目标小一号时整条弧压低：头朝下那一刻刀尖在整身位置下方约 {@link #T5_TIP_DROP} 格，要刀尖跟着它的后颈按
     * {@code scale} 缩，跳起的高度就得缩成 {@code scale + (1 − scale) × 0.6 / 2.2}（2.2 是最高点）</p>
     */
    private static List<Key> bodyT5(float scale) {
        float across = -MercyVariant.THRALL_5.standDist;
        float h = scale + (1.0F - scale) * T5_TIP_DROP / T5_APEX;
        List<Key> b = startedBody();
        // 起跳前往下一蹲；空中这几帧都用 CURVE，翻到一半不停
        b.add(k(120, CURVE, m().dist(0.15F).up(-0.06F)));
        b.add(k(280, CURVE, m().dist(across * 0.24F).up(0.55F * h).flip(30)));
        b.add(k(560, CURVE, m().dist(across * 0.5F).up(1.85F * h).flip(130)));
        // 正好翻到头朝下，手臂朝下对着它的后颈（它面向处决者，后颈在中轴偏处决者这一侧）
        b.add(k(800, CURVE, m().dist(across * 0.72F).up(T5_APEX * h).flip(190)));
        b.add(k(1040, CURVE, m().dist(across * 1.3F).up(1.6F * h).flip(268)));
        b.add(k(1280, IN, m().dist(across * 1.92F).up(0).flip(360)));
        b.add(k(1340, DECEL, m().dist(across * 2.0F).up(-0.05F)));
        b.add(k(1380, CURVE, m().up(0)));
        b.add(k(MercyBeats.thrall(MercyVariant.THRALL_5).land, 1380, OUT, m().yaw(180)));
        return b;
    }

    private static List<Key> bodyOf(MercyVariant v, float scale) {
        return switch (v) {
            case LICH_A -> bodyA2(MercyBeats.lich(v));
            case LICH_B -> bodyB2(MercyBeats.lich(v));
            case LICH_C -> bodyC2(MercyBeats.lich(v));
            case LICH_D -> bodyD2(MercyBeats.lich(v));
            case LICH_E -> bodyE2(MercyBeats.lich(v));
            case LICH_F -> bodyF2(MercyBeats.lich(v));
            case LICH_G -> bodyG2(MercyBeats.lich(v));
            case LICH_H -> bodyH2(MercyBeats.lich(v));
            case THRALL_1 -> bodyThrall(v.stabMs(0), 0.2F, 1440);
            case THRALL_2 -> bodyThrall(v.stabMs(0), 0.18F, 1500);
            case THRALL_3 -> bodyThrall(v.stabMs(0), 0.12F, 1530);
            case THRALL_4 -> bodyT4();
            case THRALL_5 -> bodyT5(scale);
        };
    }

    /**
     * 被挣开：甩回站位外 {@code push} 格（判错 1.5、挣开站起 1.0，服务端同时把人推到那里）。人不在站位上时是整个人
     * 被甩出去翻一圈：踏背下刺在背上被掀下来往后翻；在它正面被一把抡起来，从它头顶甩回站位那一侧（沿着中轴越过它，
     * 所以「距」是负的）
     */
    private static void thrown(List<Key> body, MercyVariant v, int lastK, int t0, float push) {
        if (v == MercyVariant.LICH_E && lastK == 2) {
            // 先被掀离它的后背（它马上要站起来，人不能还压在它身上），再往后翻一圈落地；上背那个前空翻停在 360，从那往回翻
            body.add(k(t0 + 150, OUT, m().dist(0.3F).up(E_BACK_UP + 0.6F).flip(210)));
            body.add(k(t0 + 440, IN, m().dist(push).up(0).flip(0)));
        } else if (v == MercyVariant.LICH_E && lastK == 3) {
            float across = -2.0F * v.standDist - push;
            body.add(k(t0 + 200, OUT, m().dist(-v.standDist - 0.1F).up(E_BACK_UP + 1.0F).yaw(90).flip(160)));
            body.add(k(t0 + 480, IN, m().dist(across).up(0).yaw(180).flip(360)));
        } else if (v == MercyVariant.LICH_F) {
            // 人在它右后方 / 右手边：被它一甩，从它右手边外侧往后空翻一圈，落回站位外
            // 两帧都走单调三次，一圈翻下来中间不停；用 OUT / IN 会在倒立那一下停住一百多毫秒
            float a = lastK == 3 ? -45.0F : -70.0F;
            body.add(k(t0 + 180, CURVE, m().ang(a).dist(lastK == 3 ? 1.0F : 1.1F).up(0.85F).yaw(-35).flip(-170)));
            body.add(k(t0 + 460, CURVE, m().ang(0).dist(push).up(0).yaw(0).flip(-360)));
        } else if (v == MercyVariant.LICH_G) {
            // 被它一甩往后空翻一圈落回站位外：右后方、右前方的从它右手边外侧甩回来，左后方的从左手边；
            // 前滚过的翻转停在 360、侧翻过的倾停在 −360，从那里接着算
            float flip0 = lastK == 3 ? 360.0F : 0.0F;
            float a = lastK == 1 ? -80.0F : lastK == 2 ? -290.0F : -45.0F;
            float a1 = lastK == 2 ? -360.0F : 0.0F;
            body.add(k(t0 + 180, OUT, m().ang(a).dist(lastK == 3 ? 1.0F : 1.1F).up(0.85F).yaw(-35).flip(flip0 - 170)));
            body.add(k(t0 + 460, IN, m().ang(a1).dist(push).up(0).yaw(0).flip(flip0 - 360)));
        } else if (v == MercyVariant.LICH_H) {
            // 一掠后在它左手边、二掠后在它背后（后空翻过，翻是 −360）、三掠后在它右前方（绕过 280°、转过 730°，翻也是 −360）：
            // 都被它一甩，往后空翻一圈落回站位外。背后那一下从它左手边绕回来，不从它身子里穿过去
            if (lastK == 1) {
                body.add(k(t0 + 180, OUT, m().ang(45).dist(0.9F).up(0.85F).yaw(10).flip(-170)));
                body.add(k(t0 + 460, IN, m().ang(0).dist(push).up(0).yaw(0).flip(-360)));
            } else if (lastK == 2) {
                body.add(k(t0 + 200, OUT, m().ang(95).dist(0.8F).up(1.0F).yaw(0).flip(-530)));
                body.add(k(t0 + 480, IN, m().ang(0).dist(push).up(0).yaw(0).flip(-720)));
            } else {
                body.add(k(t0 + 180, OUT, m().ang(320).dist(0.9F).up(0.85F).yaw(725).flip(-530)));
                body.add(k(t0 + 460, IN, m().ang(360).dist(push).up(0).yaw(720).flip(-720)));
            }
        } else if (v == MercyVariant.LICH_D && lastK == 3) {
            // 从它背后往镜头另一侧甩回去（ang 走 180 → 360），走镜头这一侧会擦着镜头飞过去
            body.add(k(t0 + 200, OUT, m().ang(265).dist(0.6F).up(1.1F).yaw(-170).flip(150)));
            body.add(k(t0 + 460, IN, m().ang(360).dist(push).up(0).yaw(-360).flip(360)));
        } else {
            body.add(k(t0 + 300, OUT, m().dist(push).up(0)));
        }
    }

    /** 套路表里到 {@code until} 为止的帧（之后是下一刀的蓄力，这一场不演了） */
    private static void cutAfter(List<Key> from, List<Key> to, int until) {
        for (Key key : from) {
            if (key.t <= until) {
                to.add(key);
            }
        }
    }

    /**
     * 第三击成功后，跟着目标屈膝的动作绕回正面。保留命中和第一段余势，转身时沿用已翻过的整圈，
     * 到站位后才把角度归零。这里的位移仅用于绘制，服务端站位不变。
     */
    private static void toVerdict(List<Key> table, List<Key> moves, List<Key> out, List<Key> body,
                                  MercyBeats.Lich lb, MercyVariant variant) {
        int s = lb.stab(2);
        cutAfter(table, out, s + 90);
        cutAfter(moves, body, s + 90);
        if (body.get(body.size() - 1).t < s) {
            // 折翼等三套的落地靠长段插值。先从原轨道取命中位置，再接回身，否则下一帧会提前牵动手腕。
            MercyCurve.Keys path = curveOf(resolve(moves), BN);
            for (int t = s; t <= s + 90; t += 90) {
                float[] at = new float[BN];
                for (int i = 0; i < BN; i++) at[i] = path.sample(i, t);
                body.add(new Key(t, -1, CURVE, at));
            }
        }
        Key[] lead = resolve(body);
        float[] last = lead[lead.length - 1].v;
        float angle = last[B_ANG];
        float home = Math.round(angle / 360.0F) * 360.0F;
        if (variant == MercyVariant.LICH_E) home = 0;
        float straight = Math.round(last[B_YAW] / 360.0F) * 360.0F;
        boolean circle = Math.abs(home - angle) > 30;
        float side = home > angle ? 1 : -1;
        float reach = (circle ? 1.76F : 1.47F) - variant.standDist;
        body.add(k(s + 260, CURVE, m().ang(Mth.lerp(0.06F, angle, home)).dist(reach * 0.58F)
                .up(-0.02F).yaw(straight + (circle ? 22 * side : -7))));
        body.add(k(s + 495, CURVE, m().ang(Mth.lerp(0.32F, angle, home)).dist(reach).up(0.055F)
                .yaw(straight + (circle ? 47 * side : 0))));
        body.add(k(s + 690, CURVE, m().ang(Mth.lerp(0.59F, angle, home)).dist(reach).up(-0.035F)));
        body.add(k(s + 905, CURVE, m().ang(Mth.lerp(0.87F, angle, home)).dist(reach * 0.87F).up(0.045F)
                .yaw(straight + (circle ? 19 * side : 4))));
        body.add(k(s + 1140, CURVE, m().ang(home).dist(0.12F).up(-0.03F).yaw(straight)));
        body.add(k(s + 1370, DECEL, m().dist(0).up(0)));
        body.add(k(lb.closeup, SNAP, still()));

        out.add(k(s + 225, DECEL, p().tw(-20).ln(10).sq(0.32F).sh(-1.3F).r(46, -39, -32).aim(0)
                .pull(2).l(78, 4, 12).grip(0).reach(0).legs(-21, 27).hd(-2, 4)));
        out.add(k(s + 380, CURVE, p().tw(-11).ln(13).sq(0.18F).r(36, -47, -4).pull(0)
                .l(44, -16, 4).legs(17, -19).hd(-4, 2)));
        out.add(k(s + 525, CURVE, p().tw(8).ln(8).sh(0).r(46, -14, 9).l(24, -15, 0).legs(6, 5)));
        out.add(k(s + 690, CURVE, p().tw(-12).ln(17).sq(0.42F).r(24, -41, -8)
                .l(60, 7, 6).legs(-22, 25).hd(5, 0)));
        out.add(k(s + 900, CURVE, p().tw(-5).ln(10).sq(0.15F).r(43, -17, 18)
                .l(52, 4, 0).legs(18, -19).hd(1, 3)));
        out.add(k(s + 1130, DECEL, p().tw(-15).ln(16).sq(0.34F).r(63, -11, -24)
                .pull(2.5F).l(92, 2, 8).legs(-18, 23).hd(5, 0)));
        out.add(k(s + 1370, CURVE, closeup(variant).tw(-8).ln(9).r(79, 9, -34).pull(2.4F).hd(-2, -4)));
        out.add(k(s + 1660, DECEL, closeup(variant)));
    }

    private static Anchors anchorsOf(MercyVariant v) {
        return switch (v) {
            case LICH_A -> ANCHOR_A;
            case LICH_B -> ANCHOR_B;
            case LICH_C -> ANCHOR_C;
            case LICH_D -> ANCHOR_A;
            case LICH_E -> ANCHOR_B;
            case LICH_F -> ANCHOR_F1;
            case LICH_G -> ANCHOR_G1;
            case LICH_H -> ANCHOR_H1;
            case THRALL_1, THRALL_4 -> ANCHOR_T1;
            case THRALL_2 -> ANCHOR_T2;
            case THRALL_3 -> ANCHOR_T3;
            case THRALL_5 -> ANCHOR_T1;
        };
    }


    // ==================== 拼轨道 ====================

    /**
     * 按计划位拼出这一场的姿态轨道
     *
     * @param scale 目标身材相对动作原本按的那只（{@link AbstractKuva#mercyBodyScale}），奴仆几套的刀口、抓握点和跳起的高度按它缩
     */
    static Track track(MercyPlan.Plan p, boolean shortOutro, float scale) {
        return track(p, shortOutro, scale, 0);
    }

    /** @param seed 这一场的种子，只管抖动的幅度和相位 */
    static Track track(MercyPlan.Plan p, boolean shortOutro, float scale, int seed) {
        return track(p, shortOutro, scale, seed, ConvertRoom.FULL);
    }

    /** @param room 感化收尾往哪走（只有感化用） */
    static Track track(MercyPlan.Plan p, boolean shortOutro, float scale, int seed, ConvertRoom room) {
        MercyTimeline.Outcome oc = MercyTimeline.outcome(p);
        MercyVariant v = p.variant();
        List<Key> table = tableOf(v);
        List<Key> moves = bodyOf(v, scale);
        List<Key> body = new ArrayList<>();
        int[] stabs = MercyTimeline.stabTimes(p);
        float[] weight = new float[stabs.length];
        for (int i = 0; i < stabs.length; i++) {
            weight[i] = v.thrall ? 1.2F : (MercyTimeline.isHeavyStab(p, i) ? 1.6F : 1.0F);
        }
        int strainFrom = -1, strainTo = -1;
        List<Key> out = new ArrayList<>();
        switch (oc) {
            case SUCCESS, CONVERT -> {
                MercyBeats.Lich lb = MercyBeats.lich(v);
                boolean convert = oc == MercyTimeline.Outcome.CONVERT;
                toVerdict(table, moves, out, body, lb, v);
                if (convert) {
                    List<Key> cb = new ArrayList<>();
                    convertBody(cb, v, lb, room);
                    cb.sort(Comparator.comparingInt(Key::t));
                    body.addAll(cb);
                }
                body.add(k(MercyTimeline.handbackMs(p, shortOutro), SINE, m()));
                // 入镜前已经按住肩甲。特写中留一小段刃身在甲外。
                Row closeup = closeup(v);
                out.add(k(lb.closeup, SNAP, closeup));
                Row pressed = closeup(v);
                pressed.v[R_RAISE] += 2.0F;
                pressed.v[TWIST] += 2.0F;
                pressed.v[L_RAISE] -= 2.0F;
                if (convert) {
                    List<Key> cp = new ArrayList<>();
                    convertPose(cp, lb);
                    cp.sort(Comparator.comparingInt(Key::t));
                    out.addAll(cp);
                } else if (shortOutro) {
                    // 特写完直接交还：保持到切镜那一刻，再 400 ms 回 0（刀跟着抽出来）
                    int from = lb.third;
                    out.add(k(from - 1, SINE, pressed));
                    out.add(k(from + 400, from, SINE, zero()));
                } else {
                    out.add(k(lb.third - 1, SINE, pressed));
                    // 切第三人称那一刻刀已整根没入，压着等抽刀
                    out.add(k(lb.third, SNAP, plunged(v)));
                    out.add(k(lb.drawOut, SINE, plunged(v).ln(16).hd(5, -2)));
                    // 抽刀：往回一拽、松开头盔，甩一下刀，交还前回到站姿
                    out.add(k(lb.drawOut + 110, lb.drawOut, OUT,
                            p().tw(-29).ln(4).sh(-2).r(51, -49, -30).pull(2).l(76, 9, 14).legs(-18, 26).hd(-3, 3)));
                    out.add(k(lb.drawOut + 205, CURVE, p().tw(-24).ln(8).r(66, -33, -35).pull(1).l(51, 6, 5).hd(2, 0)));
                    out.add(k(lb.drawOut + 370, OUT, flick().pull(0)));
                    out.add(k(lb.successEnd - 200, SINE, ready()));
                    out.add(k(lb.successEnd, lb.successEnd - 200, SINE, zero()));
                }
            }
            case ADVANCE -> {
                // 这一刀也对：照常拧刀，它攒着劲往上顶（最后 250 ms 手开始抖），猛地挣开站起来，人被推开 1 格、
                // 踉跄一下稳住，刀架在身前接着打
                int stabK = stabs[stabs.length - 1];
                int free = MercyTimeline.breakFreeMs(p);
                cutAfter(table, out, stabK + 90);
                cutAfter(moves, body, stabK + 90);
                body.add(k(free, SINE, m()));
                thrown(body, v, stabs.length, free, (float) MercyTimeline.ADVANCE_PUSH);
                body.add(k(MercyTimeline.handbackMs(p, shortOutro), SINE, m()));
                // 第二刀往回拧（踏背下刺那一刀在背上，照它自己的方向）
                float roll = stabs.length == 2 && v != MercyVariant.LICH_E ? -40.0F : 40.0F;
                out.add(k(stabK + 300, SINE, p().r(NA, NA, roll).hd(NA, Math.signum(roll) * 3.0F)));
                out.add(k(stabK + 460, SINE, p().r(NA, NA, roll * 0.8F)));
                out.add(k(free - 60, SINE, p().r(NA, NA, roll * 0.7F)));
                strainFrom = free - 250;
                strainTo = free;
                // 被顶开：比判错那一下轻，两臂往外一甩、上身后仰，退一步就站住
                out.add(k(free + 70, OUT, p().tw(-16).ln(-8).sq(0).sh(-1.5F)
                        .r(70, -50, 0).aim(0).pull(0).l(112, -25, 0).grip(0).reach(0).legs(-4, 8).hd(-10, 4)));
                out.add(k(free + 300, SINE, p().tw(-10).ln(-8).sh(-2)
                        .r(54, -52, 16).l(92, -28, 0).legs(12, -8).hd(-6, 2)));
                out.add(k(free + 460, OUT, p().tw(-6).ln(12).sq(0.35F).sh(0)
                        .r(40, -40, 16).l(48, -28, 0).legs(-18, 18).hd(4, 0)));
                // 刀横在身前，盯着它站起来
                out.add(k(free + 800, SINE, p().tw(-10).ln(10).sq(0.25F).sh(0.4F)
                        .r(60, -14, -18).l(40, 24, 0).legs(-14, 14).hd(0, 0)));
                int handback = MercyTimeline.handbackMs(p, shortOutro);
                out.add(k(handback, handback - 200, SINE, zero()));
            }
            case FAIL -> {
                int stabK = stabs[stabs.length - 1];
                int free = MercyTimeline.breakFreeMs(p);
                cutAfter(table, out, stabK + 90);
                cutAfter(moves, body, stabK + 90);
                body.add(k(free, SINE, m()));
                thrown(body, v, stabs.length, free, (float) MercyTimeline.FAIL_PUSH);
                body.add(k(MercyTimeline.handbackMs(p, shortOutro), SINE, m()));
                // 判错那一刀拧不动：顶着、手越抖越厉害（抖是叠上去的），直到被挣开
                Row stuck = p().r(NA, NA, 18);
                out.add(k(stabK + 300, SINE, stuck));
                out.add(k(free - 60, SINE, p()));
                strainFrom = stabK + 120;
                strainTo = free;
                // 刀被挣出来、整个人被震开：两臂往外甩、往后仰，脚在身前往后滑（服务端这 300 ms 把人往后推 1.5 格）
                out.add(k(free + 70, OUT, p().tw(-22).ln(-14).sq(0).sh(-2)
                        .r(78, -55, 0).aim(0).pull(0).l(135, -25, 0).grip(0).reach(0).legs(-6, 10).hd(-14, 6)));
                out.add(k(free + 300, SINE, p().tw(-14).ln(-18).sh(-3)
                        .r(60, -60, 20).l(118, -30, 0).legs(16, -12).hd(-10, 4)));
                // 踉跄一步稳住，刀横在身前防着它
                out.add(k(free + 460, OUT, p().tw(-6).ln(12).sq(0.4F).sh(0)
                        .r(38, -45, 20).l(50, -30, 0).legs(-22, 20).hd(4, 0)));
                out.add(k(free + 800, SINE, p().tw(-10).ln(12).sq(0.25F).sh(0.5F)
                        .r(62, -12, -20).l(42, 25, 0).legs(-16, 16).hd(0, 0)));
                int handback = MercyTimeline.handbackMs(p, shortOutro);
                out.add(k(handback, handback - 200, SINE, zero()));
            }
            case THRALL -> {
                out.addAll(table);
                body.addAll(moves);
                body.add(k(MercyBeats.thrall(v).end, SINE, m()));
            }
        }
        // 不再回零硬交：最后一帧停在前一帧的姿势上，交还前那 250 ms 由 apply 和原版姿态混过去
        out.set(out.size() - 1, k(out.get(out.size() - 1).t, CURVE, p()));
        Key[] keys = resolve(out);
        Key[][] fp = v.thrall ? thrallFirstPerson(v) : lichFirstPerson(p, stabs);
        Anchors anchors = v.thrall ? scaled(anchorsOf(v), v, scale) : anchorsOf(v);
        Key[] bodyKeys = resolve(body);
        Track tr = new Track(keys, resolve(Arrays.asList(fp[0])), resolve(Arrays.asList(fp[1])), bodyKeys, stabs,
                weight, anchors, strainFrom, strainTo, v);
        tr.v2 = true;
        tr.curve = curveOf(keys, N);
        tr.bodyCurve = curveOf(bodyKeys, BN);
        if (v.thrall) {
            // 奴仆场全程第一人称，两只手也走新曲线；玄骸的第一人称 400 ms 就切走，照旧
            tr.fpCurveR = curveOf(tr.fpRight, FN);
            tr.fpCurveL = curveOf(tr.fpLeft, FN);
        }
        if (v == MercyVariant.LICH_A && stabs.length >= 2) {
            tr.feet = curveOf(resolve(stepA2(stabs[1])), N);
        } else if (v == MercyVariant.LICH_B && stabs.length >= 3) {
            tr.feet = curveOf(resolve(stepB2(stabs[1], stabs[2])), N);
        } else if ((v == MercyVariant.LICH_C || v == MercyVariant.LICH_D) && stabs.length >= 3) {
            tr.feet = curveOf(resolve(stepC2(stabs[1], stabs[2])), N);
        } else if ((v == MercyVariant.LICH_C || v == MercyVariant.LICH_D) && stabs.length == 2) {
            // 第三刀那一步落在挣开的时候，只留第二刀的
            tr.feet = curveOf(resolve(stepA2(stabs[1])), N);
        }
        int h = seed * 0x9E3779B1;
        tr.shakeAmp = 0.8F + 0.45F * ((h >>> 8) & 0xFF) / 255.0F;
        tr.phaseA = ((h >>> 16) & 0xFF) / 255.0F * (float) (Math.PI * 2.0D);
        tr.phaseB = ((h >>> 24) & 0xFF) / 255.0F * (float) (Math.PI * 2.0D);
        if (v == MercyVariant.LICH_F) {
            MercyBeats.Lich lb = MercyBeats.lich(v);
            tr.alt = ANCHOR_F2;
            tr.altFrom = lb.stab(0) + 300;
            tr.altTo = lb.stab(1) + 300;
            tr.tail = ANCHOR_F3;
        }
        if (v == MercyVariant.LICH_G) {
            MercyBeats.Lich lb = MercyBeats.lich(v);
            tr.alt = ANCHOR_G2;
            tr.altFrom = lb.stab(0) + 300;
            tr.altTo = lb.stab(1) + 300;
            tr.tail = ANCHOR_G3;
        }
        if (v == MercyVariant.LICH_H) {
            MercyBeats.Lich lb = MercyBeats.lich(v);
            tr.alt = ANCHOR_H2;
            tr.altFrom = lb.stab(0) + 400;
            tr.altTo = lb.stab(1) + 300;
            tr.tail = ANCHOR_H3;
        }
        if (oc == MercyTimeline.Outcome.CONVERT) {
            tr.lookW = convertLook(MercyBeats.lich(v));
        }
        if (v == MercyVariant.LICH_E) {
            tr.alt = ANCHOR_E;
            MercyBeats.Lich lb = MercyBeats.lich(v);
            tr.altFrom = lb.stab(0) + 540;
            tr.altTo = lb.blink;
            tr.tail = ANCHOR_A;
        }
        return tr;
    }

    /** 按 {@code step} 毫秒把整条轨道采样成文本（上身、两只第一人称手、整身、抓握点），改节拍前后对比用 */
    static void dump(MercyPlan.Plan p, boolean shortOutro, float scale, int step, StringBuilder out) {
        Track tr = track(p, shortOutro, scale);
        int end = Math.max(tr.endT, tr.body[tr.body.length - 1].t) + step;
        float[] v = new float[N];
        float[] fr = new float[FN];
        float[] fl = new float[FN];
        float[] b = new float[BN];
        for (int t = 0; t <= end; t += step) {
            Anchors marks = pose(tr, t, v);
            sampleFp(tr, true, t, fr);
            sampleFp(tr, false, t, fl);
            sampleBody(tr, t, b);
            out.append(t).append(" P");
            for (float x : v) {
                out.append(' ').append(x);
            }
            out.append(" R");
            for (float x : fr) {
                out.append(' ').append(x);
            }
            out.append(" L");
            for (float x : fl) {
                out.append(' ').append(x);
            }
            out.append(" B");
            for (float x : b) {
                out.append(' ').append(x);
            }
            out.append(" A ").append(marks).append('\n');
        }
    }

    /** 处决者此刻的整身位置（脚底，世界坐标）、模型朝向和翻转；{@code blend} 是这些偏移此刻生效几成 */
    static final class Body {
        double x, y, z;
        float yaw, flip, roll, blend;
        /** 这一刻整个人不画（化作红光闪过去的那一下） */
        boolean hidden;
    }

    private static final float[] MOVE = new float[BN];

    /** 算这一刻的整身状态；轨道走完了返回 false，人回到真实位置 */
    static boolean body(MercyClient.Exec e, long t, Body out) {
        Key[] keys = e.pose.body;
        int end = keys[keys.length - 1].t;
        if (t >= end) {
            return false;
        }
        sampleBody(e.pose, t, MOVE);
        float a = MOVE[B_ANG] * e.side * DEG;
        double cos = Mth.cos(a);
        double sin = Mth.sin(a);
        double dx = e.f.x * cos + e.s.x * sin;
        double dz = e.f.z * cos + e.s.z * sin;
        double r = e.dist + MOVE[B_DIST];
        out.x = e.pl.x + dx * r;
        out.y = e.pe.y + MOVE[B_UP];
        out.z = e.pl.z + dz * r;
        out.yaw = MercyClient.yawOf(new Vec3d(-dx, 0.0D, -dz)) + MOVE[B_YAW] * e.side;
        // 翻满一圈的表里停在 ±360，折回来，不然首尾淡入淡出按比例缩放时会倒着再转一圈
        out.flip = Mth.wrapDegrees(MOVE[B_FLIP]);
        out.roll = Mth.wrapDegrees(MOVE[B_ROLL] * e.side);
        out.blend = Mth.clamp(Math.min(t, end - t) / (float) BODY_BLEND_MS, 0.0F, 1.0F);
        out.hidden = MOVE[B_HIDE] > 0.5F;
        return true;
    }

    private static MercyCurve.Keys curveOf(Key[] keys, int width) {
        int n = keys.length;
        int[] t = new int[n];
        int[] start = new int[n];
        int[] mode = new int[n];
        float[][] v = new float[n][];
        for (int i = 0; i < n; i++) {
            t[i] = keys[i].t;
            start[i] = keys[i].start;
            mode[i] = keys[i].mode;
            v[i] = keys[i].v.length == width ? keys[i].v : Arrays.copyOf(keys[i].v, width);
        }
        return new MercyCurve.Keys(t, start, mode, v);
    }

    /** 这一刻上身各通道的值（含叠上去的顿挫、抖、喘） */
    private static Anchors pose(Track tr, long t, float[] v) {
        if (tr.v2) {
            tr.curve.sampleStaggered(t, STAGGER, v);
            if (tr.feet != null) {
                v[R_LEG] += tr.feet.sample(R_LEG, t);
                v[L_LEG] += tr.feet.sample(L_LEG, t);
            }
        } else {
            sample(tr.keys, t, v);
        }
        addLife(tr, t, v);
        Anchors a = tr.anchorsAt(t);
        for (int i = 0; i < tr.stabs.length; i++) {
            long dt = t - tr.stabs[i];
            int until = i == tr.stabs.length - 1 && tr.strainTo > 0 ? tr.strainTo - tr.stabs[i] + 90 : 665;
            if (dt < -155 || dt >= until) continue;
            Contact c = tr.contacts[i];
            float k = c.mix(dt, until, v[R_AIM]);
            if (k <= 0.0F || c == Contact.REST) break;
            v[SHIFT] += c.seat * k;
            v[R_PULL] += c.shoulder * k;
            if (c.seat < -4.5F) {
                v[TWIST] -= 4.0F * (-4.5F - c.seat) * k;
            }
            // 护腕随整条手臂走，蓄力时肩关节仍需和躯干搭接。
            if (v[R_PULL] > 3.3F) v[R_PULL] = 3.3F + (v[R_PULL] - 3.3F) * 0.25F;
            return new Anchors(a.gx + c.leftX * k, a.gy + c.leftY * k, a.gz,
                    a.sx + c.rightX * k, a.sy + c.rightY * k, a.sz, c.leftPress * k * v[L_GRIP]);
        }
        return a;
    }

    private static void sampleBody(Track tr, long t, float[] dst) {
        if (tr.v2) {
            for (int c = 0; c < BN; c++) {
                dst[c] = tr.bodyCurve.sample(c, t);
            }
        } else {
            sample(tr.body, t, dst);
        }
    }

    /** 表里空着的值沿用上一行（各行都是这一场自己的副本，改了不影响别的场） */
    private static Key[] resolve(List<Key> list) {
        Key[] keys = new Key[list.size()];
        for (int i = 0; i < keys.length; i++) {
            Key key = list.get(i);
            keys[i] = new Key(key.t, key.start, key.mode, key.v.clone());
        }
        for (int i = 1; i < keys.length; i++) {
            float[] prev = keys[i - 1].v;
            float[] cur = keys[i].v;
            for (int j = 0; j < cur.length; j++) {
                if (Float.isNaN(cur[j])) {
                    cur[j] = prev[j];
                }
            }
        }
        return keys;
    }

    /** 某一刻的值，写进 {@code dst}（长度和关键帧一样） */
    private static void sample(Key[] keys, long t, float[] dst) {
        int n = dst.length;
        if (t <= keys[0].t) {
            System.arraycopy(keys[0].v, 0, dst, 0, n);
            return;
        }
        for (int i = 1; i < keys.length; i++) {
            Key cur = keys[i];
            if (t > cur.t) {
                continue;
            }
            Key prev = keys[i - 1];
            float u;
            if (cur.mode == SNAP) {
                u = t >= cur.t ? 1.0F : 0.0F;
            } else {
                int s = cur.start >= 0 ? cur.start : (cur.mode == OUT ? Math.max(prev.t, cur.t - OUT_MS) : prev.t);
                if (t <= s) {
                    u = 0.0F;
                } else {
                    float x = Mth.clamp((t - s) / (float) Math.max(1, cur.t - s), 0.0F, 1.0F);
                    u = ease(cur.mode, x);
                }
            }
            for (int j = 0; j < n; j++) {
                dst[j] = prev.v[j] + (cur.v[j] - prev.v[j]) * u;
            }
            return;
        }
        System.arraycopy(keys[keys.length - 1].v, 0, dst, 0, n);
    }

    private static float ease(int mode, float x) {
        return MercyCurve.ease(mode, x);
    }

    // ==================== 叠在关键帧上的 ====================

    /** 刺中以后 {@code dt} 毫秒的顿挫：惯性先往里多送一下，再被反力顶回来，衰减着晃两下，约半秒 */
    private static float jolt(long dt) {
        if (dt < 0L || dt > 520L) {
            return 0.0F;
        }
        return (float) (Math.exp(-dt / 140.0D) * Math.sin(Math.PI * 2.0D * dt / 300.0D));
    }

    /** 刀在里面拧的那一阵手上的抖：刺中后 100~420 ms，两头收住 */
    private static float tremor(long dt) {
        if (dt < 100L || dt > 420L) {
            return 0.0F;
        }
        float env = (float) Math.sin(Math.PI * (dt - 100L) / 320.0D);
        return env * (float) Math.sin(Math.PI * 2.0D * dt / 85.0D);
    }

    /** 判错那一刀顶住时的抖：越往后越厉害 */
    private static float strain(Track tr, long t) {
        if (tr.strainFrom < 0 || t < tr.strainFrom || t >= tr.strainTo) {
            return 0.0F;
        }
        float u = (t - tr.strainFrom) / (float) (tr.strainTo - tr.strainFrom);
        return (0.5F + 1.5F * u) * (float) Math.sin(Math.PI * 2.0D * t / 75.0D);
    }

    // 新写法的两种抖：两路周期不成倍数的正弦叠起来，幅度和相位按场次变，不再像马达
    private static float tremor2(Track tr, long dt) {
        if (dt < 100L || dt > 420L) {
            return 0.0F;
        }
        float env = (float) Math.sin(Math.PI * (dt - 100L) / 320.0D);
        return env * tr.shakeAmp * (0.65F * (float) Math.sin(Math.PI * 2.0D * dt / 83.0D + tr.phaseA)
                + 0.45F * (float) Math.sin(Math.PI * 2.0D * dt / 131.0D + tr.phaseB));
    }

    private static float strain2(Track tr, long t) {
        if (tr.strainFrom < 0 || t < tr.strainFrom || t >= tr.strainTo) {
            return 0.0F;
        }
        float u = (t - tr.strainFrom) / (float) (tr.strainTo - tr.strainFrom);
        return (0.5F + 1.5F * u) * tr.shakeAmp * (0.65F * (float) Math.sin(Math.PI * 2.0D * t / 71.0D + tr.phaseA)
                + 0.45F * (float) Math.sin(Math.PI * 2.0D * t / 113.0D + tr.phaseB));
    }

    /** 喘气，每捅一刀喘得重一点；交还前 300 ms 收掉，免得最后一帧跳一下 */
    private static float breath(Track tr, long t, int done, float phase) {
        float fade = Mth.clamp((tr.endT - t) / 300.0F, 0.0F, 1.0F);
        return fade * (0.8F + 0.45F * done) * (float) Math.sin(Math.PI * 2.0D * t / 1500.0D + phase);
    }

    /** 顿挫、拧刀时的抖、判错时的顶、喘气，叠到采样出来的姿态上 */
    private static void addLife(Track tr, long t, float[] v) {
        int done = 0;
        for (int i = 0; i < tr.stabs.length; i++) {
            long dt = t - tr.stabs[i];
            if (dt < 0L) {
                // 先压脚和腰，再翻腕。转场中的腾空、翻滚由各自的整身轨道负责。
                if (dt > -225L && v[R_AIM] > 0.25F && tr.contacts[i] != Contact.REST) {
                    float load = sineEase((dt + 225L) / 124.0F) * sineEase(-dt / 96.0F);
                    load *= Mth.clamp((v[R_AIM] - 0.25F) * 2.6F, 0.0F, 1.0F);
                    v[SQUAT] += 0.19F * load;
                    v[R_LEG] -= 4.0F * load;
                    v[L_LEG] += 3.0F * load;
                    v[NOD] -= 4.5F * load;
                    v[R_ROLL] += (i == 1 ? 17.0F : -20.0F) * load;
                }
                continue;
            }
            done++;
            float w = tr.weight[i];
            float j = jolt(dt);
            if (j != 0.0F) {
                v[LEAN] += 3.6F * w * j;
                v[TWIST] += 3.0F * w * j;
                v[R_RAISE] += 2.0F * w * j;
                v[SHIFT] += 0.65F * w * j;
                v[R_PULL] -= 0.45F * w * j;
                v[NOD] += 7.0F * w * j;
                v[L_RAISE] -= 2.5F * w * j;
            }
            if (tr.v2 && dt < 300L) {
                // 刺中那一下头往下一点：先于顿挫到顶
                float kick = dt / 35.0F;
                v[NOD] += 4.0F * w * kick * (float) Math.exp(1.0D - kick);
            }
            float tr2 = tr.v2 ? tremor2(tr, dt) : tremor(dt);
            if (tr2 != 0.0F) {
                v[R_RAISE] += 1.2F * w * tr2;
                v[TWIST] += 0.8F * tr2;
                v[R_ROLL] += 2.0F * tr2;
            }
        }
        // 判错时先顶住，肩和重心一起往回退，最后才脱手。
        if (tr.strainFrom >= 0 && t >= tr.strainFrom && t < tr.strainTo) {
            float u = (t - tr.strainFrom) / (float) (tr.strainTo - tr.strainFrom);
            float load = sineEase(u * 1.32F) * sineEase((1.0F - u) * 6.0F);
            v[LEAN] += 6.0F * load;
            v[SQUAT] += 0.27F * load;
            v[NOD] -= 8.0F * load;
            v[L_LEG] += 6.0F * load;
            v[R_LEG] -= 6.0F * load;
            v[R_ROLL] -= 16.0F * load;
        }
        float s = tr.v2 ? strain2(tr, t) : strain(tr, t);
        if (s != 0.0F) {
            v[R_RAISE] += s;
            v[TWIST] += 0.6F * s;
            v[LEAN] += 0.3F * s;
            v[R_ROLL] += 1.5F * s;
            v[L_RAISE] += 0.8F * s;
        }
        float b = breath(tr, t, done, 0.0F);
        v[LEAN] += 0.9F * b;
        v[NOD] -= 1.1F * b;
        v[R_RAISE] += 0.7F * b;
        v[L_RAISE] += 0.7F * b;
    }

    // ==================== 第三人称 ====================

    private static final float[] SCRATCH = new float[N];
    private static final Body BODY = new Body();
    private static final Quaternionf Q = new Quaternionf();
    private static final Quaternionf Q_AIM = new Quaternionf();
    /** 原版两条腿的左右位置（建模型时定下，之后原版不再动它） */
    private static final float LEG_X = 1.9F;
    /**
     * 身子、头的 z、头的 zRot 和腿的左右位置被挪过的模型（原版不复位这几样，用完要放回去）。
     * 1.12.2：身子和两臂的 y 原版也不复位（细胳膊的模型两臂是 2.5），值是第一次挪之前的这三个 y
     */
    private static final Map<ModelBiped, float[]> SHIFTED = new WeakHashMap<>();

    /** 处决期间手里原来拿的东西不画（刀模替它） */
    public static boolean hidesHeldItems(EntityLivingBase entity) {
        if (!(entity instanceof EntityPlayer)) {
            return false;
        }
        MercyClient.Exec e = MercyClient.byExecutor(entity.getEntityId());
        return e != null && e.elapsed() < e.handbackMs;
    }

    /** 1.12.2：{@link #apply} 这会儿会不会给它摆姿势 */
    static boolean posing(MercyClient.Exec e) {
        return e.pose != null && e.elapsed() < e.pose.endT;
    }

    /** {@code ModelBiped#setRotationAngles} 末尾调：实体是正在处决的玩家就覆盖各部件 */
    public static void apply(ModelBiped model, EntityLivingBase entity) {
        if (probing) {
            probeHit = true;
            return;
        }
        if (firstPersonPass || !(entity instanceof EntityPlayer)) {
            return;
        }
        MercyClient.Exec e = MercyClient.byExecutor(entity.getEntityId());
        long t = e != null ? e.elapsed() : 0L;
        if (e == null || t >= e.pose.endT) {
            float[] rest = SHIFTED.isEmpty() ? null : SHIFTED.remove(model);
            if (rest != null) {
                model.bipedBody.rotationPointZ = 0.0F;
                model.bipedHead.rotationPointZ = 0.0F;
                model.bipedHead.rotateAngleZ = 0.0F;
                model.bipedRightLeg.rotationPointX = -LEG_X;
                model.bipedLeftLeg.rotationPointX = LEG_X;
                model.bipedBody.rotationPointY = rest[0];
                model.bipedRightArm.rotationPointY = rest[1];
                model.bipedLeftArm.rotationPointY = rest[2];
                ModelBase.copyModelAngles(model.bipedHead, model.bipedHeadwear);
            }
            return;
        }
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinHumanoidModelMercy.mercyPose[摆处决姿势]");
        }
        float[] rest = SHIFTED.computeIfAbsent(model, m -> new float[]{m.bipedBody.rotationPointY,
                m.bipedRightArm.rotationPointY, m.bipedLeftArm.rotationPointY});
        Track tr = e.pose;
        float[] v = SCRATCH;
        Anchors a = pose(tr, t, v);
        float mix = tr.v2 ? vanillaMix(tr, t) : 1.0F;
        if (mix < 1.0F) {
            storeVanilla(model, rest);
        }

        // 身体：扭、前倾，前倾和蹲按原版下蹲那组偏移挪位置；「送」把上身和胯一起往前挪
        float bodyY = -v[TWIST] * DEG;
        model.bipedBody.rotateAngleY = bodyY;
        model.bipedBody.rotateAngleX = v[LEAN] * DEG;
        float crouch = Mth.clamp(v[LEAN] / 28.6F, 0.0F, 1.0F) + Mth.clamp(v[SQUAT], 0.0F, 1.0F) * 0.6F;
        float dz = -v[SHIFT];
        model.bipedBody.rotationPointY = 3.2F * crouch;
        model.bipedBody.rotationPointZ = dz;
        model.bipedHead.rotationPointY = 4.2F * crouch;
        model.bipedHead.rotationPointZ = dz;
        model.bipedRightArm.rotationPointY = 2.0F + 3.2F * crouch;
        model.bipedLeftArm.rotationPointY = 2.0F + 3.2F * crouch;
        // 身子绕脖子转，原版那组偏移只管不扭身的 0~28.6°（下蹲）。往后仰、弯得比下蹲还深、或者边扭边弯时，
        // 身子底边会离开胯，腰上前后、左右错开一截：腿再跟着身子底边挪过去（往后仰就是挺胯，脚往前送）。
        // 原版的身子是一整块、没有单独的胯，扭身时底边跟着转：两条腿也得一起转、各自落在转过去的底边两侧，
        // 不然扭三四十度时腰上一边凸出一截，上下半身像拧开了
        float leanRad = v[LEAN] * DEG;
        float crouchRad = Mth.clamp(v[LEAN], 0.0F, 28.6F) * DEG;
        float sin = Mth.sin(bodyY);
        float cos = Mth.cos(bodyY);
        float hipX = 12.0F * Mth.sin(leanRad) * sin;
        float hipZ = 12.0F * (Mth.sin(leanRad) * cos - Mth.sin(crouchRad)) + 4.0F * crouch + dz;
        float hipY = 12.0F * (Mth.cos(leanRad) - Mth.cos(crouchRad));
        // 绕竖轴转 bodyY：(x, 0, 0) → (x·cos, 0, −x·sin)，和上面胯的算法、下面两肩的挪法同一个方向
        model.bipedRightLeg.rotationPointX = hipX - LEG_X * cos;
        model.bipedLeftLeg.rotationPointX = hipX + LEG_X * cos;
        model.bipedRightLeg.rotationPointZ = hipZ + LEG_X * sin;
        model.bipedLeftLeg.rotationPointZ = hipZ - LEG_X * sin;
        model.bipedRightLeg.rotationPointY = 12.0F + 0.2F * crouch + hipY;
        model.bipedLeftLeg.rotationPointY = 12.0F + 0.2F * crouch + hipY;

        // 两肩跟着扭挪位置（照原版挥砍那几行）
        model.bipedRightArm.rotationPointZ = sin * 5.0F + dz + v[R_PULL];
        model.bipedRightArm.rotationPointX = -cos * 5.0F;
        model.bipedLeftArm.rotationPointZ = -sin * 5.0F + dz;
        model.bipedLeftArm.rotationPointX = cos * 5.0F;

        float reach = v[REACH];
        if (a.leftPress > 0.0F) {
            // 左手扣住护腕时，沿手臂方向送肩。原版手臂是一整块，不能把拳头单独挪出去。
            float dx = a.gx - model.bipedLeftArm.rotationPointX, dy = a.gy - model.bipedLeftArm.rotationPointY;
            float dzAim = a.gz - reach - model.bipedLeftArm.rotationPointZ;
            float k = a.leftPress / Math.max(1.0F, Mth.sqrt(dx * dx + dy * dy + dzAim * dzAim));
            model.bipedLeftArm.rotationPointX += dx * k;
            model.bipedLeftArm.rotationPointY += dy * k;
            model.bipedLeftArm.rotationPointZ += dzAim * k;
        }
        poseArm(model.bipedRightArm, true, v[R_RAISE], v[R_YAW], v[R_ROLL], v[R_AIM], a.sx, a.sy, a.sz - reach, bodyY, tr.v2);
        poseArm(model.bipedLeftArm, false, v[L_RAISE], v[L_YAW], v[L_ROLL], v[L_GRIP], a.gx, a.gy, a.gz - reach, bodyY, tr.v2);

        // 腿：往前送的时候后脚不动，落在后面的那条腿斜过去补上
        float comp = (float) (Math.atan2(v[SHIFT], 12.0D) * RAD_TO_DEG);
        float rLeg = v[R_LEG];
        float lLeg = v[L_LEG];
        if (comp > 0.0F == rLeg <= lLeg) {
            rLeg -= comp;
        } else {
            lLeg -= comp;
        }
        model.bipedRightLeg.rotateAngleX = -rLeg * DEG;
        model.bipedLeftLeg.rotateAngleX = -lLeg * DEG;
        // 腿的截面跟身子底边一起转（前后摆按转过去的方向摆）
        model.bipedRightLeg.rotateAngleY = bodyY;
        model.bipedLeftLeg.rotateAngleY = bodyY;
        model.bipedRightLeg.rotateAngleZ = 0.005F;
        model.bipedLeftLeg.rotateAngleZ = -0.005F;

        // 头看向目标胸口，再叠点头、歪头；翻过来的时候看不了，头跟着身子走
        Entity target = e.target();
        double ax = target != null ? target.posX : e.pl.x;
        double ay = target != null ? MercyTimeline.chest(target).y : e.pl.y + 1.45D;
        double az = target != null ? target.posZ : e.pl.z;
        boolean moved = body(e, t, BODY);
        double dx = ax - (moved ? BODY.x : entity.posX);
        double dy = ay - ((moved ? BODY.y : entity.posY) + entity.getEyeHeight());
        double ddz = az - (moved ? BODY.z : entity.posZ);
        float lookYaw = (float) (Mth.atan2(-dx, ddz) * RAD_TO_DEG);
        float lookPitch = (float) (-Mth.atan2(dy, Math.sqrt(dx * dx + ddz * ddz)) * RAD_TO_DEG);
        float yaw = Mth.wrapDegrees(lookYaw - (moved ? BODY.yaw : entity.renderYawOffset));
        float look = moved ? Mth.clamp(Mth.cos(BODY.flip * DEG), 0.0F, 1.0F) : 1.0F;
        if (tr.lookW != null) {
            look *= Mth.clamp(tr.lookW.sample(0, t), 0.0F, 1.0F);
        }
        float headYaw = Mth.clamp(yaw, -75.0F, 75.0F) * look;
        float headPitch = lookPitch * look;
        if (tr.v2) {
            // 头有惯性：一阶滞后跟过去。按演出钟算，顿帧时跟着停；同一帧画两遍（阴影之类）不会多跟一步
            long dt = t - tr.headT;
            if (tr.headT == Long.MIN_VALUE || dt < 0L || dt > 250L) {
                tr.headYaw = headYaw;
                tr.headPitch = headPitch;
            } else if (dt > 0L) {
                float k = 1.0F - (float) Math.exp(-dt / HEAD_LAG_MS);
                tr.headYaw += (headYaw - tr.headYaw) * k;
                tr.headPitch += (headPitch - tr.headPitch) * k;
            }
            tr.headT = t;
            headYaw = tr.headYaw;
            headPitch = tr.headPitch;
        }
        model.bipedHead.rotateAngleY = headYaw * DEG;
        model.bipedHead.rotateAngleX = Mth.clamp(headPitch + v[NOD], -60.0F, 60.0F) * DEG;
        model.bipedHead.rotateAngleZ = v[TILT] * DEG;
        if (moved) {
            plant(model, BODY, e.pe.y);
        }
        if (mix < 1.0F) {
            mixVanilla(model, mix);
        }
        ModelBase.copyModelAngles(model.bipedHead, model.bipedHeadwear);
        if (model == expect) {
            posed = true;
        }
    }

    /** 只给接近地面的直立动作补鞋底高度。整套模型同移，脚跟、手和腕刃都不脱开。 */
    private static void plant(ModelBiped model, Body body, double ground) {
        float lift = (float) (body.y - ground);
        float turn = Math.max(Math.abs(body.flip), Math.abs(body.roll));
        if (Math.abs(lift) >= 0.22F || turn >= 20.0F) return;
        float strength = Mth.clamp((0.22F - Math.abs(lift)) / 0.10F, 0, 1)
                * Mth.clamp((20.0F - turn) / 15.0F, 0, 1);
        float reach = Math.max(sole(model.bipedRightLeg), sole(model.bipedLeftLeg));
        float dy = strength * Mth.clamp(24.016F + lift * (16.0F / 0.9375F) - reach, -1.4F, 1.6F);
        model.bipedBody.rotationPointY += dy;
        model.bipedHead.rotationPointY += dy;
        model.bipedRightArm.rotationPointY += dy;
        model.bipedLeftArm.rotationPointY += dy;
        model.bipedRightLeg.rotationPointY += dy;
        model.bipedLeftLeg.rotationPointY += dy;
    }

    private static float sole(ModelRenderer leg) {
        return leg.rotationPointY + 12.0F * Mth.cos(leg.rotateAngleX) + 2.0F * Math.abs(Mth.sin(leg.rotateAngleX));
    }

    /** 处决姿态此刻占几成：开头从原版淡入、交还前淡回原版 */
    private static float vanillaMix(Track tr, long t) {
        int end = tr.keys[tr.keys.length - 1].t;
        float u = Mth.clamp(Math.min(t / (float) BLEND_IN_MS, (end - t) / (float) BLEND_OUT_MS), 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }

    private static final float[] VANILLA = new float[36];

    /**
     * 原版这一帧摆出来的姿态，在覆盖之前记下。身子和头的 z、头的 zRot、腿的左右位置原版每帧不复位
     * （这时候还是上一帧处决留下的），按原版的默认值记
     */
    private static void storeVanilla(ModelBiped model, float[] rest) {
        ModelRenderer[] parts = {model.bipedBody, model.bipedHead, model.bipedRightArm, model.bipedLeftArm,
                model.bipedRightLeg, model.bipedLeftLeg};
        for (int i = 0; i < parts.length; i++) {
            ModelRenderer m = parts[i];
            int o = i * 6;
            VANILLA[o] = m.rotationPointX;
            VANILLA[o + 1] = m.rotationPointY;
            VANILLA[o + 2] = m.rotationPointZ;
            VANILLA[o + 3] = m.rotateAngleX;
            VANILLA[o + 4] = m.rotateAngleY;
            VANILLA[o + 5] = m.rotateAngleZ;
        }
        VANILLA[2] = 0.0F;
        VANILLA[8] = 0.0F;
        VANILLA[11] = 0.0F;
        VANILLA[24] = -LEG_X;
        VANILLA[30] = LEG_X;
        VANILLA[1] = rest[0];
        VANILLA[13] = rest[1];
        VANILLA[19] = rest[2];
    }

    private static void mixVanilla(ModelBiped model, float w) {
        ModelRenderer[] parts = {model.bipedBody, model.bipedHead, model.bipedRightArm, model.bipedLeftArm,
                model.bipedRightLeg, model.bipedLeftLeg};
        for (int i = 0; i < parts.length; i++) {
            ModelRenderer m = parts[i];
            int o = i * 6;
            m.rotationPointX = Mth.lerp(w, VANILLA[o], m.rotationPointX);
            m.rotationPointY = Mth.lerp(w, VANILLA[o + 1], m.rotationPointY);
            m.rotationPointZ = Mth.lerp(w, VANILLA[o + 2], m.rotationPointZ);
            m.rotateAngleX = lerpAngle(w, VANILLA[o + 3], m.rotateAngleX);
            m.rotateAngleY = lerpAngle(w, VANILLA[o + 4], m.rotateAngleY);
            m.rotateAngleZ = lerpAngle(w, VANILLA[o + 5], m.rotateAngleZ);
        }
    }

    // 拆出来的欧拉角可能和原版差一整圈，按最短的方向混
    private static float lerpAngle(float w, float from, float to) {
        float d = (to - from) % Mth.TWO_PI;
        if (d > Mth.PI) {
            d -= Mth.TWO_PI;
        } else if (d < -Mth.PI) {
            d += Mth.TWO_PI;
        }
        return from + d * w;
    }

    /**
     * 摆一条胳膊：先按表里的「抬、偏」定指向，再按「瞄 / 抓」往锚点那边拉（从这一刻的肩膀位置算），最后绕手臂自己「拧」。
     * 合成一个四元数，拆回模型要的 ZYX 欧拉角（平举时直接改 zRot 是绕身体前后轴转，不是拧胳膊）
     */
    private static void poseArm(ModelRenderer arm, boolean right, float raise, float yaw, float roll, float aim,
                                float ax, float ay, float az, float bodyY, boolean slerp) {
        float yRot = (right ? -yaw : yaw) * DEG + bodyY;
        float xRot = -raise * DEG;
        boolean aimed = false;
        if (aim > 0.001F) {
            float dx = ax - arm.rotationPointX;
            float dy = ay - arm.rotationPointY;
            float dz = az - arm.rotationPointZ;
            float h = Mth.sqrt(dx * dx + dz * dz);
            float aimX = -(float) Mth.atan2(h, dy);
            float aimY = (float) Mth.atan2(-dx, -dz);
            float w = Math.min(aim, 1.0F);
            if (slerp) {
                // 欧拉角线性插值在瞄到七八成时会拽一下、拧的方向还可能绕远，新写法改成球面插值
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
        // 拆成 Rz·Ry·Rx（ModelPart 的顺序）。JOML 自带的 getEulerAnglesZYX 和 rotationZYX 对不上，自己从矩阵算
        float qx = Q.x, qy = Q.y, qz = Q.z, qw = Q.w;
        float m00 = 1.0F - 2.0F * (qy * qy + qz * qz);
        float m10 = 2.0F * (qx * qy + qz * qw);
        float m20 = 2.0F * (qx * qz - qy * qw);
        float m21 = 2.0F * (qy * qz + qx * qw);
        float m22 = 1.0F - 2.0F * (qx * qx + qy * qy);
        arm.rotateAngleX = (float) Mth.atan2(m21, m22);
        arm.rotateAngleY = (float) Math.asin(Mth.clamp(-m20, -1.0F, 1.0F));
        arm.rotateAngleZ = (float) Mth.atan2(m10, m00);
    }

    // ==================== 第一人称 ====================

    /** 第一人称一条胳膊此刻的拳头位置（视角空间：x 右、y 上、z 朝前，格）、刃尖额外下俯的角度、绕前臂拧的角度 */
    static final class Arm {
        double x, y, z;
        float pitchDown;
        float roll;
    }

    private static final float[] FP = new float[FN];

    // 起手时拳头在画面外右下 / 左下
    private static Key[] fpStart(boolean right) {
        float sx = right ? 0.62F : -0.62F;
        return new Key[]{f(0, SINE, sx, -0.95F, 0.40F, 0, 0)};
    }

    /** 奴仆五套的第一人称（处决默认就是第一人称看） */
    private static Key[][] thrallFirstPerson(MercyVariant v) {
        int s = v.stabMs(0);
        List<Key> r = new ArrayList<>(Arrays.asList(fpStart(true)));
        List<Key> l = new ArrayList<>(Arrays.asList(fpStart(false)));
        switch (v) {
            case THRALL_2 -> {
                // 左臂横过来勒住脖子，往后拽、憋住；刀只收一下就往下捅进后背
                l.add(f(300, OVER, 0.00F, -0.37F, 0.80F, -10, 0));
                l.add(f(400, CURVE, 0.04F, -0.35F, 0.74F, -12, 0));
                l.add(f(620, OVER, 0.06F, -0.32F, 0.62F, -14, 0));
                l.add(f(s - 150, CURVE, 0.06F, -0.33F, 0.63F, -14, 0));
                l.add(f(s, CURVE, 0.05F, -0.34F, 0.66F, -12, 0));
                l.add(f(1400, CURVE, 0.05F, -0.35F, 0.66F, -12, 0));
                l.add(f(1520, OVER, -0.40F, -0.70F, 0.70F, 0, 0));
                l.add(f(1750, CURVE, -0.55F, -0.88F, 0.50F, 0, 0));
                r.add(f(400, CURVE, 0.45F, -0.52F, 0.55F, 0, -10));
                r.add(f(s - 150, CURVE, 0.55F, -0.48F, 0.36F, -6, -25));
                r.add(f(s - 60, CURVE, 0.57F, -0.47F, 0.33F, -8, -28));
                // 刀口要落在画面里它的后背上，不往下扎到快捷栏后面去
                r.add(f(s, ANTIC, 0.21F, -0.27F, 0.79F, 7, -8));
                stabFollow(r, s, 0.18F, -0.29F, 0.84F, 10, 1400);
                r.add(f(1490, IN, 0.45F, -0.45F, 0.48F, -4, 10));
            }
            case THRALL_4 -> {
                // 揪住肩一刀捅穿，抽出来就翻滚：两只手都收到画面外，落地再抬起来
                l.add(f(270, OVER, -0.20F, -0.30F, 0.92F, 0, 0));
                l.add(f(s, CURVE, -0.16F, -0.26F, 0.70F, 6, 0));
                l.add(f(s + 190, CURVE, -0.14F, -0.24F, 0.92F, 0, 0));
                l.add(f(s + 340, IN, -0.55F, -0.95F, 0.45F, 0, 0));
                r.add(f(350, OVER, 0.42F, -0.50F, 0.58F, 0, -10));
                r.add(f(s - 200, CURVE, 0.48F, -0.47F, 0.42F, -6, -22));
                r.add(f(s - 90, CURVE, 0.53F, -0.45F, 0.36F, -10, -28));
                r.add(f(s, ANTIC, 0.18F, -0.31F, 0.79F, 14, -8));
                r.add(f(s + 80, CURVE, 0.15F, -0.32F, 0.85F, 17, 12));
                r.add(f(s + 190, IN, 0.42F, -0.42F, 0.50F, -4, 10));
                r.add(f(s + 340, IN, 0.62F, -0.95F, 0.40F, 0, 0));
                r.add(f(s + 700, CURVE, 0.62F, -0.95F, 0.40F, 0, 0));
            }
            case THRALL_5 -> {
                // 跃起时两手张开，头顶上往下看着它，刀往回一收再扎下去；落地前收走
                l.add(f(280, OVER, -0.45F, -0.55F, 0.70F, 0, 0));
                l.add(f(s, CURVE, -0.40F, -0.60F, 0.70F, 0, 0));
                l.add(f(1200, CURVE, -0.55F, -0.95F, 0.45F, 0, 0));
                r.add(f(280, OVER, 0.45F, -0.50F, 0.55F, 0, -10));
                r.add(f(s - 200, CURVE, 0.50F, 0.08F, 0.64F, -16, 0));
                r.add(f(s - 80, CURVE, 0.50F, 0.17F, 0.62F, -22, 0));
                // 人在它头顶上往下看，拳头停在画面右下、刃尖朝它扎。刃尖下俯别超过 30 度左右：前臂是绕拳头转的，
                // 俯得太狠胳膊肘那头会翘起来糊在镜头右上角
                r.add(f(s, ANTIC, 0.18F, -0.39F, 0.82F, 24, -4));
                r.add(f(s + 80, CURVE, 0.15F, -0.42F, 0.84F, 28, 7));
                r.add(f(s + 180, CURVE, 0.24F, -0.48F, 0.79F, 22, 30));
                r.add(f(s + 340, IN, 0.40F, -0.35F, 0.55F, -10, 0));
            }
            case THRALL_3 -> {
                // 左手按住后颈往下压，它往上顶时再压一下；刀甩过头顶住，一下砸下去、压着拧，抽刀时左手横着推
                l.add(f(300, OVER, -0.22F, -0.52F, 0.84F, 35, 0));
                l.add(f(400, CURVE, -0.22F, -0.55F, 0.80F, 38, 0));
                l.add(f(600, CURVE, -0.22F, -0.51F, 0.82F, 33, 0));
                l.add(f(680, OVER, -0.22F, -0.61F, 0.80F, 43, 0));
                l.add(f(s, CURVE, -0.22F, -0.63F, 0.80F, 45, 0));
                l.add(f(1450, CURVE, -0.22F, -0.62F, 0.80F, 45, 0));
                l.add(f(1560, OVER, 0.05F, -0.50F, 1.10F, 20, 0));
                l.add(f(1780, CURVE, -0.45F, -0.85F, 0.65F, 0, 0));
                r.add(f(400, CURVE, 0.45F, -0.55F, 0.55F, 0, -10));
                // 举过头时拳头出到画面右上角外面一点，不贴着镜头占半个画面
                r.add(f(s - 260, OVER, 0.50F, 0.10F, 0.64F, -16, 0));
                r.add(f(s - 120, CURVE, 0.50F, 0.17F, 0.62F, -22, 0));
                // 砸下去时拳头停在画面右下，刃尖往前下扎进它的后颈，胳膊不横在画面中间挡住刀口
                r.add(f(s, ANTIC, 0.16F, -0.34F, 0.73F, 27, -9));
                stabFollow(r, s, 0.13F, -0.37F, 0.77F, 30, 1450);
                r.add(f(1530, IN, 0.40F, -0.35F, 0.55F, -10, 0));
            }
            default -> {
                // 揪住肩往回拽，把它往刀上送；拧满一阵，拔刀的同时一把推开
                l.add(f(270, OVER, -0.20F, -0.30F, 0.92F, 0, 0));
                l.add(f(370, CURVE, -0.18F, -0.32F, 0.86F, 10, 0));
                l.add(f(560, OVER, -0.17F, -0.25F, 0.74F, 6, 0));
                l.add(f(s, CURVE, -0.16F, -0.27F, 0.70F, 6, 0));
                l.add(f(1380, CURVE, -0.16F, -0.28F, 0.71F, 6, 0));
                l.add(f(1450, OVER, -0.10F, -0.22F, 1.18F, -5, 0));
                l.add(f(1700, CURVE, -0.45F, -0.75F, 0.70F, 0, 0));
                r.add(f(350, OVER, 0.42F, -0.50F, 0.58F, 0, -10));
                r.add(f(s - 200, CURVE, 0.48F, -0.47F, 0.42F, -6, -22));
                r.add(f(s - 90, CURVE, 0.53F, -0.45F, 0.36F, -10, -28));
                r.add(f(s, ANTIC, 0.18F, -0.31F, 0.79F, 14, -8));
                stabFollow(r, s, 0.15F, -0.32F, 0.85F, 17, 1380);
                r.add(f(1440, IN, 0.42F, -0.42F, 0.50F, -4, 10));
            }
        }
        // 甩刀、放下
        r.add(f(1680, OUT, 0.60F, -0.72F, 0.55F, 10, 30));
        r.add(f(1900, SINE, 0.55F, -0.70F, 0.45F, 4, 15));
        l.add(f(1900, SINE, -0.55F, -0.88F, 0.50F, 0, 0));
        return new Key[][]{r.toArray(new Key[0]), l.toArray(new Key[0])};
    }

    /** 刺中以后：往里再送一点、拧刀、顶着 */
    private static void stabFollow(List<Key> r, int s, float x, float y, float z, float pitch, int holdUntil) {
        r.add(f(s + 80, SINE, x, y, z, pitch, 5));
        r.add(f(s + 280, SINE, x + 0.01F, y - 0.01F, z - 0.02F, pitch, 45));
        r.add(f(holdUntil, SINE, x + 0.01F, y - 0.01F, z - 0.03F, pitch, 40));
    }

    /**
     * 玄骸的第一人称：正常只演到 400 ms 切镜之前（伸手揪住它、刀抬起来）；机位放不下退回玩家镜头时，
     * 后面每一刀照同一个套路接着演
     */
    private static Key[][] lichFirstPerson(MercyPlan.Plan p, int[] stabs) {
        List<Key> r = new ArrayList<>(Arrays.asList(fpStart(true)));
        List<Key> l = new ArrayList<>(Arrays.asList(fpStart(false)));
        l.add(f(260, OUT, -0.18F, -0.20F, 0.95F, 0, 0));
        l.add(f(330, SINE, -0.16F, -0.24F, 0.88F, 8, 0));
        l.add(f(420, SINE, -0.16F, -0.20F, 0.80F, 6, 0));
        r.add(f(400, SINE, 0.42F, -0.50F, 0.56F, 0, -10));
        MercyTimeline.Outcome oc = MercyTimeline.outcome(p);
        for (int i = 0; i < stabs.length; i++) {
            int s = stabs[i];
            boolean last = i == stabs.length - 1;
            r.add(f(s - 200, SINE, 0.50F, -0.46F, 0.40F, -8, -25));
            r.add(f(s - 115, SINE, 0.53F, -0.45F, 0.36F, -10, -28));
            r.add(f(s, OUT, 0.12F, -0.36F, 1.00F, 6, 0));
            if (last && (oc == MercyTimeline.Outcome.FAIL || oc == MercyTimeline.Outcome.ADVANCE)) {
                int free = MercyTimeline.breakFreeMs(p);
                stabFollow(r, s, 0.10F, -0.37F, 1.06F, 8, free);
                // 被震开：刀被挣出来，两只手往外一甩
                r.add(f(free + 80, OUT, 0.62F, -0.30F, 0.30F, -20, 0));
                l.add(f(free, SINE, -0.16F, -0.21F, 0.80F, 6, 0));
                l.add(f(free + 80, OUT, -0.50F, -0.10F, 0.55F, -20, 0));
                r.add(f(free + 700, SINE, 0.40F, -0.48F, 0.55F, 0, -10));
                l.add(f(free + 700, SINE, -0.45F, -0.70F, 0.55F, 0, 0));
            } else {
                stabFollow(r, s, 0.10F, -0.37F, 1.06F, 8, s + 460);
                r.add(f(s + 620, IN, 0.45F, -0.42F, 0.45F, -6, -15));
            }
        }
        if (oc == MercyTimeline.Outcome.SUCCESS || oc == MercyTimeline.Outcome.CONVERT) {
            int end = stabs[stabs.length - 1];
            l.add(f(end + 330, SINE, -0.45F, -0.70F, 0.60F, 0, 0));
            r.add(f(end + 900, OUT, 0.60F, -0.72F, 0.55F, 10, 30));
            r.add(f(end + 1200, SINE, 0.50F, -0.66F, 0.50F, 4, 10));
        }
        return new Key[][]{r.toArray(new Key[0]), l.toArray(new Key[0])};
    }

    /** 第一人称：算右臂（{@code right}）或左臂此刻的位置 */
    static void firstPerson(MercyClient.Exec e, long t, boolean right, Arm out) {
        Track tr = e.pose;
        sampleFp(tr, right, t, FP);
        float x = FP[FX], y = FP[FY], z = FP[FZ], pitch = FP[FPITCH], roll = FP[FROLL];
        for (int i = 0; i < tr.stabs.length; i++) {
            long dt = t - tr.stabs[i];
            float w = tr.weight[i];
            float j = jolt(dt);
            float tm = tr.fpCurveR != null ? tremor2(tr, dt) : tremor(dt);
            if (right) {
                // 刺中：拳头往里多送一下再被顶回来；拧刀时手上抖
                z += 0.05F * w * j;
                y -= 0.015F * w * j;
                x += 0.005F * tm;
                y += 0.004F * tm;
                roll += 3.0F * tm;
            } else {
                // 左手往回拽
                z -= 0.03F * w * j;
                y += 0.01F * w * j;
            }
        }
        float s = strain(tr, t);
        if (right) {
            x += 0.004F * s;
            roll += 2.0F * s;
        }
        y += 0.006F * breath(tr, t, 0, right ? 0.0F : 0.6F);
        int exitEnd = e.handbackMs - 200;
        int exitStart = exitEnd - 400;
        if (t > exitStart) {
            // 交还前往下退出画面
            y -= 0.6F * sineEase(Math.min(1.0F, (t - exitStart) / (float) (exitEnd - exitStart)));
        }
        out.x = x;
        out.y = y;
        out.z = z;
        out.pitchDown = pitch;
        out.roll = roll;
    }

    /** 第一人称一只手这一刻的表值；新曲线下刃尖的俯仰晚拳头 15 ms、拧晚 25 ms，和第三人称的手腕一样 */
    private static void sampleFp(Track tr, boolean right, long t, float[] dst) {
        MercyCurve.Keys c = right ? tr.fpCurveR : tr.fpCurveL;
        if (c == null) {
            sample(right ? tr.fpRight : tr.fpLeft, t, dst);
            return;
        }
        dst[FX] = c.sample(FX, t);
        dst[FY] = c.sample(FY, t);
        dst[FZ] = c.sample(FZ, t);
        dst[FPITCH] = c.sample(FPITCH, t - 15);
        dst[FROLL] = c.sample(FROLL, t - 25);
    }

    private static float sineEase(float u) {
        float x = Mth.clamp(u, 0.0F, 1.0F);
        return (float) (0.5D - 0.5D * Math.cos(Math.PI * x));
    }
}
