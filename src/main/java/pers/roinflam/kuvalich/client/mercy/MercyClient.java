package pers.roinflam.kuvalich.client.mercy;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.MovementInput;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.Vec3d;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientPlayerNetworkEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.bus.event.client.InputEvent;
import pers.roinflam.kuvalich.bus.event.client.MovementInputUpdateEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderFrameEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiLayerEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.bus.event.client.ScreenEvent;
import pers.roinflam.kuvalich.client.KuvaKeyMappings;
import pers.roinflam.kuvalich.client.comm.CommHud;
import pers.roinflam.kuvalich.client.fx.FxTier;
import pers.roinflam.kuvalich.client.fx.FxTimeline;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.sound.KuvaMixer;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.mercy.MercyAnimSelector;
import pers.roinflam.kuvalich.mercy.MercyBeats;
import pers.roinflam.kuvalich.mercy.MercyCameraPath;
import pers.roinflam.kuvalich.mercy.MercyHitstop;
import pers.roinflam.kuvalich.mercy.MercyPlan;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.mercy.MercyVariant;
import pers.roinflam.kuvalich.network.packet.KuvaFxPacket;
import pers.roinflam.kuvalich.network.packet.MercyChoiceOpenPacket;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.lang.reflect.Field;
import java.util.Set;
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;
import pers.roinflam.kuvalich.mc112.util.Reflect;

/**
 * 怜悯之击的客户端状态：本地玩家是不是处决者、有没有在运镜、各个目标正在演到哪里
 *
 * <p>收到开始处决的效果包时建一份 {@link Exec}（按目标、按处决者各记一次），排好整条演出时间轴
 * （{@link MercyTimeline}）。跑这份时间轴的不只是处决者：48 格内收到包的旁观者也各自排一份，
 * 看到的是世界里的动作、火花和声音；镜头、界面、压混音、输入锁只在处决者本人的客户端上。</p>
 *
 * <p>晚进视野的客户端没收到开始的包，就没有这份状态：目标按同步来的计划位摆倒地循环（动画那边自己选），
 * 处决者照常画，不补演出。</p>
 *
 * <p>处决者本人在处决期间：移动、鼠标转向、滚轮、攻击 / 使用 / 丢弃 / 切视角 / 热栏这些键都被吃掉，
 * 聊天和 Esc 照常；原 HUD 只留聊天、字幕、通讯窗和处决自己的几层。时间轴交还、并且目标的同步状态已经离开
 * 「处决中」（或者目标已经没了）两个都满足才放开输入。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class MercyClient {

    /** 压混音用的 key */
    public static final String DUCK_KEY = "mercy";

    /** 处决运镜时还留着的 HUD 层，其余一律不画（别的模组的也一样，白名单制是有意的） */
    public static final Set<ResourceLocation> HUD_ALLOW = Compat.setOf(
            KuvaIds.of("minecraft", "chat_panel"),
            KuvaIds.of("minecraft", "subtitles"),
            KuvaIds.of(Reference.MOD_ID, "mercy_hud"),
            KuvaIds.of(Reference.MOD_ID, "rank_banner"),
            KuvaIds.of(Reference.MOD_ID, "kuva_screen_fx"),
            KuvaIds.of(Reference.MOD_ID, "mercy_prompt"),
            MercyCamera.SHADE_ID,
            MercyChoiceHud.OVERLAY_ID,
            CommHud.OVERLAY_ID);

    /** 站位缓入用多久 */
    private static final int EASE_IN_MS = 250;
    /** 服务端迟迟不改状态时，交还后最多再锁这么久输入 */
    private static final int RELEASE_TIMEOUT_MS = 3000;
    /** 判断「目标本来就该消失了」时放宽的余量（网络和两端时钟差） */
    private static final int VANISH_SLACK_MS = 300;
    /** 服务端时限过了还这么久没等到结果，本地自己收场 */
    static final long HOLD_SLACK_MS = 5000L;
    /** 旁观者挂起的上限：选择时限最长 30 秒 + 0.5 秒宽限 + 余量 */
    static final long HOLD_MAX_MS = 30500L + HOLD_SLACK_MS;

    /**
     * 本地玩家看到的这一场处决
     *
     * @param elapsedMs 已过毫秒，按演出钟，冻帧时停住
     * @param cinematic 本地玩家是处决者且镜头被接管
     */
    public @Desugar record View(int targetId, int executorId, MercyPlan.Plan plan, long elapsedMs, boolean cinematic) {
    }

    /** 一场处决在这个客户端上的全部状态 */
    static final class Exec {
        final int targetId;
        final int executorId;
        /** 选了感化以后换成带感化标记的那份，下面几项跟着重算 */
        MercyPlan.Plan plan;
        /** 开始时收到的原始计划位（目标的动画按它选片段） */
        final int planBits;
        final MercyVariant variant;
        /** 目标脚底（开始那一刻） */
        final Vec3d pl;
        /** 处决者站位（脚底） */
        final Vec3d pe;
        /** 从目标指向处决者的水平单位向量 */
        final Vec3d f;
        /** {@code Y × F}：从处决者看过去是它的右手边 */
        final Vec3d s;
        /** 站位离目标多远（水平，格） */
        final double dist;
        /** 绕背往 {@link #s} 那边走是 1，反过来是 -1 */
        final int side;
        /** 本地玩家就是处决者 */
        final boolean local;
        /** 本地玩家是玄骸处决的处决者（藏 HUD、界面声、压混音都看它） */
        final boolean cinematic;
        /** 开始那一刻的「成功后跳过第三人称」选项 */
        final boolean shortOutro;
        int handbackMs;
        int hudUntilMs;
        int endMs;
        /** 这一场每一刀刺入的时刻（开始时算好，镜头和刀模每帧读，不再分配） */
        final int[] stabs;
        /** 每一刀的顿帧（毫秒，和 {@link #stabs} 对齐）；奴仆、关了顿帧的是 {@code null}，开场定下，中途改设置不跳 */
        @Nullable
        final int[] hitstop;
        MercyTimeline timeline;
        MercyPose.Track pose;
        final float bodyScale;
        /** 停在选择窗口那一拍等结果；false = 这场没有窗口或者结果已经到了 */
        boolean holding;
        final int holdMs;
        /** 本地钟走到挂起点的那一刻；小于 0 = 还没走到 */
        long holdSince = -1L;
        /** 选了感化以后按地形挑的走法 */
        MercyPose.ConvertRoom convertRoom = MercyPose.ConvertRoom.FULL;
        /** 感化收尾机位查遮挡后定下的：放在哪一侧（1 本侧、−1 镜像）、按哪一档走 */
        int convertCamMirror = 1;
        MercyCameraPath.Motion convertCamMotion = MercyCameraPath.Motion.STATIC;
        @Nullable
        final FxTimeline hero;

        long startMs;
        /** 冻帧的时刻；小于 0 = 没冻 */
        long frozenAt = -1L;
        /** 目标的同步状态已经到过「处决中」（效果包常比同步数据先到，到过以后再离开才算中断） */
        boolean seenExecuting;
        boolean handedBack;
        boolean released;

        // 本地处决者的站位缓入
        Vec3d startPos;
        float startYaw;
        float startPitch;
        boolean easeDone;

        // 镜头（MercyCamera 用）
        final MercyCamera.ShotCache shots = new MercyCamera.ShotCache();

        Exec(int targetId, int executorId, int planBits, Vec3d pl, Vec3d pe, Vec3d f, boolean local, Entity target) {
            this.targetId = targetId;
            this.executorId = executorId;
            this.plan = MercyPlan.decode(planBits);
            this.planBits = planBits;
            this.variant = plan.variant();
            this.pl = pl;
            this.pe = pe;
            this.f = f;
            this.s = new Vec3d(f.z, 0.0D, -f.x);
            this.dist = Math.sqrt((pe.x - pl.x) * (pe.x - pl.x) + (pe.z - pl.z) * (pe.z - pl.z));
            this.side = plan.mirror() ? -1 : 1;
            this.local = local;
            this.cinematic = local && !variant.thrall;
            this.shortOutro = EffectsDisplayConfig.mercyShortOutro();
            this.handbackMs = MercyTimeline.handbackMs(plan, shortOutro);
            this.hudUntilMs = cinematic ? MercyTimeline.hudUntilMs(plan, shortOutro) : 0;
            this.endMs = MercyTimeline.endMs(plan, shortOutro);
            this.stabs = MercyTimeline.stabTimes(plan);
            this.hitstop = !variant.thrall && EffectsDisplayConfig.mercyHitstop()
                    ? MercyBeats.lich(variant).hitstopMs(plan.stabs(), plan.prefix()) : null;
            this.startMs = KuvaFxDirector.clockMs();
            this.timeline = MercyTimeline.build(plan);
            this.bodyScale = target instanceof AbstractKuva k ? k.mercyBodyScale() : 1.0F;
            this.pose = MercyPose.track(plan, shortOutro, bodyScale, poseSeed());
            this.holding = plan.success() && MercyPlan.hasChoiceWindow(planBits);
            this.holdMs = plan.success() ? MercyTimeline.lich(plan).choiceOpen : 0;
            FxTimeline h = KuvaFxDirector.start("mercy", MercyTimeline.chest(target), FxTier.S);
            // hero 走真实钟，挂起多久它就得多活多久；收场时会 cancel，放宽到最长的挂起也无妨
            this.hero = h.follow(target).until(holding ? (int) (endMs + HOLD_MAX_MS) : endMs);
        }

        // 同一场在每个客户端上抖得一样
        private int poseSeed() {
            return targetId * 31 + executorId;
        }

        /** 演出钟：真实钟套上顿帧。姿态、刀、玄骸片段、界面填格、时间轴阶段读它 */
        long elapsed() {
            long t = rawElapsed();
            return hitstop == null ? t : MercyHitstop.warp(stabs, hitstop, t);
        }

        /**
         * 不受顿帧影响的已过毫秒（冻帧时停在冻住的那一刻，等选择时停在挂起点）。震动、FOV、冲击环、屏幕脉冲读它，
         * 不然顿帧那一下画面全停、冲量要等追回才放出来
         */
        long rawElapsed() {
            if (frozenAt >= 0L) {
                return frozenAt;
            }
            long now = KuvaFxDirector.clockMs();
            long t = now - startMs;
            if (holding && t > holdMs) {
                // 把开始时刻往后推，结果到了以后自然从挂起点接着走
                startMs = now - holdMs;
                t = holdMs;
            }
            return t;
        }

        /** 选了感化：换上感化的时间轴和姿态，已经放过的阶段不再放 */
        void switchToConvert(long t) {
            plan = plan.withConvert();
            handbackMs = MercyTimeline.handbackMs(plan, shortOutro);
            hudUntilMs = cinematic ? MercyTimeline.hudUntilMs(plan, shortOutro) : 0;
            endMs = MercyTimeline.endMs(plan, shortOutro);
            timeline = MercyTimeline.build(plan);
            timeline.skipTo(t);
            convertRoom = pickConvertRoom(this);
            pose = MercyPose.track(plan, shortOutro, bodyScale, poseSeed(), convertRoom);
        }

        /** 本地最多挂起多久：处决者按开窗包的剩余时间，旁观者没有包，按配置能设的最长时限 */
        long holdLimitMs() {
            MercyChoiceOpenPacket open = local ? MercyChoiceClient.forEntity(targetId) : null;
            long base = open != null ? open.remainingTicks * 50L + 500L : HOLD_MAX_MS - HOLD_SLACK_MS;
            return base + HOLD_SLACK_MS;
        }

        @Nullable
        Entity target() {
            WorldClient level = Minecraft.getMinecraft().world;
            return level == null ? null : level.getEntityByID(targetId);
        }

        @Nullable
        Entity executor() {
            WorldClient level = Minecraft.getMinecraft().world;
            return level == null ? null : level.getEntityByID(executorId);
        }

        /** 目标胸口（处决者的头、刀尖都朝这里） */
        Vec3d anchor() {
            Entity t = target();
            return t != null ? MercyTimeline.chest(t) : pl.addVector(0.0D, 1.45D, 0.0D);
        }

        /** 处决者右手前方（抽刀那一道短光的位置） */
        Vec3d handPos() {
            Entity ex = executor();
            Vec3d base = ex != null ? ex.getPositionVector() : pe;
            return base.addVector(0.0D, 1.15D, 0.0D).add(f.scale(-0.45D)).add(s.scale(0.32D));
        }

        /** 目标这一刻该朝哪（度） */
        float targetYaw(long t) {
            MercyVariant.Facing facing = facingAt(plan, t);
            float turn = turnProgress(t);
            if (turn > 0.0F && variant.faceTurn != 0.0F) {
                return yawOf(f) + variant.faceTurn * (1.0F - turn);
            }
            if (turn > 0.0F) {
                // 背对处决者的套路挣开站起：一边站起来一边转半圈面向他
                float away = yawOf(f.scale(-1.0D));
                return away + 180.0F * side * turn;
            }
            Vec3d dir = switch (facing) {
                case TOWARD -> f;
                case AWAY -> f.scale(-1.0D);
                // 侧身朝 −S：处决者在它左手边（和服务端 facingYaw 一致）
                case SIDE -> s.scale(-1.0D);
            };
            return yawOf(dir) + faceTurnAt(plan, t);
        }

        /** 背对处决者的套路挣开站起时转身转到几成（0~1，easeInOutSine）；别的情况恒为 0 */
        float turnProgress(long t) {
            return MercyClient.turnProgress(plan, t);
        }
    }

    /** 目标这一刻按哪种朝向摆（挣开站起时的转身另算） */
    static MercyVariant.Facing facingAt(MercyPlan.Plan plan, long t) {
        MercyVariant variant = plan.variant();
        if (!variant.thrall && variant.facing == MercyVariant.Facing.AWAY
                && plan.success() && t >= MercyTimeline.lich(plan).closeup) {
            // 背对处决者的套路成功：切特写那一刻转成面向处决者跪着
            return MercyVariant.Facing.TOWARD;
        }
        return variant.facing;
    }

    /** 偏开一个角度的套路成功切特写以后转正 */
    static float faceTurnAt(MercyPlan.Plan plan, long t) {
        MercyVariant variant = plan.variant();
        if (variant.faceTurn == 0.0F || plan.success() && t >= MercyTimeline.lich(plan).closeup) {
            return 0.0F;
        }
        return variant.faceTurn;
    }

    /** 不正对处决者的套路挣开站起时转身转到几成（0~1，easeInOutSine）；别的情况恒为 0 */
    static float turnProgress(MercyPlan.Plan plan, long t) {
        MercyVariant variant = plan.variant();
        if (variant.thrall || !variant.turnsToFace()
                || MercyTimeline.outcome(plan) != MercyTimeline.Outcome.ADVANCE) {
            return 0.0F;
        }
        int g = MercyTimeline.verdictFillMs(plan);
        MercyBeats.Lich b = MercyTimeline.lich(plan);
        float u = Mth.clamp((t - g - b.advanceTurnFrom) / (float) (b.advanceTurnTo - b.advanceTurnFrom), 0.0F, 1.0F);
        return (float) (0.5D - 0.5D * Math.cos(Math.PI * u));
    }

    private static final Int2ObjectOpenHashMap<Exec> BY_TARGET = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<Exec> BY_EXECUTOR = new Int2ObjectOpenHashMap<>();
    @Nullable
    private static Exec localExec;

    private MercyClient() {
    }

    // ==================== 查询 ====================

    /** 本地玩家是任何一场处决（含奴仆）的处决者、还没解锁 */
    public static boolean isActive() {
        return localExec != null && !localExec.released;
    }

    /** 该不该把原 HUD 藏起来（玄骸处决运镜中；失败时一直藏到横幅出来以后） */
    public static boolean hidesHud() {
        Exec e = localExec;
        return e != null && e.cinematic && e.elapsed() < e.hudUntilMs;
    }

    /** 本地处决者正停在选择那一拍、目标还在等选择：返回目标实体 id，否则 -1 */
    public static int choiceTargetId() {
        Exec e = localExec;
        if (e == null || !e.cinematic || !e.holding) {
            return -1;
        }
        return e.target() instanceof AbstractKuva k && k.getMercyChoice() == AbstractKuva.CHOICE_WAITING ? e.targetId : -1;
    }

    /** 这个实体是本地玩家正在处决（还没交还）的目标 */
    public static boolean isLocalTarget(int entityId) {
        Exec e = localExec;
        return e != null && e.targetId == entityId && e.elapsed() < e.handbackMs;
    }

    /** 本地玩家是一场玄骸处决的处决者、演出还没交还 */
    public static boolean isCinematic() {
        Exec e = localExec;
        return e != null && e.cinematic && e.elapsed() < e.handbackMs;
    }

    /** 这个实体（目标或处决者）正在演的处决已过多少毫秒；不在演返回 -1 */
    public static long elapsedMs(int entityId) {
        Exec e = BY_TARGET.get(entityId);
        if (e == null) {
            e = BY_EXECUTOR.get(entityId);
        }
        return e == null ? -1L : e.elapsed();
    }

    /** 同 {@link #elapsedMs}，但不受顿帧影响 */
    public static long rawElapsedMs(int entityId) {
        Exec e = BY_TARGET.get(entityId);
        return e == null ? -1L : e.rawElapsed();
    }

    /** 玄骸片段从真实时刻 {@code clipStartRaw} 开播，现在该用的速度（见 {@link MercyHitstop#clipSpeed}） */
    static double clipSpeed(AbstractKuva k, long clipStartRaw) {
        Exec e = BY_TARGET.get(k.getEntityId());
        if (e == null || e.hitstop == null || clipStartRaw < 0L) {
            return 1.0D;
        }
        return MercyHitstop.clipSpeed(e.stabs, e.hitstop, clipStartRaw, e.rawElapsed());
    }

    /** 本地玩家当前参与的那场处决；没有为 {@code null} */
    @Nullable
    public static View view() {
        Exec e = localExec;
        if (e == null) {
            return null;
        }
        long t = e.elapsed();
        return new View(e.targetId, e.executorId, e.plan, t, e.cinematic && t < e.handbackMs);
    }

    @Nullable
    static Exec local() {
        return localExec;
    }

    @Nullable
    static Exec byExecutor(int entityId) {
        return BY_EXECUTOR.isEmpty() ? null : BY_EXECUTOR.get(entityId);
    }

    @Nullable
    static Exec byTarget(int entityId) {
        return BY_TARGET.isEmpty() ? null : BY_TARGET.get(entityId);
    }

    static boolean anyActive() {
        return !BY_TARGET.isEmpty();
    }

    // ==================== 开始与结束 ====================

    /** 处决开始的效果包到了：a = 处决者 id + 1，b = 计划位，坐标 = 处决者站位 */
    public static void onBegin(KuvaFxPacket packet) {
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient level = mc.world;
        if (level == null) {
            return;
        }
        Entity target = level.getEntityByID(packet.entityId());
        if (target == null) {
            return;
        }
        begin(target, packet.a - 1, packet.b, packet.pos());
    }

    /**
     * 本地起一场处决（效果包和调试命令共用）。{@code standPos} 和目标重合时（以目标为原点发的调试包），
     * 按处决者现在的位置和套路的站位距离自己算站位
     */
    static void begin(Entity target, int executorId, int planBits, Vec3d standPos) {
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient level = mc.world;
        if (level == null) {
            return;
        }
        Exec old = BY_TARGET.get(target.getEntityId());
        if (old != null) {
            end(old);
        }
        old = BY_EXECUTOR.get(executorId);
        if (old != null) {
            end(old);
        }
        Entity executor = level.getEntityByID(executorId);
        Vec3d pl = target.getPositionVector();
        Vec3d pe = standPos;
        Vec3d horiz = new Vec3d(pe.x - pl.x, 0.0D, pe.z - pl.z);
        if (horiz.lengthSquared() < 0.09D) {
            Vec3d from = executor != null ? executor.getPositionVector() : pl.add(target.getLookVec());
            Vec3d d = new Vec3d(from.x - pl.x, 0.0D, from.z - pl.z);
            if (d.lengthSquared() < 1.0E-4D) {
                Vec3d look = target.getLookVec();
                d = new Vec3d(look.x, 0.0D, look.z);
            }
            if (d.lengthSquared() < 1.0E-4D) {
                d = new Vec3d(0.0D, 0.0D, 1.0D);
            }
            d = d.normalize();
            float dist = MercyPlan.decode(planBits).variant().standDist;
            pe = new Vec3d(pl.x + d.x * dist, executor != null ? executor.posY : pl.y, pl.z + d.z * dist);
            horiz = d;
        }
        Vec3d f = horiz.normalize();
        boolean local = mc.player != null && mc.player.getEntityId() == executorId;
        Exec e = new Exec(target.getEntityId(), executorId, planBits, pl, pe, f, local, target);
        BY_TARGET.put(e.targetId, e);
        BY_EXECUTOR.put(e.executorId, e);
        applyTargetFacing(e, target, 0L);
        if (local) {
            EntityPlayerSP p = mc.player;
            localExec = e;
            e.startPos = p.getPositionVector();
            e.startYaw = p.rotationYaw;
            e.startPitch = p.rotationPitch;
            p.motionX = 0.0D;
            p.motionY = Math.min(0.0D, p.motionY);
            p.motionZ = 0.0D;
            MercyCamera.onBegin(e);
        }
        // 第 0 ms 的阶段（收掉倒地低鸣）当帧就放
        e.timeline.advance(e, 0L);
    }

    /** 这只目标的处决被中断了（服务端发来倒地续上、或者状态退回倒地）：立刻收场 */
    static void interrupt(int targetId) {
        Exec e = BY_TARGET.get(targetId);
        if (e != null) {
            end(e);
        }
    }

    /** 全部清掉（下线、换维度、换世界） */
    static void clearAll() {
        for (Exec e : BY_TARGET.values().toArray(new Exec[0])) {
            end(e);
        }
        BY_TARGET.clear();
        BY_EXECUTOR.clear();
        localExec = null;
    }

    /** 收场：取消时间轴、改回视角、放开输入和混音、刀模和藏起来的处决者都恢复 */
    private static void end(Exec e) {
        BY_TARGET.remove(e.targetId, e);
        BY_EXECUTOR.remove(e.executorId, e);
        if (e.hero != null) {
            e.hero.cancel();
        }
        if (e == localExec) {
            MercyCamera.restore(e);
            KuvaMixer.release(DUCK_KEY, 150);
            MercyChoiceClient.clear();
            localExec = null;
        }
    }

    // ==================== 冻帧（调试命令） ====================

    /** 把本地正在进行的处决冻在 {@code ms}；本地没有就冻随便哪一场。没有任何处决返回 false */
    static boolean freeze(long ms) {
        Exec e = localExec;
        if (e == null) {
            for (Exec x : BY_TARGET.values()) {
                e = x;
                break;
            }
        }
        if (e == null) {
            return false;
        }
        e.frozenAt = Math.max(0L, ms);
        e.timeline.seek(e, e.elapsed());
        return true;
    }

    /** 解冻：从冻住的那一刻接着走 */
    static boolean unfreeze() {
        boolean any = false;
        for (Exec e : BY_TARGET.values()) {
            if (e.frozenAt >= 0L) {
                e.startMs = KuvaFxDirector.clockMs() - e.frozenAt;
                e.frozenAt = -1L;
                any = true;
            }
        }
        return any;
    }

    // ==================== 每帧 / 每 tick ====================

    /** 到点的演出阶段在世界渲染一开始就执行，几何当帧就画得出来 */
    @SubscribeEvent(order = 3, stage = EventStage.AFTER_SKY)
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || BY_TARGET.isEmpty()) {
            return;
        }
        for (Exec e : BY_TARGET.values().toArray(new Exec[0])) {
            e.timeline.advance(e, e.elapsed());
        }
    }

    /** 本地处决者的站位缓入按帧走，转头才不会一跳一跳；落到目标身后的套路接着按帧沿路线走 */
    @SubscribeEvent(order = 1)
    public static void onRenderTick(RenderFrameEvent.Pre event) {
        Exec e = localExec;
        if (e == null) {
            return;
        }
        EntityPlayerSP p = Minecraft.getMinecraft().player;
        if (p == null) {
            return;
        }
        long t = e.elapsed();
        if (e.easeDone) {
            if (e.variant.relocates() && t < e.handbackMs) {
                roam(e, p, t);
            } else if (MercyTimeline.outcome(e.plan) == MercyTimeline.Outcome.CONVERT && t < e.handbackMs) {
                roamConvert(e, p, t);
            }
            return;
        }
        float u = Mth.clamp(t / (float) EASE_IN_MS, 0.0F, 1.0F);
        float k = 1.0F - (1.0F - u) * (1.0F - u) * (1.0F - u);
        Vec3d pos = lerp(e.startPos, e.pe, k);
        Vec3d eye = pos.addVector(0.0D, p.getEyeHeight(), 0.0D);
        Vec3d d = e.anchor().subtract(eye);
        float yaw = yawOf(d);
        float pitch = pitchOf(d);
        float y = e.startYaw + Mth.wrapDegrees(yaw - e.startYaw) * k;
        float x = e.startPitch + (pitch - e.startPitch) * k;
        place(p, pos.x, pos.y, pos.z, y, x);
        if (u >= 1.0F && e.frozenAt < 0L) {
            e.easeDone = true;
        }
    }

    private static final MercyPose.Body ROAM = new MercyPose.Body();

    /**
     * 人真的沿路线走（第一人称、原版第三人称的镜头都跟着真实位置）。绕背时一直看着目标；
     * 从头顶翻过去的那套目标会跑到正下方，看向它的偏航角要跳半圈，所以朝向跟身体走，只有俯仰看着它
     */
    private static void roam(Exec e, EntityPlayerSP p, long t) {
        if (!MercyPose.body(e, t, ROAM)) {
            return;
        }
        Vec3d d = e.anchor().subtract(ROAM.x, ROAM.y + p.getEyeHeight(), ROAM.z);
        float yaw = e.variant.orbits() ? yawOf(d) : ROAM.yaw;
        double r = yaw * Mth.DEG_TO_RAD;
        double along = -Math.sin(r) * d.x + Math.cos(r) * d.z;
        float pitch = Mth.clamp((float) (Mth.atan2(-d.y, along) * Mth.RAD_TO_DEG), -89.0F, 89.0F);
        place(p, ROAM.x, ROAM.y, ROAM.z, yaw, pitch);
        p.fallDistance = 0.0F;
    }

    /** 感化收尾：后跃、转身走开都是真走（服务端这段不拉人），交还时人就在走到的地方；落地蹲那一下不往地里沉 */
    private static void roamConvert(Exec e, EntityPlayerSP p, long t) {
        if (t < MercyTimeline.lich(e.plan).closeup || !MercyPose.body(e, t, ROAM)) {
            return;
        }
        double y = Math.max(ROAM.y, e.pe.y);
        place(p, ROAM.x, y, ROAM.z, ROAM.yaw, 0.0F);
        if (!MercyCamera.takesOver(e)) {
            // 关了电影镜头时是原版第三人称：视线照转身走开的方向，镜头会甩到它那边、扎进它身子里；
            // 视线一直对着它，身子照轨道转，镜头就留在外侧、从前面看人走开
            Vec3d d = e.anchor().subtract(ROAM.x, y + p.getEyeHeight(), ROAM.z);
            float look = yawOf(d);
            p.rotationYaw = look;
            p.prevRotationYaw = look;
            p.rotationPitch = Mth.clamp(pitchOf(d), -30.0F, 30.0F);
            p.prevRotationPitch = p.rotationPitch;
        }
        p.fallDistance = 0.0F;
    }

    /** 绕目标转的角度依次试（先照原样往后走，再往两边偏）；宁可偏开走满，也不冲着墙走半程；后跃先跃满、再跃一半 */
    private static final float[] CONVERT_BEARINGS = {0.0F, 35.0F, -35.0F, 70.0F, -70.0F, 110.0F, -110.0F};
    private static final float[] CONVERT_WALKS = {1.0F, 0.55F};
    private static final float[] CONVERT_HOPS = {1.0F, 0.5F};
    /** 服务端离站位 4 格就当处决者跑了，留点余量 */
    private static final double CONVERT_REACH = 3.6D;

    /**
     * 选了感化：整条后跃、走开的路线上处决者的身子不碰方块、脚下有地、离站位不超过 {@value #CONVERT_REACH} 格的第一种走法。
     * 旁观者也照同一个世界挑，挑出来一样；都放不下就原地收刀转身
     */
    private static MercyPose.ConvertRoom pickConvertRoom(Exec e) {
        WorldClient level = Minecraft.getMinecraft().world;
        Entity who = e.executor();
        if (level == null || who == null) {
            return MercyPose.ConvertRoom.FULL;
        }
        for (float hop : CONVERT_HOPS) {
            for (float walk : CONVERT_WALKS) {
                for (float bearing : CONVERT_BEARINGS) {
                    MercyPose.ConvertRoom room = new MercyPose.ConvertRoom(bearing, hop, walk);
                    MercyPose.Track tr = MercyPose.track(e.plan, e.shortOutro, e.bodyScale, e.poseSeed(), room);
                    if (MercyPose.convertFits(e, tr, level, who, CONVERT_REACH)) {
                        return room;
                    }
                }
            }
        }
        return new MercyPose.ConvertRoom(0.0F, 0.0F, 0.0F);
    }

    private static void place(EntityPlayerSP p, double x, double y, double z, float yaw, float pitch) {
        p.setPosition(x, y, z);
        p.prevPosX = p.lastTickPosX = x;
        p.prevPosY = p.lastTickPosY = y;
        p.prevPosZ = p.lastTickPosZ = z;
        p.rotationYaw = yaw;
        p.rotationPitch = pitch;
        p.prevRotationYaw = yaw;
        p.prevRotationPitch = pitch;
        p.setRotationYawHead(yaw);
        p.prevRotationYawHead = yaw;
        p.renderYawOffset = yaw;
        p.prevRenderYawOffset = yaw;
    }

    @SubscribeEvent(order = 6)
    public static void onClientTickPost(ClientTickEvent.Post event) {
        if (!BY_TARGET.isEmpty()) {
            // 不画世界的帧（窗口最小化之类）也照样推进
            for (Exec e : BY_TARGET.values().toArray(new Exec[0])) {
                e.timeline.advance(e, e.elapsed());
                smoothTurn(e);
            }
        }
    }

    @SubscribeEvent(order = 6)
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) {
            if (!BY_TARGET.isEmpty()) {
                clearAll();
            }
            return;
        }
        if (isActive()) {
            swallowKeys(mc);
            EntityPlayerSP p = mc.player;
            if (p != null && localExec.easeDone) {
                p.motionX = 0.0D;
                p.motionZ = 0.0D;
            }
        }
        if (BY_TARGET.isEmpty()) {
            return;
        }
        for (Exec e : BY_TARGET.values().toArray(new Exec[0])) {
            tickExec(e);
        }
    }

    private static void tickExec(Exec e) {
        if (e.holding && !updateChoice(e)) {
            return;
        }
        long t = e.elapsed();
        Entity target = e.target();
        boolean mayVanish = MercyTimeline.targetMayVanish(e.plan, t + VANISH_SLACK_MS);
        if (target == null || removed(target)) {
            if (!mayVanish) {
                end(e);
                return;
            }
        } else if (target instanceof AbstractKuva kuva) {
            MercyState st = kuva.getMercyState();
            if (st == MercyState.EXECUTING) {
                e.seenExecuting = true;
            } else if (e.seenExecuting && !mayVanish && !brokeFree(e, st, t)) {
                // 处决中途退回倒地 / 复位 / 被提前离场：收场
                end(e);
                return;
            }
            if (kuva.isEntityAlive()) {
                applyTargetFacing(e, kuva, t);
            }
        }
        if (!e.handedBack && t >= e.handbackMs) {
            e.handedBack = true;
            if (e == localExec) {
                MercyCamera.restore(e);
            }
        }
        if (!e.released && e.handedBack) {
            boolean targetDone = target == null || removed(target) || !target.isEntityAlive()
                    || !(target instanceof AbstractKuva k) || k.getMercyState() != MercyState.EXECUTING;
            if (targetDone || t >= e.handbackMs + RELEASE_TIMEOUT_MS) {
                e.released = true;
            }
        }
        if (e.released && t >= e.endMs) {
            end(e);
        }
    }

    /**
     * 等选择结果：按目标同步数据的当前值认，2 / 3 就接着往下演（走到挂起点之前就到了也一样）。
     * 挂起超过上限还没结果就本地收场，只收演出、不发包。收场了返回 false
     */
    private static boolean updateChoice(Exec e) {
        byte c = e.target() instanceof AbstractKuva k ? k.getMercyChoice() : AbstractKuva.CHOICE_NONE;
        long t = e.elapsed();
        if (c == AbstractKuva.CHOICE_VANQUISH || c == AbstractKuva.CHOICE_CONVERT) {
            e.holding = false;
            if (c == AbstractKuva.CHOICE_CONVERT) {
                e.switchToConvert(t);
            }
            return true;
        }
        if (t < e.holdMs || e.frozenAt >= 0L) {
            return true;
        }
        long now = KuvaFxDirector.clockMs();
        if (e.holdSince < 0L) {
            e.holdSince = now;
        } else if (now - e.holdSince > e.holdLimitMs()) {
            LogUtil.warn("处决选择等了 " + (now - e.holdSince) + " ms 还没有结果，本地收场");
            end(e);
            return false;
        }
        return true;
    }

    /**
     * 玄骸挣脱以后离开「处决中」是正常的：失败分支转入离场；挣开站起转入起身、再回到能打的状态
     * （服务端在挣开那一 tick 就改状态，同步可能比本地时间轴早到一点，放宽 {@value #VANISH_SLACK_MS} ms）
     */
    private static boolean brokeFree(Exec e, MercyState st, long t) {
        return switch (MercyTimeline.outcome(e.plan)) {
            case FAIL -> st == MercyState.LEAVING && t >= MercyTimeline.breakFreeMs(e.plan);
            case ADVANCE -> (st == MercyState.RISING || st == MercyState.NONE)
                    && t + VANISH_SLACK_MS >= MercyTimeline.breakFreeMs(e.plan);
            default -> false;
        };
    }

    /**
     * 挣开站起时转身那一段：tick 开头按住的朝向在实体自己的 tick 里被抄进 O 值，渲染时两头一样、一 tick 跳一格。
     * 这里在实体 tick 之后把 O 值写成这一刻、当前值写成下一 tick 的朝向，画面上就按帧转过去
     */
    private static void smoothTurn(Exec e) {
        long t = e.elapsed();
        if (e.frozenAt >= 0L || (e.turnProgress(t) <= 0.0F && e.turnProgress(t + 50L) <= 0.0F)
                || e.turnProgress(t) >= 1.0F) {
            return;
        }
        if (!(e.target() instanceof EntityLivingBase le) || !le.isEntityAlive()) {
            return;
        }
        float now = e.targetYaw(t);
        float next = e.targetYaw(t + 50L);
        le.prevRotationYaw = now;
        le.prevRenderYawOffset = now;
        le.prevRotationYawHead = now;
        le.rotationYaw = next;
        le.renderYawOffset = next;
        le.setRotationYawHead(next);
    }

    /** 目标在处决开始那一刻被转向（服务端同时设同样的朝向）；期间每 tick 再按住，免得插值把它拧回去 */
    private static void applyTargetFacing(Exec e, Entity target, long t) {
        if (!(target instanceof EntityLivingBase le)) {
            return;
        }
        float yaw = e.targetYaw(t);
        le.rotationYaw = yaw;
        le.prevRotationYaw = yaw;
        le.renderYawOffset = yaw;
        le.prevRenderYawOffset = yaw;
        le.setRotationYawHead(yaw);
        le.prevRotationYawHead = yaw;
    }

    // ==================== 输入锁 ====================

    private static void swallowKeys(Minecraft mc) {
        var o = mc.gameSettings;
        swallow(o.keyBindAttack);
        swallow(o.keyBindUseItem);
        swallow(o.keyBindDrop);
        swallow(o.keyBindInventory);
        swallow(o.keyBindTogglePerspective);
        swallow(o.keyBindSwapHands);
        swallow(o.keyBindPickBlock);
        for (KeyBinding k : o.keyBindsHotbar) {
            swallow(k);
        }
        swallow(KuvaKeyMappings.ARCHIVE);
        swallow(KuvaKeyMappings.MERCY);
    }

    private static Field keyPressed;

    private static void swallow(KeyBinding k) {
        while (k.isPressed()) {
            // 吃空这一 tick 攒下的按键
        }
        unpress(k);
    }

    // 1.12.2：KeyBinding 没有只松开一个绑定的公开方法，setKeyBindState 会把同键的全松开
    static void unpress(KeyBinding k) {
        if (keyPressed == null) {
            keyPressed = Reflect.field(KeyBinding.class, "pressed", "field_74513_e");
        }
        Reflect.set(keyPressed, k, false);
    }

    // 1.12.2：这一 tick 的键盘、鼠标事件在 tick 开头之后才读进按键，紧接着就处理按键，
    // 只在 tick 开头吃一遍会漏掉刚按下的那一下，所以每来一个按键事件再吃一遍
    @SubscribeEvent(order = 2)
    public static void onKeyInput(InputEvent.Key event) {
        if (isActive()) {
            swallowKeys(Minecraft.getMinecraft());
        }
    }

    @SubscribeEvent(order = 2)
    public static void onMouseButton(InputEvent.MouseButton.Post event) {
        if (isActive()) {
            swallowKeys(Minecraft.getMinecraft());
        }
    }

    @SubscribeEvent(order = 1)
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!isActive()) {
            return;
        }
        MovementInput in = event.getInput();
        in.moveForward = 0.0F;
        in.moveStrafe = 0.0F;
        in.forwardKeyDown = in.backKeyDown = in.leftKeyDown = in.rightKeyDown = false;
        in.jump = false;
        in.sneak = false;
    }

    @SubscribeEvent(order = 1)
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (isActive()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(order = 1)
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (isActive()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    // ==================== HUD、处决者显隐 ====================

    @SubscribeEvent(priority = EventPriority.HIGH, order = 1)
    public static void onOverlay(RenderGuiLayerEvent.Pre event) {
        if (hidesHud() && !HUD_ALLOW.contains(event.getName())) {
            event.setCanceled(true);
        }
    }

    // ==================== 清场 ====================

    @SubscribeEvent(order = 3)
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
        MercyFx.clearAll();
    }

    /** 重生、换维度时本地玩家会换一个新实体 */
    @SubscribeEvent(order = 1)
    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        clearAll();
        MercyFx.clearAll();
    }

    @SubscribeEvent(order = 2)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof GuiGameOver && localExec != null) {
            end(localExec);
        }
    }

    // ==================== 小工具 ====================

    private static Vec3d lerp(Vec3d a, Vec3d b, double k) {
        return new Vec3d(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k);
    }

    private static boolean removed(Entity e) {
        return e.isDead;
    }

    /** 水平方向向量对应的偏航角（度，MC 约定：0 = 朝 +Z） */
    static float yawOf(Vec3d dir) {
        return (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
    }

    /** 方向向量对应的俯仰角（度，MC 约定：正 = 往下看） */
    static float pitchOf(Vec3d dir) {
        double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        return (float) -Math.toDegrees(Math.atan2(dir.y, h));
    }

    /**
     * 这只目标正在演的处决的计划位：本地有它的时间轴就用时间轴开场时的计划位，否则读同步数据。
     * 效果包常比同步数据先到，本地开发命令起的演出服务端根本没设计划位，两种情况目标都得跟着时间轴演
     */
    static int planBits(AbstractKuva target) {
        Exec e = BY_TARGET.isEmpty() ? null : BY_TARGET.get(target.getEntityId());
        return e != null ? e.planBits : target.getMercyPlan();
    }

    /** 启动时把「处决已过多久」的钩子接到本地时间轴上（动画控制器两端都会加载，不能直接引客户端类） */
    public static void installAnimHooks() {
        MercyAnimSelector.elapsedMs = e -> MercyClient.elapsedMs(e.getEntityId());
        MercyAnimSelector.planBits = MercyClient::planBits;
        MercyAnimSelector.rawElapsedMs = e -> MercyClient.rawElapsedMs(e.getEntityId());
        MercyAnimSelector.clipSpeed = MercyClient::clipSpeed;
    }
}
