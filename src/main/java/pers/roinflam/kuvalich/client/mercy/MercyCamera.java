package pers.roinflam.kuvalich.client.mercy;

import pers.roinflam.kuvalich.forge.MixinProbe;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.render.Camera;
import net.minecraft.client.Minecraft;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import javax.annotation.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderFrameEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLivingEvent;
import pers.roinflam.kuvalich.bus.event.client.ViewportEvent;
import pers.roinflam.kuvalich.mc112.hook.MouseLock;
import pers.roinflam.kuvalich.utils.LogUtil;
import java.nio.FloatBuffer;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.mercy.MercyBeats;
import pers.roinflam.kuvalich.mercy.MercyCameraPath;
import pers.roinflam.kuvalich.mercy.MercyPlan;
import pers.roinflam.kuvalich.mercy.MercyVariant;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;
import com.github.bsideup.jabel.Desugar;

/**
 * 处决运镜：只对本地处决者、只在玄骸处决、只在 {@code mercy_camera} 开着时接管相机
 *
 * <p>机位都在处决开始那一刻按世界帧算好（{@code Pl} 目标脚底、{@code Pe} 处决者站位、{@code F} 从目标指向处决者、
 * {@code S = Y × F}、{@code U} 向上），每个机位第一次切进去时做一次遮挡检测，之后机位本身不再逐帧算，免得镜头抖。
 * 镜头在 {@code +S} 一侧朝 {@code −S} 看时 {@code +F} 在画面左边，所以三套机位都是处决者在左、目标在中 / 右；
 * 成功收尾的跪地特写和第三人称都放在 {@code −S} 一侧，处决者在右，两个镜头之间不越轴。</p>
 *
 * <p>跟着目标走的量（离目标多远、看它哪个高度）按目标的站姿身高缩放，{@link #RIGS} 里的数是按玄骸（站高 3.4 格、
 * 倒地时头在 2 格上下）定的；以处决者为原点的量按玩家身材算，不缩放。处决者站得离目标很近（0.95~1.25 格），
 * 机位又要同时拍到两个人，所以每个机位都查一遍：镜头不能落在方块里、处决者身上、目标身体范围里，视线前段不能穿过
 * 处决者的头和身子；第三人称收尾还要查目标有没有挡住处决者的头和胸。挡住了先绕注视点往外侧转、再镜像到另一侧，
 * 都不行才允许被方块挡时往回收，最后才退回玩家镜头。</p>
 *
 * <p>朝向在角度事件最前面换成机位的（{@link #onCameraSetupFirst}），位置由 {@code MixinCameraMercy} 在
 * {@code EntityRenderer#orientCamera} 末尾改视图矩阵挪过去（1.12.2；注入落空时只转不移）；推镜（FOV）、震动、甩镜、滚转走
 * Forge 的视角事件。机位 FOV 是绝对值，不跟玩家的 FOV 设置（电影镜头要一致）。不做黑边、不做动态模糊。</p>
 *
 * <p>失败和「挣开站起」（这次验的几刀全对、还没到第三刀）在玄骸挣开之后都切宽镜头，看它和被推开的处决者：
 * 失败在判错那一格 + 2000 ms 切、看它化雾；挣开站起在最后那一格 + 1200 ms 切、看它站起来，2300 ms 交还。</p>
 *
 * <p>{@code mercy_camera_motion} 不是静态档时，排过轨迹的套路在本套机位上叠 {@link MercyCameraPath} 的推拉、绕、升降、
 * 滚转，注视点跟着处决者的整身位移走；轨迹各段的两头和中点切进来时查一遍遮挡，有一处过不了整段退回固定机位。
 * 宽甲入场时镜头从双人景推近，小体型背向时从玩家视角沿弧线推出去，失败和挣开站起切宽镜头用 350 ms
 * 移过去（路上被方块挡住时照旧硬切）；
 * 刀点上的切换、换到另一侧的特写和第三人称照旧硬切。静态档和没有这一层时逐帧一样。</p>
 *
 * <p>{@code mercy_camera} 关着时不接管位置，开始时切到原版第三人称背后视角、交还时切回；界面、压混音、声音照常。
 * 奴仆处决不切镜头，{@code thrall_third_person} 开着时同样整段切第三人称背后视角。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class MercyCamera {

    /** 跪地特写的压暗层 */
    public static final ResourceLocation SHADE_ID = KuvaIds.of(Reference.MOD_ID, "mercy_shade");
    private static final ResourceLocation VIGNETTE = KuvaIds.of(Reference.MOD_ID, "textures/gui/fx/vignette.png");

    /** 镜头分段 */
    public enum Shot {
        /** 玩家自己的镜头，不接管 */
        GAME,
        /** 侧面中近景 */
        A,
        /** 过肩近景 */
        B,
        /** 贴身仰拍 */
        C,
        /** 绕背：侧面再远一点，整段翻滚都在画里 */
        D,
        /** 踏背：低机位仰拍 */
        E,
        /** 折翼：它右前方偏低，荡身、拧、踏背腾起都在它右手边 */
        F,
        /** 断膝三方：它身后偏左，滑铲到它右后方、越背翻到左后方、前滚到右前方都在画里 */
        G,
        /** 三掠：它左前方偏高往下看，三次换位和三刀都在这一侧 */
        H,
        /** 成功：跪地特写 */
        CLOSEUP,
        /** 成功：腰际侧拍抽离 */
        THIRD,
        /** 感化收尾：双人侧面，跟着走开的人绕（{@link MercyConvertCam}） */
        CONVERT,
        /** 失败、挣开站起：宽镜头 */
        WIDE
    }

    private static final Shot[] SHOTS = Shot.values();

    private static final int SHAKE_MS = 260;
    private static final int SHAKE_HEAVY_MS = 360;
    /** 震动正弦的基础角频率：照 2.1 弧度 / tick，几路乘 1.7~3.9 后落在 11~26 Hz */
    private static final float SHAKE_RAD_PER_MS = 2.1F / 50.0F;
    private static final int FOV_IN_MS = 60;
    private static final int FOV_OUT_MS = 220;
    /** 注视点跟处决者的指数逼近时间常数 */
    private static final double FOLLOW_TAU_MS = 110.0D;

    /** 一个机位：位置、注视点、FOV；{@code ok} 为假时这一段退回玩家镜头 */
    @Desugar record ShotPose(Vec3d pos, Vec3d look, float fov, boolean ok) {
    }

    /**
     * 一个机位的定义：位置、注视点各是 (F, S, U) 三个系数，FOV 是绝对值。
     * 以目标脚底为原点的量按目标身高缩放；位置在 {@code fromExecutor}、注视点在 {@code lookFromExecutor} 时
     * 改以处决者站位为原点、按玩家身材不缩放
     */
    @Desugar record Rig(boolean fromExecutor, boolean lookFromExecutor, double pf, double ps, double pu, double lf, double ls,
               double lu, float fov) {
    }

    /**
     * 各机位，按 {@link Shot} 的顺序（GAME、WIDE 不查表）。
     * <ul>
     *   <li>A 侧面中近景：从处决者的右肩外侧看，两人都在画里；</li>
     *   <li>B 过肩：处决者右肩后上方，越过他的肩看背对着的目标的后颈；</li>
     *   <li>C 贴身仰拍：斜前方低机位往上看，目标整个头盔在画里；</li>
     *   <li>D 绕背：和 A 同一侧，离目标 3.8 格。处决者从镜头和目标之间翻过去，放在绕背的那一侧才看得到，
     *       放在另一侧翻滚全被目标挡住；</li>
     *   <li>E 踏背：正侧面、离目标 3.7 格，注视点在目标身体中心稍高处。处决者先在它背后、再蹲到它背上、最后闪到它正面，
     *       三处连同背上那一下的高度都在画里；</li>
     *   <li>F 折翼：在 {@code −S} 一侧、目标右前方离它 5 格的低机位。目标偏开站，处决者先在它右前方，荡到它右后方、
     *       再窜到它右手边，三处都在这一侧；机位放在 {@code +S} 一侧开场就被它挡住。注视点在目标往处决者站位挪 0.5 格，
     *       轨迹的跟人把它带到两人中间；</li>
     *   <li>G 断膝三方：在它身后偏左（{@code +S} 一侧）离注视点 4 格、略高。处决者先滑到它右后方，再从背上翻到左后方，
     *       最后滚到它右前方，三处从背后都看得到，侧翻那一圈的平面也差不多正对镜头；放在它正面会被它扑过来的身子挡住。
     *       从它左侧入画，避开举起的右手；</li>
     *   <li>H 三掠：在 {@code +S} 一侧、目标左前方先平视再升高。处决者开场在它左前方，
     *       掠到它左手边、扑到它背后、腾空越过头顶落到它右前方，第二刀扎的是折下去的后背，机位低了看不见入点。
     *       注视点往镜头这侧挪 0.5 格：放在中轴上时视线擦着处决者站位的头，整条轨迹都过不了遮挡检测、退回固定机位；</li>
     *   <li>跪地特写：正侧面（{@code −S} 一侧，目标的右手边、处决者的左手边），在两人中间、离中轴约 3.5 格，留出盔顶和肩甲的空间：
     *       跪着的目标和处决者都是侧身入画，处决者的头、两条胳膊和扎进目标身体的刀连成一个人。
     *       原先机位偏到处决者身后，只拍得到他的后脑勺和从目标肩甲两边伸出来的两只手，看着像拼了两个人；
     *       {@code +S} 一侧拍不到脸：目标搭在膝上的左臂和大肩甲正好挡在脸和刀前面（这一段也不画目标手里的武器，
     *       见 {@link #hidesTargetWeapon}）；</li>
     *   <li>腰际第三人称：同样在 {@code −S} 一侧，处决者左手边外侧 2.7 格，稍微仰拍。位置和注视点都以处决者为原点，
     *       各套路站距不同（0.95~1.25 格）时处决者在画里的位置不变。{@code +S} 一侧拍不全处决者：收尾时目标两臂环着他，
     *       那一侧低垂的头盔和胳膊正好挡在他的头和胸前面。</li>
     * </ul>
     */
    static final Rig[] RIGS = {
            null,
            new Rig(false, false, 1.18D, 3.53D, 2.10D, 0.12D, 0.0D, 1.55D, 67.0F),
            new Rig(true, false, 1.32D, 1.72D, 2.14D, -0.25D, 0.0D, 1.38D, 69.0F),
            new Rig(false, false, 1.97D, 2.96D, 1.59D, 0.09D, 0.0D, 2.17D, 73.0F),
            new Rig(false, false, 0.31D, 3.94D, 1.95D, 0.0D, 0.0D, 1.49D, 67.0F),
            new Rig(false, false, -0.16D, 3.71D, 1.93D, -0.15D, 0.0D, 1.72D, 69.0F),
            new Rig(false, false, 3.27D, -3.72D, 2.10D, 0.48D, 0.0D, 1.48D, 60.0F),
            new Rig(false, false, -4.28D, 1.48D, 2.12D, -0.2D, 0.0D, 1.52D, 62.0F),
            new Rig(false, false, 4.50D, 2.05D, 2.19D, 0.64D, 0.56D, 1.64D, 60.0F),
            new Rig(false, false, 0.90D, -3.54D, 1.94D, 0.42D, 0.0D, 1.66D, 58.0F),
            new Rig(true, true, 0.47D, -2.71D, 1.26D, -0.65D, 0.0D, 1.51D, 67.0F),
            null,
            null
    };

    /** 机位表按这个站姿身高定（玄骸） */
    private static final double REF_HEIGHT = 3.4D;
    /** 处决者（按玩家身材）：头的球心离脚底多高、往目标那边探出多少、半径；身子是脚底到肩的一根粗杆 */
    private static final double EXEC_HEAD_U = 1.7D;
    /** 判错、挣开时拉开多少（推拉比例） */
    private static final float ESCAPE_PULL = 0.3F;
    private static final double EXEC_HEAD_F = -0.2D;
    private static final double EXEC_HEAD_R = 0.42D;
    private static final double EXEC_BODY_LO = 0.1D;
    private static final double EXEC_BODY_HI = 1.35D;
    private static final double EXEC_BODY_R = 0.33D;
    /** 处决者胸口离脚底多高、往目标那边探出多少 */
    private static final double EXEC_CHEST_U = 1.25D;
    private static final double EXEC_CHEST_F = -0.1D;
    /** 查处决者有没有被目标挡住时，连线最后贴着处决者的这一段不算 */
    private static final double EXEC_SKIP = 0.25D;
    /** 跪着的目标当一根竖杆：从脚底往上多高到多高（按站高 3.4 格的玄骸定，随目标身高缩放）、半径占宽度的比例 */
    private static final double TARGET_BODY_LO = 0.3D;
    private static final double TARGET_KNEEL_TOP = 2.4D;
    private static final double TARGET_BODY_R = 0.45D;
    /** 视线最后这一段（贴着注视点）不查处决者：注视点本来就在两人之间 */
    private static final double SIGHT_SKIP = 0.3D;
    /** 镜头离目标中轴至少这么远（按目标宽度的倍数）：再近就钻进它张开的胳膊、盔甲里了 */
    private static final double TARGET_CLEAR = 0.75D;
    /** 弧线进机位时起点的注视点至少在眼前多远 */
    private static final double ENTRY_LOOK_REACH = 3.0D;
    /** 进机位时镜头离处决者头的球心不到这么远就不画他的头（不然满屏是从里面看的脸） */
    private static final double ENTRY_HIDE_HEAD = EXEC_HEAD_R + 0.15D;
    /** 挡住时绕注视点往外侧转的角度，依次试 */
    private static final double[] SWING_DEG = {0.0D, 15.0D, 30.0D, 45.0D, 60.0D};

    /** 每场处决自己的镜头状态 */
    static final class ShotCache {
        /** 开始那一刻的 mercy_camera */
        boolean cameraOn;
        boolean switched;
        /** 1.12.2：原来的 {@code thirdPersonView}，−1 = 没记 */
        int saved = -1;
        /** 目标站姿身高 ÷ {@link #REF_HEIGHT} */
        double unit = 1.0D;
        /** 目标站姿高、宽（格） */
        double targetHeight = REF_HEIGHT;
        double targetWidth = 1.75D;
        final ShotPose[] poses = new ShotPose[SHOTS.length];
        /** 开始那一刻的 mercy_camera_motion */
        MercyCameraPath.Motion motion = MercyCameraPath.Motion.STATIC;
        /** 轨迹、进机位、切宽镜头的遮挡：0 还没查，1 能走，-1 退回硬切 / 固定机位 */
        byte pathState, entryState, wideState, escapeState;
        /** 注视点跟人的偏移（已经平滑过），和它上一次更新时的真实钟、轨迹段 */
        double fx, fy, fz;
        long followRaw = -1L;
        int followSeg = -1;
        /** 这一帧轨迹给的滚转 */
        float roll;
    }

    // 这一帧给 Mixin 的结果（只在渲染线程用，不分配）
    private static double outX, outY, outZ;
    private static float outYaw, outPitch;
    /** 这一帧在走弧线进机位 */
    private static boolean arcEntryFrame;
    /** 这一帧藏了处决者的头，画完放回去 */
    @Nullable
    private static ModelPlayer hiddenHead;
    private static boolean hatWasVisible;

    // 1.12.2：角度在 CameraSetup 事件里换（不靠注入），机位由 MixinCameraMercy 在 orientCamera 末尾改视图矩阵的平移。
    // 这一帧原版镜头的偏航（事件改之前），flippedEye 当成 1.20.1 的 camera.getYRot() 用
    private static float vanillaYaw;
    /** 这一帧接管了：orientCamera 末尾要移机位 */
    private static boolean overrideFrame;
    /** orientCamera 开头的注入这一帧跑到了（落空时整场只转角度） */
    private static boolean orientHeadSeen;
    private static boolean preRead;
    private static boolean warnedNoOrient;
    private static final float[] VIEW_PRE = new float[16];
    private static final float[] VIEW_TAIL = new float[16];
    private static final float[] VIEW_OUT = new float[16];
    private static final FloatBuffer VIEW_BUF = BufferUtils.createFloatBuffer(16);

    // mouseHelper 被别的模组换过、装不上 MouseLock 时：每帧开头记下视角，鼠标转完再拧回去
    private static boolean mouseFallback;
    private static boolean mouseFallbackArmed;
    private static float lockYaw, lockPitch, lockYawO, lockPitchO;

    /**
     * 开发命令 {@code /kuvafxc mercyorbit} 摆的固定机位：绕目标转的角度（0 = 处决者那一侧，90 = 侧面）、离目标多远、
     * 镜头和注视点离地多高（平视）。距离不大于 0 就是关着
     */
    static float devOrbitAngle, devOrbitDist, devOrbitHeight;

    private MercyCamera() {
    }

    // ==================== 分段 ====================

    /** 这一场会不会接管相机 */
    static boolean takesOver(MercyClient.Exec e) {
        return e.cinematic && e.shots.cameraOn;
    }

    /** 本地处决者此刻在哪个机位；没有本地处决时是 {@link Shot#GAME}（处决界面据此在宽镜头里不画三格） */
    public static Shot currentShot() {
        MercyClient.Exec e = MercyClient.local();
        return e == null ? Shot.GAME : shotAt(e, e.elapsed());
    }

    /** 贴身演出期间收起目标武器，防止长柄遮住接触位置。旁观者与处决者看到同一套动作。 */
    public static boolean hidesTargetWeapon(int entityId) {
        MercyClient.Exec scene = MercyClient.byTarget(entityId);
        return scene != null && !scene.handedBack && !scene.variant.thrall;
    }

    static Shot shotAt(MercyClient.Exec e, long t) {
        Shot s = plannedShot(e, t);
        if (s == Shot.GAME) {
            return s;
        }
        if (s == Shot.CONVERT && !pose(e, s).ok) {
            // 侧面哪一档都放不下：留在跪地特写里看完
            s = Shot.CLOSEUP;
        }
        return pose(e, s).ok ? s : Shot.GAME;
    }

    private static Shot plannedShot(MercyClient.Exec e, long t) {
        if (!takesOver(e)) return Shot.GAME;
        if (t >= 0 && !e.variant.thrall && t < MercyBeats.lich(e.variant).cutIn && startsInFrame(e)) {
            return own(e.variant);
        }
        return plannedShot(e.plan, e.handbackMs, t);
    }

    /** 贴身时视线会扎进正面的护肩或背面的气囊。这两种开场都直接给双人景。 */
    private static boolean startsInFrame(MercyClient.Exec e) {
        return e.variant.facing == MercyVariant.Facing.TOWARD || e.shots.targetWidth >= 1.5D;
    }

    /** 照计划这一刻该用哪个机位（不看地形放不放得下） */
    static Shot plannedShot(MercyPlan.Plan plan, int handbackMs, long t) {
        if (plan.variant().thrall) {
            return Shot.GAME;
        }
        MercyBeats.Lich b = MercyBeats.lich(plan.variant());
        // 正面时玩家的眼睛几乎埋在护肩里，从起手就用双人机位。腕刃、界面仍按 cutIn 出现。
        if (t < 0 || t >= handbackMs || (t < b.cutIn && plan.variant().facing != MercyVariant.Facing.TOWARD)) {
            return Shot.GAME;
        }
        Shot own = own(plan.variant());
        return switch (MercyTimeline.outcome(plan)) {
            case SUCCESS -> t < b.closeup ? own : t < b.third ? Shot.CLOSEUP : Shot.THIRD;
            // 感化不切第三人称：拔刀还在特写里，后跃时切双人侧面
            case CONVERT -> t < b.closeup ? own : t < b.convertCut ? Shot.CLOSEUP : Shot.CONVERT;
            case ADVANCE, FAIL -> t < MercyTimeline.wideFromMs(plan) ? own : Shot.WIDE;
            case THRALL -> Shot.GAME;
        };
    }

    private static Shot own(MercyVariant v) {
        return switch (v.camera) {
            case 1 -> Shot.B;
            case 2 -> Shot.C;
            case 3 -> Shot.D;
            case 4 -> Shot.E;
            case 5 -> Shot.F;
            case 6 -> Shot.G;
            case 7 -> Shot.H;
            default -> Shot.A;
        };
    }

    // ==================== 机位 ====================

    private static ShotPose pose(MercyClient.Exec e, Shot s) {
        ShotPose p = e.shots.poses[s.ordinal()];
        if (p == null) {
            p = fit(e, s);
            e.shots.poses[s.ordinal()] = p;
        }
        return p;
    }

    /**
     * 算机位并做遮挡检测：先在本侧绕注视点往外转着试，再镜像到另一侧试，都要求镜头和注视点之间没有方块；
     * 还不行就允许被方块挡、放到交点往回 0.2 格（离注视点不到 0.8 格的不要），再按同样的顺序试一遍；都不行退回玩家镜头
     */
    private static ShotPose fit(MercyClient.Exec e, Shot s) {
        if (s == Shot.CONVERT) {
            return MercyConvertCam.fit(e);
        }
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 2; i++) {
                int side = i == 0 ? e.side : -e.side;
                ShotPose base = place(e, s, side);
                for (double deg : SWING_DEG) {
                    ShotPose p = check(e, s, swing(e, base.pos(), base.look(), side, deg), base.look(), base.fov(),
                            pass == 1);
                    if (p != null) {
                        return p;
                    }
                }
            }
        }
        ShotPose p = place(e, s, 1);
        return new ShotPose(p.pos(), p.look(), p.fov(), false);
    }

    /** 机位在本侧（{@code side} = 1）或镜像到另一侧（-1）时的位置和注视点 */
    private static ShotPose place(MercyClient.Exec e, Shot s, int side) {
        double u = e.shots.unit;
        if (s == Shot.WIDE) {
            // 离玄骸 ≈5.4 格的低机位，在它背后那一侧，看玄骸和被推开后的处决者（失败 Pe + 1.5F，挣开站起 Pe + 1.0F）的中点
            Vec3d pushed = e.pe.add(e.f.scale(MercyTimeline.pushDistance(e.plan)));
            Vec3d mid = e.pl.add(pushed).scale(0.5D);
            return new ShotPose(frame(e, e.pl, -4.2D * u, 3.4D * u * side, 0.6D * u), mid.addVector(0.0D, 1.2D * u, 0.0D),
                    70.0F, true);
        }
        Rig r = RIGS[s.ordinal()];
        Vec3d look = r.lookFromExecutor() ? frame(e, e.pe, r.lf(), r.ls() * side, r.lu())
                : frame(e, e.pl, r.lf() * u, r.ls() * u * side, r.lu() * u);
        Vec3d pos = r.fromExecutor() ? frame(e, e.pe, r.pf(), r.ps() * side, r.pu())
                : frame(e, e.pl, r.pf() * u, r.ps() * u * side, r.pu() * u);
        return new ShotPose(pos, look, r.fov(), true);
    }

    private static Vec3d frame(MercyClient.Exec e, Vec3d o, double kf, double ks, double ku) {
        return o.add(e.f.scale(kf)).add(e.s.scale(ks)).addVector(0.0D, ku, 0.0D);
    }

    /** 把镜头绕过注视点的竖轴往外侧（{@code F} 转向 {@code side·S}）转 {@code deg} 度，高度不变 */
    private static Vec3d swing(MercyClient.Exec e, Vec3d pos, Vec3d look, int side, double deg) {
        if (deg == 0.0D) {
            return pos;
        }
        Vec3d v = pos.subtract(look);
        double a = v.dotProduct(e.f);
        double b = v.dotProduct(e.s) * side;
        double r = Math.toRadians(deg);
        double c = Math.cos(r);
        double sn = Math.sin(r);
        double a2 = a * c - b * sn;
        double b2 = (a * sn + b * c) * side;
        return look.add(e.f.scale(a2)).add(e.s.scale(b2)).addVector(0.0D, v.y, 0.0D);
    }

    /** 方块、处决者、目标都没挡着就给出这个机位；{@code allowClip} 时被方块挡住的往回收到交点前 */
    @Nullable
    private static ShotPose check(MercyClient.Exec e, Shot s, Vec3d pos, Vec3d look, float fov, boolean allowClip) {
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient level = mc.world;
        if (level != null && mc.player != null) {
            RayTraceResult hit = clip(level, look, pos);
            if (hit != null) {
                if (!allowClip) {
                    return null;
                }
                Vec3d dir = pos.subtract(look);
                double len = dir.lengthVector();
                if (len < 1.0E-4D) {
                    return null;
                }
                pos = hit.hitVec.subtract(dir.scale(0.2D / len));
                if (pos.distanceTo(look) < 0.8D) {
                    return null;
                }
            }
        }
        if (!clearOfBodies(e, pos, look, executorAt(e, s))) {
            return null;
        }
        return s != Shot.THIRD || executorInView(e, pos) ? new ShotPose(pos, look, fov, true) : null;
    }

    /**
     * 查视线时处决者站在哪。宽镜头那时他已经被推开了，注视点就在两人中间、离原站位不到 0.2 格，
     * 按原站位查视线必定穿过他的身子，宽镜头永远放不下。静态档照旧按原站位（要和改之前一样）
     */
    private static Vec3d executorAt(MercyClient.Exec e, Shot s) {
        if (s == Shot.WIDE && e.shots.motion != MercyCameraPath.Motion.STATIC) {
            return e.pe.add(e.f.scale(MercyTimeline.pushDistance(e.plan)));
        }
        return e.pe;
    }

    private static boolean clearOfTarget(MercyClient.Exec e, Vec3d pos) {
        return MercyCameraPath.outsideColumn(pos, e.pl, TARGET_CLEAR * e.shots.targetWidth,
                e.pl.y + e.shots.targetHeight + 0.3D);
    }

    private static Vec3d executorHead(Vec3d pe, MercyClient.Exec e) {
        return pe.add(e.f.scale(EXEC_HEAD_F)).addVector(0.0D, EXEC_HEAD_U, 0.0D);
    }

    /**
     * 镜头不在目标身体范围里，视线（去掉贴着注视点的一小段）不穿过处决者的头和身子。
     * 处决者一般按站位算（整场锁在那里），头往目标那边探出一点（各套路出刀时都前倾）
     */
    private static boolean clearOfBodies(MercyClient.Exec e, Vec3d pos, Vec3d look, Vec3d pe) {
        if (!clearOfTarget(e, pos)) {
            return false;
        }
        Vec3d dir = pos.subtract(look);
        double len = dir.lengthVector();
        if (len <= SIGHT_SKIP) {
            return false;
        }
        Vec3d from = look.add(dir.scale(SIGHT_SKIP / len));
        if (segmentPointDistance(from, pos, executorHead(pe, e)) < EXEC_HEAD_R) {
            return false;
        }
        return segmentSegmentDistance(from, pos, pe.addVector(0.0D, EXEC_BODY_LO, 0.0D),
                pe.addVector(0.0D, EXEC_BODY_HI, 0.0D)) >= EXEC_BODY_R;
    }

    /**
     * 第三人称收尾要拍到处决者：镜头到处决者头、胸的连线不能穿过跪着的目标的身子。
     * 目标按一根竖杆算（脚底往上到跪姿的头顶，半径按宽度），连线最后贴着处决者的一小段不算，他本来就站在目标身前
     */
    private static boolean executorInView(MercyClient.Exec e, Vec3d pos) {
        double u = e.shots.unit;
        double r = TARGET_BODY_R * e.shots.targetWidth;
        Vec3d lo = e.pl.addVector(0.0D, TARGET_BODY_LO * u, 0.0D);
        Vec3d hi = e.pl.addVector(0.0D, TARGET_KNEEL_TOP * u, 0.0D);
        for (int i = 0; i < 2; i++) {
            Vec3d p = i == 0 ? e.pe.add(e.f.scale(EXEC_HEAD_F)).addVector(0.0D, EXEC_HEAD_U, 0.0D)
                    : e.pe.add(e.f.scale(EXEC_CHEST_F)).addVector(0.0D, EXEC_CHEST_U, 0.0D);
            Vec3d d = p.subtract(pos);
            double len = d.lengthVector();
            if (len <= EXEC_SKIP) {
                return false;
            }
            Vec3d end = pos.add(d.scale((len - EXEC_SKIP) / len));
            if (segmentSegmentDistance(pos, end, lo, hi) < r) {
                return false;
            }
        }
        return true;
    }

    private static double segmentPointDistance(Vec3d a, Vec3d b, Vec3d p) {
        Vec3d d = b.subtract(a);
        double l2 = d.lengthSquared();
        double t = l2 < 1.0E-9D ? 0.0D : Mth.clamp(p.subtract(a).dotProduct(d) / l2, 0.0D, 1.0D);
        return a.add(d.scale(t)).distanceTo(p);
    }

    /** 两条线段之间的最短距离（只在切机位时算几次） */
    private static double segmentSegmentDistance(Vec3d p1, Vec3d q1, Vec3d p2, Vec3d q2) {
        Vec3d d1 = q1.subtract(p1);
        Vec3d d2 = q2.subtract(p2);
        Vec3d r = p1.subtract(p2);
        double a = d1.lengthSquared();
        double e = d2.lengthSquared();
        double f = d2.dotProduct(r);
        if (a < 1.0E-9D && e < 1.0E-9D) {
            return p1.distanceTo(p2);
        }
        double s;
        double t;
        if (a < 1.0E-9D) {
            s = 0.0D;
            t = Mth.clamp(f / e, 0.0D, 1.0D);
        } else {
            double c = d1.dotProduct(r);
            if (e < 1.0E-9D) {
                t = 0.0D;
                s = Mth.clamp(-c / a, 0.0D, 1.0D);
            } else {
                double b = d1.dotProduct(d2);
                double denom = a * e - b * b;
                s = denom > 1.0E-9D ? Mth.clamp((b * f - c * e) / denom, 0.0D, 1.0D) : 0.0D;
                t = (b * s + f) / e;
                if (t < 0.0D) {
                    t = 0.0D;
                    s = Mth.clamp(-c / a, 0.0D, 1.0D);
                } else if (t > 1.0D) {
                    t = 1.0D;
                    s = Mth.clamp((b - c) / a, 0.0D, 1.0D);
                }
            }
        }
        return p1.add(d1.scale(s)).distanceTo(p2.add(d2.scale(t)));
    }

    // ==================== 轨迹、跟人、过渡 ====================

    private static final float[] MOVE = new float[MercyCameraPath.CHANNELS];
    private static final MercyPose.Body BODY = new MercyPose.Body();

    /** 本套机位在这一场里交给下一个镜头的时刻 */
    private static int windowEnd(MercyClient.Exec e) {
        return switch (MercyTimeline.outcome(e.plan)) {
            case SUCCESS, CONVERT -> MercyBeats.lich(e.variant).closeup;
            case ADVANCE, FAIL -> MercyTimeline.wideFromMs(e.plan);
            case THRALL -> e.handbackMs;
        };
    }

    /** 在固定机位上叠推拉、绕、升降；注视点只按套路挪一个定值，不随时间动 */
    private static ShotPose moved(MercyClient.Exec e, ShotPose base, float[] m) {
        Vec3d look = base.look().addVector(0.0D, -MercyCameraPath.lookDrop(e.variant) * e.shots.unit, 0.0D);
        Vec3d pos = base.pos();
        float shift = MercyCameraPath.lookSide(e.variant);
        if (shift != 0.0F && e.shots.motion == MercyCameraPath.Motion.FULL) {
            double side = pos.subtract(look).dotProduct(e.s) >= 0.0D ? 1.0D : -1.0D;
            look = look.add(e.s.scale(side * shift * e.shots.unit));
        }
        // 贴身时从手腕一侧看过去，避开背甲。折翼第二拍两人贴近地面，从侧面看才不会叠在一起。
        float orbit = m[MercyCameraPath.ORBIT];
        float rise = m[MercyCameraPath.RISE];
        float dolly = m[MercyCameraPath.DOLLY];
        if (e.variant == MercyVariant.LICH_A) {
            if (orbit < 0.0F) orbit *= -0.74F;
            if (rise < 0.0F) rise *= 0.31F;
            dolly *= 0.78F;
        } else if (e.variant == MercyVariant.LICH_C) {
            orbit *= 0.21F;
            dolly *= 0.84F;
        } else if (e.variant == MercyVariant.LICH_D && orbit < 0.0F && rise < 0.0F) {
            orbit += 1.46F * -orbit * Mth.clamp(-rise * 2.0F, 0.0F, 1.0F);
            rise *= 0.42F;
        } else if (e.variant == MercyVariant.LICH_F) {
            orbit *= -0.88F;
            rise *= 0.71F;
            dolly *= 0.68F;
        } else if (e.variant == MercyVariant.LICH_H) {
            rise *= 0.66F;
        }
        if (orbit != 0.0F) {
            int side = pos.subtract(look).dotProduct(e.s) >= 0.0D ? 1 : -1;
            pos = swing(e, pos, look, side, -orbit);
        }
        if (rise != 0.0F) {
            pos = pos.addVector(0.0D, rise * e.shots.unit, 0.0D);
        }
        if (dolly != 0.0F) {
            pos = look.add(pos.subtract(look).scale(1.0D - dolly));
        }
        return new ShotPose(pos, look, base.fov(), true);
    }

    /** 轨迹各段两头和中点都过得了遮挡检测才走轨迹，第一次用到时查 */
    private static boolean pathOk(MercyClient.Exec e, Shot s, ShotPose base, int lastStab) {
        ShotCache c = e.shots;
        if (c.pathState == 0) {
            c.pathState = 1;
            for (int ms : MercyCameraPath.checkTimes(e.variant, lastStab, windowEnd(e))) {
                if (!MercyCameraPath.sample(e.variant, lastStab, c.motion, ms, ms + 10_000L, MOVE)) {
                    break;
                }
                ShotPose q = moved(e, base, MOVE);
                if (check(e, s, q.pos(), q.look(), q.fov(), false) == null) {
                    c.pathState = -1;
                    break;
                }
            }
        }
        return c.pathState > 0;
    }

    /**
     * 本套机位此刻的位置和注视点：排过轨迹的叠上轨迹和跟人。{@code live} 时顺带更新跟人的平滑和这一帧的滚转；
     * 不更新时注视点用上一次的跟人偏移（切宽镜头时从这里起步，不跳）
     */
    private static ShotPose ownMoved(MercyClient.Exec e, Shot s, long t, long raw, boolean live) {
        ShotPose base = pose(e, s);
        int last = MercyTimeline.lastStab(e.plan);
        if (!pathOk(e, s, base, last)
                || !MercyCameraPath.sample(e.variant, last, e.shots.motion, t, raw, MOVE)) {
            return base;
        }
        MOVE[MercyCameraPath.DOLLY] -= escapePull(e, s, base, t);
        ShotPose q = moved(e, base, MOVE);
        if (live) {
            e.shots.roll = MOVE[MercyCameraPath.ROLL];
            follow(e, t, raw, MOVE[MercyCameraPath.FOLLOW], MercyCameraPath.segment(e.variant, last, t));
        }
        return new ShotPose(q.pos(), q.look().addVector(e.shots.fx, e.shots.fy, e.shots.fz), q.fov(), true);
    }

    /**
     * 判错、挣开时玄骸从蹲着一下站起来，近景装不下它，头出画、身子贴着镜头；从挣开到切宽镜头之间慢慢拉开。
     * 拉到头的位置先查一次遮挡，过不了就不拉
     */
    private static float escapePull(MercyClient.Exec e, Shot s, ShotPose base, long t) {
        int from = MercyTimeline.breakFreeMs(e.plan);
        // 折翼挣开后 100 ms 就切宽镜头，这么短拉开只会顿一下
        if (from < 0 || t <= from || e.variant == MercyVariant.LICH_F) {
            return 0.0F;
        }
        if (e.shots.escapeState == 0) {
            float d = MOVE[MercyCameraPath.DOLLY];
            MOVE[MercyCameraPath.DOLLY] = d - ESCAPE_PULL;
            ShotPose far = moved(e, base, MOVE);
            MOVE[MercyCameraPath.DOLLY] = d;
            e.shots.escapeState = (byte) (check(e, s, far.pos(), far.look(), far.fov(), false) != null ? 1 : -1);
        }
        if (e.shots.escapeState < 0) {
            return 0.0F;
        }
        float x = Mth.clamp((t - from) / (float) (MercyTimeline.wideFromMs(e.plan) - from), 0.0F, 1.0F);
        return ESCAPE_PULL * x * x * (3.0F - 2.0F * x);
    }

    /**
     * 注视点跟处决者的整身位移（上步、蹬开），上下只跟一半；按真实钟指数逼近，和帧率无关。切到下一段时直接对齐
     */
    private static void follow(MercyClient.Exec e, long t, long raw, float w, int seg) {
        double tx = 0.0D, ty = 0.0D, tz = 0.0D;
        if (w > 0.0F && e.pose != null && MercyPose.body(e, t, BODY)) {
            double k = w * BODY.blend;
            tx = (BODY.x - e.pe.x) * k;
            ty = (BODY.y - e.pe.y) * k * 0.5D;
            tz = (BODY.z - e.pe.z) * k;
        }
        ShotCache c = e.shots;
        if (c.followSeg != seg || c.followRaw < 0L || raw < c.followRaw) {
            c.fx = tx;
            c.fy = ty;
            c.fz = tz;
        } else {
            double a = 1.0D - Math.exp(-(raw - c.followRaw) / FOLLOW_TAU_MS);
            c.fx += (tx - c.fx) * a;
            c.fy += (ty - c.fy) * a;
            c.fz += (tz - c.fz) * a;
        }
        c.followRaw = raw;
        c.followSeg = seg;
    }

    /** 从玩家视角推出去进机位走到几成（已缓动）；不在这一段是 −1 */
    private static float entryProgress(MercyClient.Exec e, long t) {
        if (startsInFrame(e)) return -1.0F;
        long since = t - MercyBeats.lich(e.variant).cutIn;
        boolean arc = entryArc(e);
        int ms = arc ? MercyCameraPath.ENTRY_ARC_MS : MercyCameraPath.ENTRY_MS;
        if (since < 0L || since >= ms) {
            return -1.0F;
        }
        return arc ? MercyCameraPath.entryEase(since / (float) ms) : outCubic(since / (float) ms);
    }

    /** 排过轨迹的套路进机位绕注视点走弧线；别的套路还是直线推出去（等它们排轨迹时一起换） */
    private static boolean entryArc(MercyClient.Exec e) {
        return MercyCameraPath.has(e.variant);
    }

    /**
     * 路上没有方块才推出去，否则照旧硬切。弧线逐段查方块，离开处决者的头以后各点都要在目标身体范围外；
     * 直线只查眼睛到机位、半路到注视点
     */
    private static boolean entryOk(MercyClient.Exec e, Vec3d eye, Vec3d eyeLook, Vec3d pos, Vec3d look) {
        ShotCache c = e.shots;
        if (c.entryState == 0) {
            c.entryState = 1;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.world != null && mc.player != null) {
                if (entryArc(e) && e.variant.facing == MercyVariant.Facing.TOWARD && pos.subtract(look).dotProduct(e.s) < 0.0D) {
                    // 面对面的套路机位换到了目标右手边（贴墙时），弧线要从它举着的武器里穿过去；武器长短各异查不了，照旧硬切。
                    // 背对的套路机位在处决者身后，碰不到它的武器
                    c.entryState = -1;
                } else if (entryArc(e)) {
                    Vec3d prev = eye;
                    for (int i = 1; i <= MercyCameraPath.ENTRY_SAMPLES && c.entryState > 0; i++) {
                        float x = i / (float) MercyCameraPath.ENTRY_SAMPLES;
                        Vec3d p = MercyCameraPath.entryArc(eye, eyeLook, pos, look, x);
                        if (blocked(mc, prev, p) || (i == MercyCameraPath.ENTRY_SAMPLES / 2
                                && blocked(mc, lerp(eyeLook, look, x), p))) {
                            c.entryState = -1;
                        }
                        prev = p;
                    }
                    if (c.entryState > 0 && !MercyCameraPath.entryClear(eye, eyeLook, pos, look,
                            executorHead(e.pe, e), EXEC_HEAD_R, e.pl, TARGET_CLEAR * e.shots.targetWidth,
                            e.pl.y + e.shots.targetHeight + 0.3D)) {
                        c.entryState = -1;
                    }
                } else {
                    Vec3d mid = lerp(eye, pos, 0.5D);
                    if (blocked(mc, eye, pos) || blocked(mc, look, mid)) {
                        c.entryState = -1;
                    }
                }
            }
        }
        return c.entryState > 0;
    }

    private static boolean blocked(Minecraft mc, Vec3d a, Vec3d b) {
        return clip(mc.world, a, b) != null;
    }

    /**
     * 1.12.2 没有 ClipContext：不认液体、跳过没有碰撞箱的方块（草、花），对上 1.20.1 的 VISUAL + Fluid.NONE。
     * 没打中方块时是 null
     */
    @Nullable
    static RayTraceResult clip(WorldClient level, Vec3d from, Vec3d to) {
        RayTraceResult r = level.rayTraceBlocks(from, to, false, true, false);
        return r != null && r.typeOfHit == RayTraceResult.Type.BLOCK ? r : null;
    }

    static Vec3d lerp(Vec3d a, Vec3d b, double t) {
        return new Vec3d(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t);
    }

    /** 切宽镜头的过渡走到几成（已缓动）；不在这一段是 −1 */
    private static float wideProgress(MercyClient.Exec e, long t) {
        int from = MercyTimeline.wideFromMs(e.plan);
        long since = t - from;
        if (from < 0 || since < 0L || since >= MercyCameraPath.WIDE_BLEND_MS) {
            return -1.0F;
        }
        return sine(since / (float) MercyCameraPath.WIDE_BLEND_MS);
    }

    /** 切宽镜头前最后一刻本套机位的样子；本套机位没用上（退回了玩家镜头）时是 null */
    @Nullable
    private static ShotPose wideFrom(MercyClient.Exec e) {
        Shot o = own(e.variant);
        if (!pose(e, o).ok()) {
            return null;
        }
        long t = MercyTimeline.wideFromMs(e.plan) - 1L;
        return ownMoved(e, o, t, t + 10_000L, false);
    }

    /**
     * 镜头走的那条线上没有方块、半路的视线没被方块挡、路上几点都不在目标身子里才移过去，否则照旧硬切。
     * 不查处决者：过渡时他已经被推开，注视点正从两人中间往他那边移，按哪个站位查都会误判
     */
    private static boolean wideOk(MercyClient.Exec e, ShotPose from, Vec3d pos, Vec3d look) {
        ShotCache c = e.shots;
        if (c.wideState == 0) {
            c.wideState = 1;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.world != null && mc.player != null) {
                Vec3d mid = lerp(from.pos(), pos, 0.5D);
                if (blocked(mc, from.pos(), pos) || blocked(mc, lerp(from.look(), look, 0.5D), mid)) {
                    c.wideState = -1;
                }
            }
            for (int i = 1; i < 4 && c.wideState > 0; i++) {
                if (!clearOfTarget(e, lerp(from.pos(), pos, i / 4.0D))) {
                    c.wideState = -1;
                }
            }
        }
        return c.wideState > 0;
    }

    /** 机位的 FOV；进机位、切宽镜头的过渡里从上一个镜头的 FOV 渐变过来 */
    private static float shotFov(MercyClient.Exec e, Shot s, long t, float gameFov) {
        float fov = pose(e, s).fov;
        if (e.shots.motion == MercyCameraPath.Motion.STATIC) {
            return fov;
        }
        if (s == own(e.variant)) {
            int cut = MercyBeats.lich(e.variant).cutIn;
            if (t < cut && startsInFrame(e)) {
                float wide = e.shots.motion == MercyCameraPath.Motion.FULL ? 6.0F : 2.5F;
                return fov + wide * (1.0F - sine(t / (float) cut));
            }
            float x = entryProgress(e, t);
            if (x >= 0.0F && e.shots.entryState >= 0) {
                return Mth.lerp(x, gameFov, fov);
            }
        } else if (s == Shot.WIDE) {
            float x = wideProgress(e, t);
            ShotPose o = pose(e, own(e.variant));
            if (x >= 0.0F && e.shots.wideState >= 0 && o.ok()) {
                return Mth.lerp(x, o.fov(), fov);
            }
        }
        return fov;
    }

    private static float shakeScale(MercyClient.Exec e) {
        float k = EffectsDisplayConfig.mercyShake();
        return e.shots.motion == MercyCameraPath.Motion.REDUCED ? k * MercyCameraPath.REDUCED_SHAKE : k;
    }

    // ==================== 视角类型 ====================

    /** 处决开始：不接管时（关了电影镜头、奴仆第三人称选项）当场切原版第三人称背后视角 */
    static void onBegin(MercyClient.Exec e) {
        lockMouse();
        e.shots.cameraOn = EffectsDisplayConfig.mercyCamera();
        e.shots.motion = EffectsDisplayConfig.mercyCameraMotion();
        Entity t = e.target();
        if (t != null) {
            e.shots.targetHeight = standingSize(t, true);
            e.shots.targetWidth = standingSize(t, false);
            e.shots.unit = Mth.clamp(e.shots.targetHeight / REF_HEIGHT, 0.3D, 3.0D);
        }
        if ((e.cinematic && !e.shots.cameraOn) || (e.variant.thrall && EffectsDisplayConfig.thrallThirdPerson())) {
            switchToThird(e);
        }
    }

    private static void switchToThird(MercyClient.Exec e) {
        if (e.shots.switched) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        e.shots.saved = mc.gameSettings.thirdPersonView;
        e.shots.switched = true;
        if (e.shots.saved != 1) {
            mc.gameSettings.thirdPersonView = 1;
        }
    }

    /** 交还、清场：改回原来的视角类型 */
    static void restore(MercyClient.Exec e) {
        if (!e.shots.switched) {
            return;
        }
        e.shots.switched = false;
        Minecraft mc = Minecraft.getMinecraft();
        if (e.shots.saved >= 0 && mc.gameSettings.thirdPersonView != e.shots.saved) {
            mc.gameSettings.thirdPersonView = e.shots.saved;
        }
    }

    /** 每帧渲染之前：第一次切进非玩家镜头的机位时把视角类型改成第三人称（第一人称时本地玩家模型不画） */
    @SubscribeEvent(order = 2)
    public static void onRenderTick(RenderFrameEvent.Pre event) {
        showHead();
        MercyClient.Exec e = MercyClient.local();
        if (e != null && !e.handedBack && !e.shots.switched && takesOver(e)
                && shotAt(e, e.elapsed()) != Shot.GAME) {
            switchToThird(e);
        }
    }

    /**
     * 弧线进机位刚起步那几帧镜头还在处决者头里，不画他的头和帽子层。
     * 1.12.2：玩家渲染器在发 RenderPlayerEvent.Pre 之后才按皮肤设置重设各部件显隐，在那里藏会被冲掉，改在生物渲染事件里藏
     */
    @SubscribeEvent(order = 1)
    public static void onRenderPlayerPre(RenderLivingEvent.Pre<?, ?> event) {
        showHead();
        MercyClient.Exec e = MercyClient.local();
        if (!arcEntryFrame || e == null || event.getEntity() != Minecraft.getMinecraft().player
                || executorHead(e.pe, e).squareDistanceTo(outX, outY, outZ) >= ENTRY_HIDE_HEAD * ENTRY_HIDE_HEAD) {
            return;
        }
        ModelBase model = event.getRenderer().getMainModel();
        if (!(model instanceof ModelPlayer m)) {
            return;
        }
        hatWasVisible = m.bipedHeadwear.showModel;
        m.bipedHead.showModel = false;
        m.bipedHeadwear.showModel = false;
        hiddenHead = m;
    }

    @SubscribeEvent(order = 1)
    public static void onRenderPlayerPost(RenderLivingEvent.Post<?, ?> event) {
        showHead();
    }

    /** Pre 被别处取消时没有 Post，下一次渲染前也放回去 */
    private static void showHead() {
        if (hiddenHead != null) {
            hiddenHead.bipedHead.showModel = true;
            hiddenHead.bipedHeadwear.showModel = hatWasVisible;
            hiddenHead = null;
        }
    }

    /**
     * 飞跃下刺的第一人称：原版镜头在正立的眼睛上，翻到头朝下扎它后颈时比画出来的头高一格半，刀进去时视角还悬在半空，
     * 落地前才降下来。这里把眼睛跟着整身翻转转到画出来的头上（绕 {@link MercyBodyRender#PIVOT} 转），视线重新对准它。
     * 穿胸绕背那套翻的是贴地的滚，眼睛跟着滚到地上反而晃，不动
     */
    private static boolean flippedEye(MercyClient.Exec e, Camera camera, long t) {
        if (e.variant != MercyVariant.THRALL_5 || camera.isDetached() || !MercyPose.body(e, t, BODY)
                || BODY.flip == 0.0F) {
            return false;
        }
        EntityPlayerSP pl = Minecraft.getMinecraft().player;
        if (pl == null) {
            return false;
        }
        double a = pl.getEyeHeight() - MercyBodyRender.PIVOT;
        float f = BODY.flip * BODY.blend * Mth.DEG_TO_RAD;
        float yaw = vanillaYaw;
        double r = yaw * Mth.DEG_TO_RAD;
        double fwd = a * Mth.sin(f);
        Vec3d eye = renderOrigin().addVector(-Math.sin(r) * fwd, pl.getEyeHeight() + a * (Mth.cos(f) - 1.0D),
                Math.cos(r) * fwd);
        Vec3d d = e.anchor().subtract(eye);
        double along = -Math.sin(r) * d.x + Math.cos(r) * d.z;
        outX = eye.x;
        outY = eye.y;
        outZ = eye.z;
        outYaw = yaw;
        outPitch = Mth.clamp((float) (Mth.atan2(-d.y, along) * Mth.RAD_TO_DEG), -89.0F, 89.0F);
        return true;
    }

    // ==================== 给 Mixin 的入口 ====================

    /**
     * 每帧角度事件一开头调：要接管时算好这一帧的位置和朝向，返回 true，之后用 {@link #x()} 这几个取
     */
    public static boolean override(Camera camera) {
        MercyClient.Exec e = MercyClient.local();
        if (camera != Camera.main()) {
            return false;
        }
        arcEntryFrame = false;
        if (e == null) {
            return false;
        }
        if (devOrbitDist > 0.0F) {
            // 奴仆处决不切镜头、视角又被锁着朝向目标，要从侧面核对刀口就只能这样换机位（要先切到第三人称才画得出处决者）
            double a = devOrbitAngle * Mth.DEG_TO_RAD;
            Vec3d look = e.pl.addVector(0.0D, devOrbitHeight, 0.0D);
            Vec3d pos = look.add(e.f.scale(Math.cos(a) * devOrbitDist)).add(e.s.scale(Math.sin(a) * devOrbitDist));
            Vec3d n = look.subtract(pos).normalize();
            outX = pos.x;
            outY = pos.y;
            outZ = pos.z;
            outYaw = MercyClient.yawOf(n);
            outPitch = MercyClient.pitchOf(n);
            return true;
        }
        e.shots.roll = 0.0F;
        long t = e.elapsed();
        Shot s = shotAt(e, t);
        if (s == Shot.GAME) {
            return flippedEye(e, camera, t);
        }
        ShotPose p = pose(e, s);
        Vec3d pos = p.pos;
        Vec3d look = p.look;
        boolean moving = e.shots.motion != MercyCameraPath.Motion.STATIC;
        if (moving && s == own(e.variant)) {
            ShotPose q = ownMoved(e, s, t, e.rawElapsed(), true);
            pos = q.pos();
            look = q.look();
        } else if (s == Shot.CONVERT) {
            ShotPose q = MercyConvertCam.at(e, t);
            pos = q.pos();
            look = q.look();
        }
        Vec3d dir = look.subtract(pos);
        double len = dir.lengthVector();
        Vec3d n = len > 1.0E-4D ? dir.scale(1.0D / len) : new Vec3d(0.0D, 0.0D, 1.0D);
        if (s == Shot.CLOSEUP) {
            // 整段沿视线往前推 0.08 格
            MercyBeats.Lich b = MercyBeats.lich(e.variant);
            float u = (t - b.closeup) / (float) (b.third - b.closeup);
            pos = pos.add(n.scale(0.08D * sine(u)));
        } else if (s == Shot.WIDE) {
            // 沿视线反方向匀速后拉 0.2 格 / 秒
            long since = t - MercyTimeline.wideFromMs(e.plan);
            pos = pos.subtract(n.scale(0.2D * Math.max(0L, since) / 1000.0D));
        }
        if (moving) {
            float x = -1.0F;
            Vec3d fromPos = null, fromLook = null;
            if (s == own(e.variant)) {
                x = entryProgress(e, t);
                if (x >= 0.0F) {
                    EntityPlayerSP pl = Minecraft.getMinecraft().player;
                    float pt = Minecraft.getMinecraft().getRenderPartialTicks();
                    fromPos = pl != null ? pl.getPositionEyes(pt) : pos;
                    Vec3d view = pl != null ? pl.getLook(pt) : n;
                    double reach = look.distanceTo(fromPos);
                    if (entryArc(e)) {
                        // 弧线绕注视点转，起点的注视点放远一点，镜头起步时往侧面走得快，早点离开处决者自己的头
                        reach = Math.max(reach, ENTRY_LOOK_REACH);
                    }
                    fromLook = fromPos.add(view.scale(reach));
                    if (entryOk(e, fromPos, fromLook, pos, look)) {
                        e.shots.roll *= x;
                    } else {
                        x = -1.0F;
                    }
                }
            } else if (s == Shot.WIDE) {
                x = wideProgress(e, t);
                if (x >= 0.0F) {
                    ShotPose from = wideFrom(e);
                    if (from != null && wideOk(e, from, pos, look)) {
                        fromPos = from.pos();
                        fromLook = from.look();
                    } else {
                        x = -1.0F;
                    }
                }
            }
            if (x >= 0.0F && fromPos != null) {
                arcEntryFrame = s != Shot.WIDE && entryArc(e);
                pos = arcEntryFrame ? MercyCameraPath.entryArc(fromPos, fromLook, pos, look, x) : lerp(fromPos, pos, x);
                look = lerp(fromLook, look, x);
                dir = look.subtract(pos);
                len = dir.lengthVector();
                if (len > 1.0E-4D) {
                    n = dir.scale(1.0D / len);
                }
            }
        }
        if (EffectsDisplayConfig.screenEffects()) {
            pos = pos.add(shakeOffset(e, e.rawElapsed()));
        }
        outX = pos.x;
        outY = pos.y;
        outZ = pos.z;
        outYaw = MercyClient.yawOf(n);
        outPitch = MercyClient.pitchOf(n);
        return true;
    }

    public static double x() {
        return outX;
    }

    public static double y() {
        return outY;
    }

    public static double z() {
        return outZ;
    }

    public static float yaw() {
        return outYaw;
    }

    public static float pitch() {
        return outPitch;
    }

    /**
     * 1.12.2：原版在 orientCamera 里、转视角之前发 CameraSetup，这里最先跑：算好这一帧的机位，把偏航、俯仰换成机位的，
     * 后面本模组的震动、甩镜和别的模组照 1.20.1 那样叠在机位朝向上。机位注入落空时就只做到这一步：只转不移
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, order = Integer.MIN_VALUE)
    public static void onCameraSetupFirst(ViewportEvent.ComputeCameraAngles event) {
        relockView();
        overrideFrame = false;
        vanillaYaw = event.getYaw();
        if (!override(event.getCamera())) {
            return;
        }
        event.setYaw(outYaw);
        event.setPitch(outPitch);
        overrideFrame = true;
        if (!orientHeadSeen && !warnedNoOrient) {
            warnedNoOrient = true;
            LogUtil.warn("Mercy camera: orientCamera hook is not active, the shot only turns and does not move");
        }
    }

    /** MixinCameraMercy 在 orientCamera 开头调：记下转视角之前的视图矩阵（受伤、走路晃动和反胃扭曲都在里面） */
    public static void orientBegin() {
        orientHeadSeen = true;
        overrideFrame = false;
        preRead = MercyClient.local() != null;
        if (preRead) {
            readModelView(VIEW_PRE);
        }
    }

    /** orientCamera 末尾调：这一帧接管了就把镜头挪到机位，转角度那一截（含震动、滚转）和开头那几样晃动原样留着 */
    public static void orientEnd() {
        if (!overrideFrame || !preRead) {
            return;
        }
        if (MixinProbe.ENABLED) {
            MixinProbe.hit("MixinCameraMercy.mercyShot[接管机位]");
        }
        overrideFrame = false;
        readModelView(VIEW_TAIL);
        Vec3d o = renderOrigin();
        placeView(VIEW_PRE, VIEW_TAIL, Minecraft.getMinecraft().gameSettings.thirdPersonView == 2,
                outX - o.x, outY - o.y, outZ - o.z, VIEW_OUT);
        VIEW_BUF.clear();
        VIEW_BUF.put(VIEW_OUT);
        VIEW_BUF.flip();
        GL11.glLoadMatrix(VIEW_BUF);
    }

    private static void readModelView(float[] into) {
        VIEW_BUF.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, VIEW_BUF);
        VIEW_BUF.get(into, 0, 16);
    }

    /**
     * 1.12.2 的视图矩阵在 orientCamera 末尾是：开头那份 · 第三人称后退 · 转角度 · 下移眼高。换成 开头那份 · 转角度 · 移到机位，
     * {@code d} = 机位 − 渲染原点。矩阵按 GL 的列主序。转角度那一截直接取末尾那份的 3×3（第一人称和背后视角的后退只是平移），
     * 正面视角多转的 180° 要去掉
     */
    static void placeView(float[] pre, float[] tail, boolean frontView, double dx, double dy, double dz, float[] out) {
        System.arraycopy(tail, 0, out, 0, 16);
        if (frontView) {
            double[] inv = invert3(pre);
            if (inv != null) {
                // L = Lpre · Ry(180) · Lpre⁻¹ · Ltail，Ry(180) = diag(−1, 1, −1)
                double[] a = new double[9];
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        double v = 0.0D;
                        for (int k = 0; k < 3; k++) {
                            v += inv[r * 3 + k] * tail[c * 4 + k];
                        }
                        a[r * 3 + c] = r == 1 ? v : -v;
                    }
                }
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        double v = 0.0D;
                        for (int k = 0; k < 3; k++) {
                            v += pre[k * 4 + r] * a[k * 3 + c];
                        }
                        out[c * 4 + r] = (float) v;
                    }
                }
            }
        }
        for (int r = 0; r < 3; r++) {
            out[12 + r] = (float) (pre[12 + r] - (out[r] * dx + out[4 + r] * dy + out[8 + r] * dz));
        }
    }

    /** 列主序 4×4 左上 3×3 的逆，按行主序返回；奇异时 null */
    @Nullable
    private static double[] invert3(float[] m) {
        double a = m[0], b = m[4], c = m[8];
        double d = m[1], e = m[5], f = m[9];
        double g = m[2], h = m[6], i = m[10];
        double ca = e * i - f * h, cb = f * g - d * i, cc = d * h - e * g;
        double det = a * ca + b * cb + c * cc;
        if (Math.abs(det) < 1.0E-12D) {
            return null;
        }
        double k = 1.0D / det;
        return new double[]{
                ca * k, (c * h - b * i) * k, (b * f - c * e) * k,
                cb * k, (a * i - c * g) * k, (c * d - a * f) * k,
                cc * k, (b * g - a * h) * k, (a * e - b * d) * k};
    }

    /** 镜头跟着的实体插值后的脚底：1.12.2 世界以它为原点画（和 {@code RenderManager.viewerPosX} 同一个算法） */
    private static Vec3d renderOrigin() {
        Minecraft mc = Minecraft.getMinecraft();
        Entity v = mc.getRenderViewEntity();
        if (v == null) {
            return Vec3d.ZERO;
        }
        double pt = mc.getRenderPartialTicks();
        return new Vec3d(v.lastTickPosX + (v.posX - v.lastTickPosX) * pt, v.lastTickPosY + (v.posY - v.lastTickPosY) * pt,
                v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt);
    }

    // ==================== 锁鼠标（1.12.2） ====================

    /**
     * 处决期间鼠标不转视角：换 mouseHelper 清位移和平滑镜头余量（交还那一刻也就不会甩）。
     * 它被别的模组换过时退到每帧开头记下视角、鼠标转完再拧回去
     */
    private static void lockMouse() {
        boolean ok = MouseLock.install(MercyClient::isActive);
        if (!ok && !mouseFallback) {
            LogUtil.warn("Mercy camera: mouseHelper is replaced by another mod, holding the view every frame instead");
        }
        mouseFallback = !ok;
    }

    // MercyClient 每帧开头会摆处决者的朝向，要在它之后记
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderFrameHold(RenderFrameEvent.Pre event) {
        mouseFallbackArmed = false;
        EntityPlayerSP p = Minecraft.getMinecraft().player;
        if (!mouseFallback || p == null || !MercyClient.isActive()) {
            return;
        }
        lockYaw = p.rotationYaw;
        lockPitch = p.rotationPitch;
        lockYawO = p.prevRotationYaw;
        lockPitchO = p.prevRotationPitch;
        mouseFallbackArmed = true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderFrameRelease(RenderFrameEvent.Post event) {
        relockView();
        mouseFallbackArmed = false;
    }

    private static void relockView() {
        EntityPlayerSP p = Minecraft.getMinecraft().player;
        if (!mouseFallbackArmed || p == null) {
            return;
        }
        p.rotationYaw = lockYaw;
        p.rotationPitch = lockPitch;
        p.prevRotationYaw = lockYawO;
        p.prevRotationPitch = lockPitchO;
        MouseLock.clearSmoothing();
    }

    /** 1.12.2 没有 EntityDimensions：倒地的玄骸碰撞箱按比例压低过，这里要的是站姿尺寸（同 1.20.1 取实体类型的尺寸） */
    private static float standingSize(Entity t, boolean height) {
        if (t instanceof AbstractKuva kuva) {
            return height ? kuva.standingHeight() : kuva.standingWidth();
        }
        return height ? t.height : t.width;
    }

    // ==================== 推镜、震动、甩镜 ====================

    /**
     * 每一刀刺入的 FOV 冲击：60 ms 推近、220 ms 缓回，普通 6%、出结果那一刀 9%。读真实钟，顿帧时照样打出来；
     * 强度跟着 mercy_shake 走，但最多到 1 倍
     */
    private static float fovKick(MercyClient.Exec e, long raw) {
        float k = Math.min(1.0F, EffectsDisplayConfig.mercyShake());
        if (k <= 0.0F) {
            return 1.0F;
        }
        float m = 1.0F;
        for (int i = 0; i < e.stabs.length; i++) {
            long d = raw - e.stabs[i];
            if (d < 0L || d >= FOV_IN_MS + FOV_OUT_MS) {
                continue;
            }
            float env = d < FOV_IN_MS ? outCubic(d / (float) FOV_IN_MS) : 1.0F - sine((d - FOV_IN_MS) / (float) FOV_OUT_MS);
            m *= 1.0F - (MercyTimeline.isHeavyStab(e.plan, i) ? 0.09F : 0.06F) * env * k;
        }
        return m;
    }

    /** 奴仆处决的轻推近（选项开着才有）：200 ms 进 200 ms 出 */
    private static float thrallPush(MercyClient.Exec e, long t) {
        long d = t - MercyBeats.thrall(e.variant).stab;
        if (d < 0L || d >= 400L) {
            return 1.0F;
        }
        float env = d < 200L ? sine(d / 200.0F) : 1.0F - sine((d - 200L) / 200.0F);
        return 1.0F - 0.03F * env;
    }

    private static int[] stabTimes(MercyClient.Exec e) {
        return e.stabs;
    }

    /**
     * 每一刀刺入的位置冲量：主要沿刺入方向往前顶，侧向、上下再叠几路不同频率的正弦（平滑、不抽搐）。
     * 普通 0.06 格、出结果那一刀 × 1.6，乘 mercy_shake
     */
    private static Vec3d shakeOffset(MercyClient.Exec e, long raw) {
        float k = shakeScale(e);
        if (k <= 0.0F) {
            return Vec3d.ZERO;
        }
        int[] stabs = stabTimes(e);
        double x = 0.0D, y = 0.0D, z = 0.0D;
        for (int i = 0; i < stabs.length; i++) {
            boolean heavy = MercyTimeline.isHeavyStab(e.plan, i);
            long d = raw - stabs[i];
            float env = impactEnvelope(d, heavy ? SHAKE_HEAVY_MS : SHAKE_MS);
            if (env <= 0.0F) {
                continue;
            }
            double amp = 0.06D * (heavy ? 1.6D : 1.0D) * env * k;
            float ph = hash(e.targetId * 31 + i * 7) * Mth.PI;
            float w = d * SHAKE_RAD_PER_MS;
            double along = amp * (0.7D + 0.3D * Mth.sin(2.7F * w + ph));
            double side = amp * 0.45D * (0.6F * Mth.sin(1.9F * w + ph) + 0.4F * Mth.sin(3.3F * w + 2.0F * ph));
            double up = amp * 0.35D * (0.6F * Mth.sin(2.3F * w + 3.0F * ph) + 0.4F * Mth.sin(3.7F * w + ph));
            // f 从目标指向处决者，刀往反方向走
            x += -e.f.x * along + e.s.x * side;
            y += up;
            z += -e.f.z * along + e.s.z * side;
        }
        return new Vec3d(x, y, z);
    }

    /** 冲量包络：前 1/8 冲到顶，之后按平方衰减 */
    private static float impactEnvelope(long d, int ms) {
        if (d < 0L || d >= ms) {
            return 0.0F;
        }
        float u = d / (float) ms;
        return Math.min(1.0F, u * 8.0F) * (1.0F - u) * (1.0F - u);
    }

    private static float shakeEnvelope(long d, int ms) {
        if (d < 0L || d >= ms) {
            return 0.0F;
        }
        float u = d / (float) ms;
        return (1.0F - u) * (1.0F - u);
    }

    /** 固定种子的 −1~1 伪随机（冻帧时同一刻每帧都一样） */
    private static float hash(int seed) {
        int h = seed * 0x9E3779B1;
        h ^= h >>> 15;
        h *= 0x85EBCA77;
        h ^= h >>> 13;
        return ((h & 0xFFFF) / 32767.5F) - 1.0F;
    }

    @SubscribeEvent(order = 1)
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) {
            return;
        }
        MercyClient.Exec e = MercyClient.local();
        if (e == null || e.handedBack) {
            return;
        }
        long t = e.elapsed();
        long raw = e.rawElapsed();
        Shot s = shotAt(e, t);
        if (s != Shot.GAME) {
            event.setFOV(shotFov(e, s, t, (float) event.getFOV()) * fovKick(e, raw));
        } else if (e.variant.thrall) {
            if (EffectsDisplayConfig.thrallPushIn()) {
                event.setFOV(event.getFOV() * thrallPush(e, t));
            }
        } else if (t >= MercyBeats.lich(e.variant).cutIn) {
            event.setFOV(event.getFOV() * fovKick(e, raw));
        }
    }

    @SubscribeEvent(order = 1)
    public static void onComputeAngles(ViewportEvent.ComputeCameraAngles event) {
        MercyClient.Exec e = MercyClient.local();
        if (e == null || e.handedBack || event.getCamera() != Camera.main()) {
            return;
        }
        long t = e.elapsed();
        Shot s = shotAt(e, t);
        // 轨迹的滚转是构图，不归屏幕特效开关管
        float roll = s != Shot.GAME ? e.shots.roll : 0.0F;
        if (!EffectsDisplayConfig.screenEffects()) {
            if (roll != 0.0F) {
                event.setRoll(event.getRoll() + roll);
            }
            return;
        }
        long raw = e.rawElapsed();
        int[] stabs = stabTimes(e);
        float k = shakeScale(e);
        float yaw = 0.0F, pitch = 0.0F;
        boolean firstPerson = Minecraft.getMinecraft().gameSettings.thirdPersonView == 0;
        for (int i = 0; i < stabs.length; i++) {
            long d = raw - stabs[i];
            int seed = e.targetId * 31 + i * 7 + 11;
            if (s != Shot.GAME || !e.variant.thrall) {
                // 运镜里（以及关了电影镜头的第三人称）：几路正弦叠加乘冲量包络，1.2°、出结果那一刀 × 1.6
                boolean heavy = MercyTimeline.isHeavyStab(e.plan, i);
                float env = impactEnvelope(d, heavy ? SHAKE_HEAVY_MS : SHAKE_MS);
                if (env > 0.0F && k > 0.0F) {
                    float a = 1.2F * (heavy ? 1.6F : 1.0F) * env * k;
                    float ph = hash(seed) * Mth.PI;
                    float w = d * SHAKE_RAD_PER_MS;
                    yaw += a * (0.6F * Mth.sin(1.9F * w + ph) + 0.4F * Mth.sin(3.3F * w + 2.0F * ph));
                    pitch += a * (0.6F * Mth.sin(2.3F * w + 3.0F * ph) + 0.4F * Mth.sin(3.9F * w + 4.0F * ph));
                    roll += 0.5F * a * Mth.sin(1.7F * w + 5.0F * ph);
                }
            } else if (firstPerson) {
                // 奴仆第一人称：轻震，俯仰 ±0.4°、偏航 ±0.3°，100 ms
                float amp = shakeEnvelope(d, 100) * k;
                pitch += hash(seed) * 0.4F * amp;
                yaw += hash(seed + 1) * 0.3F * amp;
            }
            if (s == Shot.C && e.variant == MercyVariant.LICH_C) {
                // 贴身仰拍：每刀刺入甩一下镜，第 1、3 刀往一边、第 2 刀往另一边
                float sign = i == 1 ? -1.0F : 1.0F;
                float env = whip(d);
                yaw += 4.0F * sign * env;
                roll += 1.5F * sign * env;
            }
        }
        if (yaw != 0.0F || pitch != 0.0F) {
            event.setYaw(event.getYaw() + yaw);
            event.setPitch(event.getPitch() + pitch);
        }
        if (roll != 0.0F) {
            event.setRoll(event.getRoll() + roll);
        }
    }

    /** 甩镜：80 ms {@code easeOutQuad} 甩过去，再 220 ms {@code easeInOutSine} 回 0 */
    private static float whip(long d) {
        if (d < 0L || d >= 300L) {
            return 0.0F;
        }
        if (d < 80L) {
            float u = d / 80.0F;
            return 1.0F - (1.0F - u) * (1.0F - u);
        }
        return 1.0F - sine((d - 80L) / 220.0F);
    }

    // ==================== 跪地特写的压暗 ====================

    /** 保留盔甲上的反光和两手轮廓，暗角避开中间的选择提示。 */
    public static void renderShade(GuiGraphics g, float partialTick, int width, int height) {
        MercyClient.Exec e = MercyClient.local();
        if (e == null || !EffectsDisplayConfig.screenEffects() || shotAt(e, e.elapsed()) != Shot.CLOSEUP) {
            return;
        }
        g.fill(0, 0, width, height, Math.round(0.20F * 255.0F) << 24);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        int rgb = FxPalette.KUVA_DEEP;
        g.setColor(((rgb >> 16) & 0xFF) / 255.0F, ((rgb >> 8) & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, 0.20F);
        g.blit(VIGNETTE, 0, 0, width, height, 0.0F, 0.0F, 256, 256, 256, 256);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    // ==================== 曲线 ====================

    private static float sine(float u) {
        float x = Mth.clamp(u, 0.0F, 1.0F);
        return (float) (0.5D - 0.5D * Math.cos(Math.PI * x));
    }

    private static float outCubic(float u) {
        float x = Mth.clamp(u, 0.0F, 1.0F);
        float k = 1.0F - x;
        return 1.0F - k * k * k;
    }
}
