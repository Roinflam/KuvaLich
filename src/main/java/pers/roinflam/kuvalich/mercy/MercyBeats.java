package pers.roinflam.kuvalich.mercy;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * 处决的节拍表，服务端和客户端共用一份。毫秒从处决开始那一帧算，每个套路一份。
 *
 * <p>服务端的 tick 一律从毫秒派生，不手抄：和客户端同时发生的拍四舍五入；必须落在客户端那一拍之后的
 * （挣开时的转身、奴仆落地换站位）向上取整；服务端独有、客户端没有对应画面的拍（第一刀后的通讯、判错后的台词、
 * 移除、聊天、进度）直接写 tick。</p>
 *
 * <p>判错 / 挣开之后的各拍都从「那一格填满」的时刻 g 算。成功段跟着第三刀走，第三刀挪了整段一起挪。</p>
 *
 * <p>{@code tools/anim/check_mercy_anim.py} 用正则读下面 {@code lich(...)} 那几行的刀时刻，和动画脚本里的表比，
 * 改行的写法要一起改脚本。</p>
 */
public final class MercyBeats {

    public static final int TICK_MS = 50;

    // ==================== 玄骸：相对量 ====================

    /** 起手抓住之后硬切进本套机位 */
    private static final int CUT_IN = 400;

    // 成功段，相对第三刀刺入
    /** 不和谐垫音、压混音 */
    private static final int VERDICT = 550;
    /** 刀口小火花 */
    private static final int LAST_SPARK = 570;
    /** 收玄骸的通讯窗 */
    private static final int COMM_DISMISS = 1000;
    /** 切跪地特写，选择窗口也在这一刻开 */
    private static final int CLOSEUP = 2000;
    /** 界面整组淡出 */
    private static final int HUD_SUCCESS_FADE = 2730;
    /** 切膝高第三人称（短版在这交还） */
    private static final int THIRD = 4650;
    /** 抽刀、消散 */
    private static final int DRAW_OUT = 4860;
    /** 服务端让它死（客户端从这一刻起不把实体消失当中断） */
    private static final int DEATH = 4880;
    /** 归还没收物品的光点；服务端同一刻发奖励、解锁 */
    private static final int RETURN_LIGHT = 5060;
    /** 交还控制；服务端同一刻发解密界面的完成提示 */
    private static final int SUCCESS_END = 5560;
    /**
     * 感化后段「背身而去」（相对第三刀，和上面同一个钟，挂起的时长不算，所以写成 CLOSEUP + 选定后多久）：
     * 拔刀、蹬地后跃、切双人侧面、落地、刀弹回腕里；转身走开（转身落脚和后三步）、它右拳按胸、他回头、它垂首、化雾；
     * 服务端在化雾快散完时让它离场（离场后 8 tick 移除，正好散完）；交还，同一刻解锁、投递。
     * 时刻照选定的候选 conv2v6 整体晚 200 ms（前面多了拔刀和后跃），和 build_mercy_anim.py 的 CONVERT_MS 对着
     */
    private static final int CONVERT_YANK = 120, CONVERT_HOP = 200, CONVERT_CUT = 330, CONVERT_LAND = 470,
            CONVERT_SNAP = 620, CONVERT_PIVOT = 920, CONVERT_LOOK = 2800, CONVERT_FIST = 2360, CONVERT_BOW = 3100,
            CONVERT_MIST = 3500;
    /** 转身那一步和后面三步落地，相对 CONVERT_PIVOT */
    private static final int[] CONVERT_STEPS = {400, 860, 1320, 1660};
    private static final int CONVERT_LEAVE = CLOSEUP + 4250;
    private static final int CONVERT_END = CLOSEUP + 5100;
    /** 化雾演多久（客户端从 convertMist 起放）；离场 tick + 8 tick 移除要落在它散完那一刻 */
    public static final int CONVERT_MIST_MS = 1150;

    // 界面，相对第三格填满
    /** 格下小点出现 */
    private static final int HUD_DOTS = -130;
    /** 用掉的那颗小点开始画斜杠 */
    private static final int HUD_DOT_SLASH = 100;

    // 踏背下刺，相对第二刀刺入
    /** 拔刀后化作一道红光 */
    private static final int E_BLINK = 470;
    /** 在它正面现身 */
    private static final int E_APPEAR = 850;

    // 判错，相对判错那一格填满（g）
    /** 挣脱的低吼声（客户端），和服务端的台词不是一回事 */
    private static final int FAIL_GROWL = 300;
    /** 挣脱、处决者被推开（客户端换挣脱片段；服务端同一刻开始推） */
    private static final int FAIL_BREAKFREE = 700;
    private static final int FAIL_WIDE = 2000;
    /** 暖色冲击、化雾；服务端同一刻进离场 */
    private static final int FAIL_ESCAPE = 2400;
    /** 交还；服务端同一刻解锁 */
    private static final int FAIL_END = 2750;
    /** 晋升横幅出来 */
    private static final int FAIL_BANNER = 2900;
    /** 原 HUD 回来（横幅出来以后） */
    private static final int FAIL_HUD = 3400;
    /** 服务端独有：台词、移除、给 Oull、记进度（tick，相对 g 那一 tick） */
    private static final int FAIL_TAUNT_LINE_TICKS = 26, FAIL_REMOVE_TICKS = 58, FAIL_CHAT_TICKS = 60,
            FAIL_PROGRESS_TICKS = 70;

    // 挣开站起，相对最后那一格填满（g）
    private static final int ADVANCE_GROWL = 300;
    /** 挣开、处决者被推开，开始站起来；服务端同一刻推人、进起身 */
    private static final int ADVANCE_BREAKFREE = 700;
    /** 背对处决者的套路边站边转过来（对着起身动作的 0.12~0.62 秒）；服务端在转完之后才跟上 */
    private static final int ADVANCE_TURN_FROM = 820, ADVANCE_TURN_TO = 1320;
    private static final int ADVANCE_WIDE = 1200;
    /** 折翼：挣开后多久切宽镜头 */
    private static final int F_WIDE_AFTER = 100;
    /** 站稳、交还；服务端同一刻回到能打的状态、解锁 */
    private static final int ADVANCE_END = 2300;

    /** 服务端独有：第一刀之后玄骸在通讯窗里说一句（tick，从处决开始算） */
    private static final int STAB_COMM_TICK = 20;

    // ==================== 奴仆 ====================

    /** 服务端让它死 */
    private static final int THRALL_DEATH = 1500;
    /** 收势时刀模先缩回 */
    private static final int THRALL_BLADE_GONE = 2050;
    /** 交还；服务端同一刻解锁 */
    private static final int THRALL_END = 2200;

    private static final Map<MercyVariant, Lich> LICH = new EnumMap<>(MercyVariant.class);
    private static final Map<MercyVariant, Thrall> THRALL = new EnumMap<>(MercyVariant.class);

    static {
        // 相邻两刀间隔的下限：玄骸挨刀片段要在刺入后 0.7 秒内回到末姿势（判错时从那里挣脱），再留一点余量。
        // 正面直刺「短—长」：第三刀前要拔刀（+580）、甩上头顶（150）、顶住（140）、蓄力（280），所以第二个下限是 1150
        // 背后锁颈「长—短」：第一刀拔出来（+520）以后往后勒住它的脖子憋一下（400），再蓄第二刀（130），所以第一个下限是 1050；
        //    第二、三刀之间只有拔刀松手（+380）和原地转一圈（430），连着捅
        // 贴身上挑「连珠」：两次都贴着下限，拔刀（+380）落回低位、蹲住（290）、蓄（90）就挑下一刀
        // 翻滚绕背「长—更长」：拔刀（+520）甩刀（140）、揪住往回拽（160）、蓄（130）是 950；第二刀拔刀往外撕（+380）、
        //    压低（80）、翻滚半圈（450）、落地拧身（190）、按住肩蓄力（170）加起来 1270，留点余量是 1300，再短翻滚就挤成小跳
        // 踏背下刺「慢—慢」：拔刀（+380）、往下蹲（80）、蹬地（80）、前空翻上背（320）、落背压住（60）、举刀蓄（180）；
        //    第二刀拔刀（+380）、化光（+470）、闪过去（380）、现身后蓄力（250）。两次都是 1100，下限 1050
        // 折翼「长—长」：第一刀拔出（+260）、攥着手腕拧两步把它压到脸贴地（560）、拧到底（620）、蓄（70）；
        //    第二刀拔出（+240）、沉下去踩上后腰窜到它右侧（830）、蓄（70）、先进一半顿住（240）。第一刀前的荡身在 0~770 里
        //    套路                    刺入                     填满                     刀间隔下限
        lich(MercyVariant.LICH_A, stabs(790, 1650, 2900), fills(830, 1650, 2900), gaps(850, 1150));
        lich(MercyVariant.LICH_B, stabs(790, 1940, 2810), fills(830, 1940, 2810), gaps(1050, 850));
        lich(MercyVariant.LICH_C, stabs(790, 1660, 2530), fills(830, 1660, 2530), gaps(850, 850));
        lich(MercyVariant.LICH_D, stabs(790, 1790, 3140), fills(830, 1790, 3140), gaps(950, 1300));
        lich(MercyVariant.LICH_E, stabs(790, 1890, 2990), fills(830, 1890, 2990), gaps(1050, 1050));
        // 折翼 250 ms 就蹬地荡起来，开场一下就切进机位：画出来的人站在 2 格外，第一人称的眼睛却在 1.25 格的真实站位上，
        // 正好在它挥过来的右臂里，留着第一人称只会糊一屏肩甲
        lich(MercyVariant.LICH_F, stabs(910, 2490, 3810), fills(950, 2490, 3810), gaps(1450, 1250), 0);
        // 断膝三方「短—长」，第二段将近两倍：第一刀拔出（+260）、往右一沉（110）、越背侧翻（540）、单膝缓冲到蓄好（170）、
        //    蓄（70）；第二刀拔出（+240）、扑出去前滚（630）、被攥住手腕僵住（310）、跟上半步（510）、蓄（490）、
        //    先进一半顿住（200）。110 ms 就蹬地滑铲，切镜放到 80
        lich(MercyVariant.LICH_G, stabs(1140, 2360, 4740), fills(1180, 2360, 4740), gaps(1150, 2250), 80);
        // 三掠「长—长」（第二段稍短）：第一刀拔出（+210）、停一拍（220）、二掠扑上后背蹬开后空翻落地（520）、蓄（240）；
        //    第二刀拔出（+180）、三掠腾空旋身越顶落地（540）、蓄（70）、先进一半顿住（280）。
        //    整套照候选拍子往后挪 130：开场整身轨道和真实站位的 200 ms 渐变走完才蹬出去，切镜照折翼放在 120
        lich(MercyVariant.LICH_H, stabs(850, 2040, 3110), fills(890, 2040, 3110), gaps(1100, 1000), 120);

        // 落地：绕到身后的两套整身轨道走到头的时刻，服务端这之后才把站位换过去
        //      套路                     刺入  落地
        thrall(MercyVariant.THRALL_1, 900, -1);
        thrall(MercyVariant.THRALL_2, 950, -1);
        thrall(MercyVariant.THRALL_3, 1000, -1);
        thrall(MercyVariant.THRALL_4, 800, 1640);
        thrall(MercyVariant.THRALL_5, 800, 1620);
    }

    private MercyBeats() {
    }

    /** 玄骸套路的节拍；传奴仆套路会抛异常 */
    public static Lich lich(MercyVariant v) {
        Lich b = LICH.get(v);
        if (b == null) {
            throw new IllegalArgumentException("not a lich variant: " + v);
        }
        return b;
    }

    /** 奴仆套路的节拍；传玄骸套路会抛异常 */
    public static Thrall thrall(MercyVariant v) {
        Thrall b = THRALL.get(v);
        if (b == null) {
            throw new IllegalArgumentException("not a thrall variant: " + v);
        }
        return b;
    }

    /** 每一刀刺入的时刻（副本）：玄骸三个，奴仆一个 */
    public static int[] stabMs(MercyVariant v) {
        return v.thrall ? new int[]{thrall(v).stab} : lich(v).stabMs();
    }

    /** 毫秒换成 tick，四舍五入（和客户端同时发生的拍） */
    public static int roundTicks(int ms) {
        return Math.round(ms / (float) TICK_MS);
    }

    /** 毫秒换成 tick，向上取整（必须落在客户端那一拍之后） */
    public static int ceilTicks(int ms) {
        return (ms + TICK_MS - 1) / TICK_MS;
    }

    public static final class Lich {
        public final MercyVariant variant;
        private final int[] stab;
        private final int[] fill;
        private final int[] minGap;
        private final int[] fillTick;
        /** 按 刀数 × 4 + 前缀 存每种结果的顿帧 */
        private final int[][] hitstop = new int[16][];
        private boolean hitstopShortened;

        public final int cutIn;
        public final int verdict, lastSpark, commDismiss, closeup, hudSuccessFade, third, drawOut, death, returnLight,
                successEnd;
        /** 选择窗口开（先等于跪地特写） */
        public final int choiceOpen;
        public final int convertLeave, convertEnd;
        /** 感化收尾各拍（同一个钟），见 {@code CONVERT_*} */
        public final int convertYank, convertHop, convertCut, convertLand, convertSnap, convertPivot, convertLook,
                convertFist, convertBow, convertMist;
        private final int[] convertSteps;
        public final int hudDots, hudDotSlash;
        /** 踏背下刺的化光、现身；别的套路是 −1 */
        public final int blink, appear;

        public final int failGrowl = FAIL_GROWL, failBreakFree = FAIL_BREAKFREE, failWide,
                failEscape = FAIL_ESCAPE, failEnd = FAIL_END, failBanner = FAIL_BANNER, failHud = FAIL_HUD;
        public final int advanceGrowl = ADVANCE_GROWL, advanceBreakFree = ADVANCE_BREAKFREE,
                advanceTurnFrom = ADVANCE_TURN_FROM, advanceTurnTo = ADVANCE_TURN_TO, advanceWide,
                advanceEnd = ADVANCE_END;

        // 服务端（tick，从处决开始算；判错、挣开的相对 g 那一 tick）
        /** 定案 = 第一格填满（客户端同一刻画第一格） */
        public final int settleTick;
        /** 第一刀之后的通讯，在第一格填满之后 */
        public final int stabCommTick;
        /** 背对处决者的套路成功时，切特写那一刻把它转过来 */
        public final int closeupTurnTick;
        public final int successDeathTick, successRewardTick, successCompleteTick;
        /**
         * 开窗向上取整，排在特写转身之后。窗口开着时服务端的处决钟停在这一 tick，落定后从这里接着走，
         * 所以后段（消灭的死亡 / 发奖 / 完成，感化的离场 / 交还）照旧用从处决开始算的 tick
         */
        public final int choiceOpenTick, convertLeaveTick, convertEndTick;
        public final int failPushTicks, failTauntLineTicks, failLeaveTicks, failUnlockTicks, failRemoveTicks,
                failChatTicks, failProgressTicks;
        /** 挣开：推人和起身同一拍；转身向上取整，落在客户端转完之后，免得交还时又拧回去 */
        public final int advanceRiseTicks, advanceTurnTicks, advanceStandTicks;

        private Lich(MercyVariant variant, int[] stab, int[] fill, int[] minGap, int cutIn) {
            this.variant = variant;
            this.stab = stab;
            this.fill = fill;
            this.minGap = minGap;
            int s3 = stab[2];
            this.cutIn = cutIn;
            verdict = s3 + VERDICT;
            lastSpark = s3 + LAST_SPARK;
            commDismiss = s3 + COMM_DISMISS;
            closeup = s3 + CLOSEUP;
            choiceOpen = closeup;
            convertLeave = s3 + CONVERT_LEAVE;
            convertEnd = s3 + CONVERT_END;
            int c = closeup;
            convertYank = c + CONVERT_YANK;
            convertHop = c + CONVERT_HOP;
            convertCut = c + CONVERT_CUT;
            convertLand = c + CONVERT_LAND;
            convertSnap = c + CONVERT_SNAP;
            convertPivot = c + CONVERT_PIVOT;
            convertLook = c + CONVERT_LOOK;
            convertFist = c + CONVERT_FIST;
            convertBow = c + CONVERT_BOW;
            convertMist = c + CONVERT_MIST;
            convertSteps = new int[CONVERT_STEPS.length];
            for (int i = 0; i < convertSteps.length; i++) {
                convertSteps[i] = convertPivot + CONVERT_STEPS[i];
            }
            hudSuccessFade = s3 + HUD_SUCCESS_FADE;
            third = s3 + THIRD;
            drawOut = s3 + DRAW_OUT;
            death = s3 + DEATH;
            returnLight = s3 + RETURN_LIGHT;
            successEnd = s3 + SUCCESS_END;
            hudDots = fill[2] + HUD_DOTS;
            hudDotSlash = fill[2] + HUD_DOT_SLASH;
            boolean e = variant == MercyVariant.LICH_E;
            blink = e ? stab[1] + E_BLINK : -1;
            appear = e ? stab[1] + E_APPEAR : -1;
            // 折翼被甩开时空翻落回站位外，落点正好在本套机位跟前；空翻一起就切宽镜头，别让他落在镜头脸上
            boolean f = variant == MercyVariant.LICH_F;
            failWide = f ? FAIL_BREAKFREE + F_WIDE_AFTER : FAIL_WIDE;
            advanceWide = f ? ADVANCE_BREAKFREE + F_WIDE_AFTER : ADVANCE_WIDE;

            fillTick = new int[3];
            for (int i = 0; i < 3; i++) {
                fillTick[i] = roundTicks(fill[i]);
            }
            settleTick = fillTick[0];
            // 断膝三方第一格在 24 tick 才填满，通讯往后推到它之后；别的套路定案都不晚于 20，照旧
            stabCommTick = Math.max(STAB_COMM_TICK, settleTick + 1);
            closeupTurnTick = roundTicks(closeup);
            successDeathTick = roundTicks(death);
            successRewardTick = roundTicks(returnLight);
            successCompleteTick = roundTicks(successEnd);
            choiceOpenTick = ceilTicks(choiceOpen);
            convertLeaveTick = roundTicks(convertLeave);
            convertEndTick = roundTicks(convertEnd);
            failPushTicks = roundTicks(FAIL_BREAKFREE);
            failTauntLineTicks = FAIL_TAUNT_LINE_TICKS;
            failLeaveTicks = roundTicks(FAIL_ESCAPE);
            failUnlockTicks = roundTicks(FAIL_END);
            failRemoveTicks = FAIL_REMOVE_TICKS;
            failChatTicks = FAIL_CHAT_TICKS;
            failProgressTicks = FAIL_PROGRESS_TICKS;
            advanceRiseTicks = roundTicks(ADVANCE_BREAKFREE);
            advanceTurnTicks = ceilTicks(ADVANCE_TURN_TO);
            advanceStandTicks = roundTicks(ADVANCE_END);

            for (int s = 1; s <= 3; s++) {
                for (int p = 0; p <= s; p++) {
                    hitstop[s * 4 + p] = fitHitstop(s, p);
                }
            }
        }

        /** 每刀先按 {@link MercyHitstop#desired} 停，哪条校验不过就把惹事的那一刀每次缩 5 ms，直到全过 */
        private int[] fitHitstop(int stabs, int prefix) {
            int n = MercyHitstop.stabCount(stabs, prefix);
            int[] s = Arrays.copyOf(stab, n);
            int[] h = new int[n];
            for (int i = 0; i < n; i++) {
                h[i] = MercyHitstop.desired(i, n);
            }
            int[] visible = serverVisibleMs(stabs, prefix);
            boolean success = stabs >= 3 && prefix >= 3;
            for (int bad = hitstopViolation(s, h, visible, success); bad >= 0; bad = hitstopViolation(s, h, visible, success)) {
                h[bad] = Math.max(0, h[bad] - 5);
                hitstopShortened = true;
            }
            return h;
        }

        /** 不满足的话返回该缩的那一刀，全过返回 −1 */
        private int hitstopViolation(int[] s, int[] h, int[] visible, boolean success) {
            for (int i = 0; i + 1 < s.length; i++) {
                if (s[i] + MercyHitstop.span(h[i]) > s[i + 1]) {
                    return i;
                }
            }
            for (int t : visible) {
                if (MercyHitstop.lag(s, h, t) > MercyHitstop.MAX_SERVER_LAG_MS) {
                    return worstStab(s, h, t);
                }
            }
            if (success) {
                // 停在选择那一拍时演出钟得已经追平（挂起按演出钟到没到 choiceOpen 判）；抽刀不能晚于服务端让它死
                int deathMs = successDeathTick * TICK_MS;
                if (MercyHitstop.lag(s, h, choiceOpen) > 0.0D) {
                    return worstStab(s, h, choiceOpen);
                }
                if (deathMs - MercyHitstop.lag(s, h, deathMs) < drawOut) {
                    return worstStab(s, h, deathMs);
                }
            }
            return -1;
        }

        private static int worstStab(int[] s, int[] h, int t) {
            int worst = 0;
            double max = -1.0D;
            for (int i = 0; i < s.length; i++) {
                double lag = MercyHitstop.lagOf(s[i], h[i], t);
                if (lag > max) {
                    max = lag;
                    worst = i;
                }
            }
            return worst;
        }

        /**
         * 这一场每一刀的顿帧（毫秒），按实际捅的刀数给（{@link MercyHitstop#stabCount}），已经按服务端可见时刻校验过
         */
        public int[] hitstopMs(int stabs, int prefix) {
            int s = Math.max(1, Math.min(3, stabs));
            int p = Math.max(0, Math.min(s, prefix));
            return hitstop[s * 4 + p].clone();
        }

        /** 建表时有没有哪一刀因为校验不过被缩短（GameTest 查，正常的表不该缩） */
        public boolean hitstopShortened() {
            return hitstopShortened;
        }

        public int[] stabMs() {
            return stab.clone();
        }

        /** 第 {@code i} 刀（从 0 起）刺入 */
        public int stab(int i) {
            return stab[i];
        }

        /** 感化收尾走开时第 {@code i} 步（0 = 转身那一步）落地 */
        public int convertStep(int i) {
            return convertSteps[i];
        }

        public int convertStepCount() {
            return convertSteps.length;
        }

        /** 第 {@code k} 格（1~3）填满发光 */
        public int fill(int k) {
            return fill[Math.max(1, Math.min(3, k)) - 1];
        }

        /** 第 {@code k} 格（1~3）填满的那一 tick */
        public int fillTick(int k) {
            return fillTick[Math.max(1, Math.min(3, k)) - 1];
        }

        /** 第 {@code i} 刀和第 {@code i + 1} 刀（从 0 起）之间至少隔多久 */
        public int minGap(int i) {
            return minGap[i];
        }

        /**
         * 这一场服务端会动手的各个时刻（毫秒，tick × 50，升序）：定案、通讯、推开、转身、离场、解锁、死亡、发奖等。
         * 客户端的演出钟只能在这些时刻之间拧，到了这些时刻要回到原样
         */
        public int[] serverVisibleMs(int stabs, int prefix) {
            int[] t;
            if (prefix < stabs) {
                int g = fillTick(prefix + 1);
                t = new int[]{settleTick, prefix >= 1 ? stabCommTick : settleTick, g + failPushTicks,
                        g + failTauntLineTicks, g + failLeaveTicks, g + failUnlockTicks, g + failRemoveTicks,
                        g + failChatTicks, g + failProgressTicks};
            } else if (stabs < 3) {
                int g = fillTick(stabs);
                t = new int[]{settleTick, stabCommTick, g + advanceRiseTicks, g + advanceTurnTicks, g + advanceStandTicks};
            } else {
                t = new int[]{settleTick, stabCommTick, closeupTurnTick, successDeathTick, successRewardTick,
                        successCompleteTick};
            }
            int[] ms = Arrays.stream(t).distinct().sorted().toArray();
            for (int i = 0; i < ms.length; i++) {
                ms[i] *= TICK_MS;
            }
            return ms;
        }
    }

    public static final class Thrall {
        public final MercyVariant variant;
        public final int stab, drawOut;
        public final int death = THRALL_DEATH, bladeGone = THRALL_BLADE_GONE, end = THRALL_END;
        /** 整身轨道走到身后的时刻；不换站位的套路是 −1 */
        public final int land;
        /** 定案 = 刺入那一 tick */
        public final int settleTick;
        public final int deathTick, unlockTick;
        /** 落地换站位，向上取整，落在整身轨道走完之后；不换站位的套路是 −1 */
        public final int landTick;

        private Thrall(MercyVariant variant, int stab, int land) {
            this.variant = variant;
            this.stab = stab;
            // 前三式短暂压住目标，翻身与飞跃在落地前已经抽离。
            this.drawOut = stab + switch (variant) {
                case THRALL_1 -> 480;
                case THRALL_2 -> 430;
                case THRALL_3 -> 440;
                case THRALL_4 -> 80;
                case THRALL_5 -> 50;
                default -> throw new IllegalArgumentException(variant.name());
            };
            this.land = land;
            settleTick = Math.max(1, roundTicks(stab));
            deathTick = roundTicks(death);
            unlockTick = roundTicks(end);
            landTick = land < 0 ? -1 : ceilTicks(land);
        }
    }

    private static void lich(MercyVariant v, int[] stab, int[] fill, int[] minGap) {
        lich(v, stab, fill, minGap, CUT_IN);
    }

    private static void lich(MercyVariant v, int[] stab, int[] fill, int[] minGap, int cutIn) {
        LICH.put(v, new Lich(v, stab, fill, minGap, cutIn));
    }

    private static void thrall(MercyVariant v, int stab, int land) {
        THRALL.put(v, new Thrall(v, stab, land));
    }

    private static int[] stabs(int... ms) {
        return ms;
    }

    private static int[] fills(int... ms) {
        return ms;
    }

    private static int[] gaps(int... ms) {
        return ms;
    }
}
