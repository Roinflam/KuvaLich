package pers.roinflam.kuvalich.client.lich;

import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.client.Minecraft;
import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.Screen;
import net.minecraft.client.resources.I18n;
import pers.roinflam.kuvalich.mc112.text.Component;
import pers.roinflam.kuvalich.mc112.text.MutableComponent;
import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.mc112.text.FormattedCharSequence;
import pers.roinflam.kuvalich.mc112.gui.Keys;
import pers.roinflam.kuvalich.mc112.gui.Window;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.item.ItemStack;
import javax.annotation.Nullable;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.render.GlPreset;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiLayerEvent;
import pers.roinflam.kuvalich.capability.RequiemCard;
import pers.roinflam.kuvalich.client.KuvaKeyMappings;
import pers.roinflam.kuvalich.client.comm.CommText;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.gui.requiem.GuiShapes;
import pers.roinflam.kuvalich.client.gui.screens.inventory.ArchivePageScreen;
import pers.roinflam.kuvalich.client.gui.requiem.MurmurTriangle;
import pers.roinflam.kuvalich.client.gui.requiem.RequiemSigils;
import pers.roinflam.kuvalich.client.sound.KuvaSoundInstance;
import pers.roinflam.kuvalich.client.sound.KuvaSoundPlayer;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.init.KuvaLichSounds;
import pers.roinflam.kuvalich.nemesis.LichLine;
import pers.roinflam.kuvalich.nemesis.LichPersona;
import pers.roinflam.kuvalich.nemesis.LichState;
import pers.roinflam.kuvalich.nemesis.LichTraits;
import pers.roinflam.kuvalich.nemesis.RageTier;
import pers.roinflam.kuvalich.network.packet.AllyCommandPacket;
import pers.roinflam.kuvalich.network.packet.LichArchivePacket;
import pers.roinflam.kuvalich.network.packet.LichStatePacket;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 玄骸档案（K 键）：只看不改的一整屏
 *
 * <p>左栏是这只玄骸本身（{@link ArchiveDossier}，按物理像素排的「宿敌卷宗」）：等级徽记压着名字、第几只、状态，
 * 怒气五段条，武器、体质、弱点 · 抗性、能力、交战几张卷宗卡；中间是它的全身像，能按住左键拖着转身，
 * 开档案时它会说一句；右栏是玩家这边：当前放着的安魂卡、处决记录、已揭示的密语，最下面是被它拿走的东西。
 * 全屏不画外框，中间和右栏之间一条竖的分隔线。</p>
 *
 * <p>打开动画：先压暗、铺墨烟（0~250 ms），标题、分隔线、右栏、状态行淡入（300~600 ms），
 * 左栏和模型最后出来（1500~1900 ms，模型从暗剪影里亮起来）。客户端选项 {@code archive_intro} 关掉、
 * 或者 10 秒内重开，所有东西 150 ms 一起淡入。底下一直放着灭骸之扉那条循环底噪（400 ms 淡入、关时 300 ms 淡出）。</p>
 *
 * <p>数据：打开时向服务端要一份档案，开着时每 5 秒再要一次；包回来之前用上次的，从没收到过的地方显示「……」。
 * 名字、等级、怒气、状态行读推送的状态（{@link ClientLichState}），比档案包更新得勤。
 * 调试命令可以塞一份假数据进来（{@link #demo}），那时完全不看服务端。</p>
 *
 * <p>不暂停游戏：交战中也能开，世界照常跑。窗口很小（宽 &lt; 360 或高 &lt; 200 个界面单位）时不画模型和能力图标，
 * 左右两栏各占一半宽。</p>
 */
public class LichArchiveScreen extends Screen {

    private static final ResourceLocation SMOKE = KuvaIds.of(Reference.MOD_ID, "textures/gui/archive/smoke.png");
    private static final ResourceLocation BACKLIGHT = KuvaIds.of(Reference.MOD_ID,
            "textures/gui/archive/backlight.png");
    /** 1.12.2 默认丢 α < 0.1，背光的软边会被切成硬边；1.20.1 的贴图着色器只丢全透明 */
    private static final GlPreset SOFT_EDGE = GlPresets.spec().alphaFunc(GL11.GL_GREATER, 0.0F);

    /**
     * 整张档案往屏幕外推这么多；模型、物品、提示框都在这之上再往外推，跟着一起挪。
     * 聊天栏、热栏透出来的问题不靠它，见 {@link HideHud}
     */
    private static final float ARCHIVE_Z = 200.0F;

    /** 打开动画的几个时刻（ms） */
    private static final int T_DIM = 250;
    private static final int T_FRAME_IN = 300;
    private static final int T_FRAME_DONE = 600;
    private static final int T_BODY_IN = 1500;
    private static final int T_BODY_DONE = 1900;
    /** 快速淡入（不放打开动画时）用多久 */
    private static final int T_QUICK = 150;
    /** 模型开口后多久字幕开始擦出 */
    private static final int SUBTITLE_DELAY = 670;
    /** 字幕停留：clamp(1600 + 120 × (汉字 + 0.4 × 拉丁字符), 2500, 7000)，不短于嘟囔时长 + 300 ms */
    private static final int HOLD_BASE_MS = 1600;
    private static final int HOLD_PER_UNIT_MS = 120;
    private static final int HOLD_MIN_MS = 2500;
    private static final int HOLD_MAX_MS = 7000;
    private static final int MUTTER_TAIL_MS = 300;
    private static final int SUBTITLE_FADE_MS = 250;
    /** 10 秒内重开不放打开动画；同一只玄骸 10 分钟内只在档案里说一次话 */
    private static final long QUICK_REOPEN_MS = 10_000L;
    private static final long TALK_COOLDOWN_MS = 10L * 60L * 1000L;
    /** 开着时多久重新要一次档案 */
    private static final long REFRESH_MS = 5000L;

    /** 模型默认往画面左边偏多少度；没拖的时候在这附近 ±6° 慢摆，8 秒一个来回 */
    private static final float DEFAULT_YAW = 20.0F;
    private static final float SWAY_DEG = 6.0F;
    private static final float SWAY_PERIOD_MS = 8000.0F;
    /** 松手后转回默认朝向用多久 */
    private static final int YAW_RETURN_MS = 1500;

    /** 能力图标的说明，下标和 {@link LichTraits} 的技能序号一致 */
    private static final String[] ABILITY_KEYS = {
            "kuvalich.archive.ability.adaptive", "kuvalich.archive.ability.fury",
            "kuvalich.archive.ability.regen", "kuvalich.archive.ability.quake",
            "kuvalich.archive.ability.lifesteal"
    };

    /** 上次关档案的时刻（真实时钟），判断 10 秒内重开 */
    private static long lastCloseMs = Long.MIN_VALUE / 4;
    /** 每只玄骸（按种子）上次在档案里说话的时刻（真实时钟），只在内存里 */
    private static final Map<Integer, Long> TALKED = new HashMap<>();

    /** 调试用的假档案；名册的操作直接改它（不连服务端） */
    @Nullable
    private LichArchivePacket.Data demo;

    private long openClock;
    private boolean quick;
    private boolean started;
    @Nullable
    private KuvaSoundInstance ambience;
    private long nextRefreshMs;

    // ---- 模型朝向 ----
    private boolean dragging;
    private double dragStartX;
    private float dragStartYaw;
    private float yawNow = DEFAULT_YAW;
    private float returnFromYaw;
    private long returnStartClock = Long.MIN_VALUE / 4;

    // ---- 嘲讽 ----
    private boolean talkPlanned;
    private long talkStartClock;
    private long subtitleStartClock;
    private long subtitleEndClock;
    private int talkSeed;
    @Nullable
    private List<FormattedCharSequence> subtitleLines;
    private int subtitleWidth;
    private int wipeMs;
    @Nullable
    private LichVoice.Schedule voice;

    // ---- 缓存 ----
    @Nullable
    private ClientLichState.State stateSource;
    private LichStatePacket stateView = LichStatePacket.EMPTY;
    @Nullable
    private LichPuppet.Pose pose;

    // ---- 左栏、三角 ----
    private final ArchiveDossier dossier = new ArchiveDossier();
    private final ArchiveTriangles triangles = new ArchiveTriangles();
    /** 右栏密语三角最低到哪（界面坐标，含互换时的弧线），「被它拿走的东西」从这下面排 */
    private float murmurBottom;

    // ---- 这一帧的悬停 ----
    @Nullable
    private List<Component> hoverLines;
    private ItemStack hoverStack = ItemStack.EMPTY;
    /** 悬停的是一件去掉过 NBT 的被没收物品 */
    private boolean hoverSlim;

    public LichArchiveScreen() {
        this(null);
    }

    /**
     * @param demo 调试用的假档案；给了就完全不看服务端的数据
     */
    public LichArchiveScreen(@Nullable LichArchivePacket.Data demo) {
        super(Component.translatable("kuvalich.archive.title"));
        this.demo = demo;
        dossier.rosterActions = (action, gen) -> {
            if (this.demo != null) {
                this.demo = demoCommand(this.demo, action, gen);
            } else {
                AllyCommandPacket.send(action, gen);
            }
        };
    }

    /** 假档案上照服务端的规矩改名册：设为出战；遣散后出战的回到最新感化的那只 */
    private static LichArchivePacket.Data demoCommand(LichArchivePacket.Data d, int action, int gen) {
        List<LichArchivePacket.Ally> in = d.roster();
        List<LichArchivePacket.Ally> out = new ArrayList<>(in.size());
        boolean releasedActive = false;
        for (LichArchivePacket.Ally al : in) {
            if (action == AllyCommandPacket.RELEASE && al.generation() == gen) {
                releasedActive = al.active();
                continue;
            }
            boolean active = action == AllyCommandPacket.SET_ACTIVE ? al.generation() == gen : al.active();
            out.add(new LichArchivePacket.Ally(al.name(), al.generation(), al.rank(), al.seed(), al.weapon(),
                    al.element(), al.ephemera(), active, al.present()));
        }
        if (releasedActive && !out.isEmpty()) {
            LichArchivePacket.Ally last = out.remove(out.size() - 1);
            out.add(new LichArchivePacket.Ally(last.name(), last.generation(), last.rank(), last.seed(), last.weapon(),
                    last.element(), last.ephemera(), true, false));
        }
        return d.withRoster(out, d.rosterCap(), d.inboxCount());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        if (started) {
            return;
        }
        started = true;
        openClock = KuvaFxDirector.clockMs();
        long real = millis();
        boolean reopen = real - lastCloseMs < QUICK_REOPEN_MS;
        quick = !EffectsDisplayConfig.archiveIntro() || reopen;
        if (demo == null) {
            ClientLichArchive.request();
        }
        nextRefreshMs = real + REFRESH_MS;
        ambience = KuvaSoundPlayer.play(KuvaSoundPlayer.uiLoop(KuvaLichSounds.BLOCK_REQUIEM_GATE_AMBIENCE.get(), 1.0F, 400));
        planTalk(EffectsDisplayConfig.archiveIntro() || !reopen, real);
    }

    @Override
    public void tick() {
        if (minecraft == null || minecraft.player == null) {
            onClose();
            return;
        }
        long real = millis();
        if (demo == null && real >= nextRefreshMs) {
            nextRefreshMs = real + REFRESH_MS;
            ClientLichArchive.request();
        }
    }

    @Override
    public void removed() {
        lastCloseMs = millis();
        if (ambience != null) {
            ambience.fadeOut(300);
            ambience = null;
        }
        if (voice != null) {
            LichVoice.stop(voice, 150);
            voice = null;
        }
    }

    /** 1.20.1 {@code KeyMapping.matches}：只比键，不看冲突环境和修饰键；1.12.2 按键绑的是 LWJGL 键码 */
    private static boolean archiveKey(int scanCode) {
        return scanCode != 0 && KuvaKeyMappings.ARCHIVE.getKeyCode() == scanCode;
    }

    private static long millis() {
        return Minecraft.getSystemTime();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // 「查看全部」开着时 Esc、档案键都只关它，档案留着
        if (dossier.takenOpen && (keyCode == Keys.KEY_ESCAPE || archiveKey(scanCode))) {
            dossier.closeTaken();
            click();
            return true;
        }
        if (dossier.rosterOpen && (keyCode == Keys.KEY_ESCAPE || archiveKey(scanCode))) {
            dossier.closeRoster();
            click();
            return true;
        }
        if (archiveKey(scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (dossier.takenOpen) {
            dossier.panelClick(mx, my, button);
            if (!dossier.takenOpen) {
                click();
            }
            return true;
        }
        if (dossier.rosterOpen) {
            if (dossier.rosterPanelClick(mx, my, button)) {
                click();
            }
            return true;
        }
        if (button == 0 && dossier.clickTaken(mx, my)) {
            click();
            return true;
        }
        if (button == 0 && dossier.clickRoster(mx, my)) {
            click();
            return true;
        }
        if (button == 0 && !small() && mx > dossier.leftEdgeGui() && mx < width * 0.75F && my < height * 0.88F) {
            dragging = true;
            dragStartX = mx;
            dragStartYaw = yawNow;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dossier.takenOpen) {
            if (button == 0) {
                dossier.panelDrag(my);
            }
            return true;
        }
        if (dragging && button == 0) {
            yawNow = dragStartYaw - (float) (mx - dragStartX);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dossier.takenOpen && button == 0) {
            dossier.panelRelease();
            return true;
        }
        if (dragging && button == 0) {
            dragging = false;
            returnFromYaw = yawNow;
            returnStartClock = KuvaFxDirector.clockMs();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (dossier.takenOpen) {
            dossier.panelScroll(delta);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    /** 开、关「查看全部」的轻响，和冒险指南点按的那一声相同 */
    private static void click() {
        KuvaSoundPlayer.play(KuvaSoundPlayer.ui(KuvaLichSounds.UI_GUIDE_CLICK.get(), 1.0F, 1.0F));
    }

    // ==================== 数据 ====================

    @Nullable
    private LichArchivePacket.Data data() {
        return demo != null ? demo : ClientLichArchive.get();
    }

    /** 状态那一套：调试数据 → 推送的状态 → 档案包里那份 → 空 */
    private LichStatePacket state(@Nullable LichArchivePacket.Data data) {
        if (demo != null) {
            return demo.state();
        }
        ClientLichState.State s = ClientLichState.get();
        if (s != ClientLichState.NONE) {
            if (s != stateSource) {
                stateSource = s;
                stateView = new LichStatePacket(s.state(), s.waitReason(), s.name(), s.seed(), s.weapon(), s.rank(),
                        s.ragePermille(), s.tier(), s.clues(), s.cooldownSec(), s.generation(), s.paused(),
                        s.ephemera());
            }
            return stateView;
        }
        return data != null ? data.state() : LichStatePacket.EMPTY;
    }

    private static boolean hasLich(LichStatePacket st) {
        return st.state != LichState.UNBORN && st.name != null && !st.name.isEmpty();
    }

    // ==================== 嘲讽 ====================

    /** 开档案时决定这次要不要说话：有玄骸、不是 10 秒内重开（或者开着打开动画）、这只 10 分钟内没在档案里说过 */
    private void planTalk(boolean allowed, long real) {
        LichStatePacket st = state(data());
        if (!allowed || !hasLich(st)) {
            return;
        }
        Long last = TALKED.get(st.seed);
        if (last != null && real - last < TALK_COOLDOWN_MS) {
            return;
        }
        // 和服务端发的台词一样按这只的性格挑那一套
        LichLine line = LichLine.ARCHIVE;
        int pick = Math.floorMod((int) (real / 997L) ^ st.seed, line.count());
        String raw = Component.translatable(line.key(LichPersona.of(st.seed), pick)).getString();
        String plain = CommText.plain(raw);
        MutableComponent text = CommText.parse(raw);
        talkSeed = st.seed;
        talkStartClock = openClock + (quick ? T_QUICK : T_BODY_IN);
        subtitleStartClock = talkStartClock + SUBTITLE_DELAY;
        wipeMs = CommText.wipeDurationMs(plain);
        int han = CommText.hanCount(plain);
        int latin = CommText.latinCount(plain);
        int hold = Mth.clamp(Math.round(HOLD_BASE_MS + HOLD_PER_UNIT_MS * (han + 0.4F * latin)), HOLD_MIN_MS, HOLD_MAX_MS);
        LichVoice.Schedule sch = LichVoice.schedule(talkSeed, plain, subtitleStartClock);
        hold = Math.max(hold, sch.lengthMs() + MUTTER_TAIL_MS);
        subtitleEndClock = subtitleStartClock + hold;
        pendingRaw = text;
        pendingPlain = plain;
        talkPlanned = true;
        TALKED.put(st.seed, real);
    }

    private MutableComponent pendingRaw;
    private String pendingPlain;
    private boolean voiceStarted;

    // ==================== 画 ====================

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        hoverLines = null;
        hoverStack = ItemStack.EMPTY;
        hoverSlim = false;
        // 「查看全部」开着时底下的档案不响应悬停：鼠标挪到窗口外面再画
        int pmx = mx;
        int pmy = my;
        if (dossier.takenOpen || dossier.rosterOpen) {
            mx = -10000;
            my = -10000;
        }
        long now = KuvaFxDirector.clockMs();
        long t = now - openClock;
        int w = width;
        int h = height;
        Font f = font;
        float lw = GuiShapes.pixels(g, GuiShapes.lineWidthPx());

        float eDim = quick ? FxCurve.clamp01(t / (float) T_QUICK) : FxCurve.easeOutCubic(FxCurve.clamp01(t / (float) T_DIM));
        float eFrame = quick ? eDim : inOutCubic(FxCurve.clamp01((t - T_FRAME_IN) / (float) (T_FRAME_DONE - T_FRAME_IN)));
        float eBody = quick ? eDim : inOutCubic(FxCurve.clamp01((t - T_BODY_IN) / (float) (T_BODY_DONE - T_BODY_IN)));

        LichArchivePacket.Data data = data();
        LichStatePacket st = state(data);
        boolean lich = hasLich(st);
        boolean small = small();
        boolean known = demo != null || data != null || ClientLichState.get() != ClientLichState.NONE;
        dossier.layout(Minecraft.getMinecraft(), small);
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, ARCHIVE_Z);

        // ---- 压暗 + 墨烟 ----
        g.fill(0, 0, w, h, GuiShapes.argb(0x000000, 0.85F * eDim));
        drawSmoke(g, w, h, now, 0.4F * eDim);

        // ---- 列分隔：左栏是一张张卷宗卡，自己分得开，只在中间和右栏之间画一条 ----
        GuiShapes.begin(g);
        int sep = GuiShapes.argb(FxPalette.KUVA_PALE, 0.12F * eFrame);
        float sepX = small ? w * 0.5F : w * 0.750F;
        GuiShapes.hairline(g, sepX, h * 0.08F, sepX, h * 0.88F, lw, sep);
        GuiShapes.end();

        // ---- 中间：背光、地面线、模型、微粒 ----
        if (!small) {
            drawStage(g, w, h, now, t, st, lich, eFrame, eBody, partialTick, lw);
        }

        // ---- 左栏 ----
        dossier.drawLeft(g, f, mx, my, st, lich, known, data, now, eFrame, eBody);
        takeHover();

        // ---- 右栏 ----
        float rx0 = small ? w * 0.52F : w * 0.775F;
        float rx1 = small ? w * 0.96F : w * 0.930F;
        drawRight(g, f, mx, my, rx0, rx1, w, h, now, st, data, eFrame, lw);
        if (known) {
            // 被它拿走的东西：密语三角下面空 3 个字像素，到关闭提示上面 3 个字像素为止
            float gap = dossier.u / (float) Window.get().getGuiScale();
            dossier.drawTaken(g, f, mx, my, rx0, rx1, murmurBottom + 3.0F * gap, closeHintTop(h) - 3.0F * gap,
                    data, eBody);
            takeHover();
        }

        // ---- 关闭提示、待领取 ----
        drawStatus(g, f, mx, my, rx0, h, data, eFrame);

        // ---- 字幕 ----
        if (!small) {
            // 立绘是立体模型，朝镜头凸出的部分（整页抬 ARCHIVE_Z 之后再加模型自己的 50 + 1.3 × 缩放）比字的 z 靠前，
            // 字幕压在它腿上时被深度测试吃掉。先把排着的都画掉、清一次深度，字幕、名牌连同擦出动画一律压在模型上面；
            // 悬停提示框在这之后画，照样在最上层。跟模型多大、朝哪转都无关，不用去凑一个够高的 z
            g.flush();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.IS_RUNNING_ON_MAC);
            drawSubtitle(g, f, w, h, now, st);
        }
        g.flush();

        // ---- 「查看全部」：盖在最上面，同样先清深度，模型、字幕都压不过它 ----
        if (dossier.takenOpen) {
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.IS_RUNNING_ON_MAC);
            hoverLines = null;
            hoverStack = ItemStack.EMPTY;
            hoverSlim = false;
            mx = pmx;
            my = pmy;
            dossier.drawTakenPanel(g, f, mx, my, data);
            takeHover();
            g.flush();
        } else if (dossier.rosterOpen) {
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.IS_RUNNING_ON_MAC);
            hoverLines = null;
            hoverStack = ItemStack.EMPTY;
            hoverSlim = false;
            mx = pmx;
            my = pmy;
            dossier.drawRosterPanel(g, f, mx, my, data);
            takeHover();
            g.flush();
        }

        // ---- 悬停提示 ----
        if (!hoverStack.isEmpty() && hoverSlim) {
            // 包里去掉了这件的 NBT，原版提示框只剩种类和数量（附魔、内容物都没有），末尾说明一句，免得以为东西变了
            List<Component> lines = new ArrayList<>();
            for (String line : GuiGraphics.itemTooltipLines(Minecraft.getMinecraft(), hoverStack)) {
                lines.add(Component.literal(line));
            }
            lines.add(Component.translatable("kuvalich.archive.confiscated.slim").withStyle(TextFormatting.GRAY));
            Services.client().renderItemTooltip(g, f, lines, hoverStack, mx, my);
        } else if (!hoverStack.isEmpty()) {
            g.renderTooltip(f, hoverStack, mx, my);
        } else if (hoverLines != null) {
            g.renderComponentTooltip(f, hoverLines, mx, my);
        }
        g.pose().popPose();
    }

    private boolean small() {
        return width < 360 || height < 200;
    }

    private static float inOutCubic(float t) {
        return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 3.0D) / 2.0F;
    }

    /**
     * 字号按窗高取比例；窗口小时（如 1280×720）每个字体单位不到 2 个物理像素，汉字的 16 点阵会丢笔画，
     * 这时一律补到 2 个像素。原先最多只放大 1.35 倍，960×540、854×480 缩放 2 时停在 1.3～1.7 像素，
     * 汉字缺笔画认不出来；放不下的由各处自己截断或让位
     */
    private static float tsOf(int h, float frac) {
        float ts = SpacedText.round8(h * frac / 7.0F, 0.5F);
        float crisp = (float) (2.0D / Window.get().getGuiScale());
        return Math.max(ts, crisp);
    }

    /** 墨烟铺满全屏，按高度缩放、每秒往左飘 0.01 屏宽；贴图四边无缝，靠重复铺开 */
    private static void drawSmoke(GuiGraphics g, int w, int h, long now, float alpha) {
        ArchivePageScreen.drawSmoke(g, w, h, now, alpha);
    }

    // ---------- 中间 ----------

    private void drawStage(GuiGraphics g, int w, int h, long now, long t, LichStatePacket st, boolean lich,
                           float eFrame, float eBody, float pt, float lw) {
        float cx = stageCx(w, h);
        float feet = h * 0.80F;
        // 背光
        if (eFrame > 0.004F) {
            int bw = Math.round(w * 0.30F);
            int bh = Math.round(h * 0.70F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, eFrame);
            GlStateSnapshot soft = SOFT_EDGE.enter();
            g.blit(BACKLIGHT, Math.round(cx - bw * 0.5F), Math.round(h * 0.52F - bh * 0.5F), bw, bh, 0.0F, 0.0F,
                    128, 256, 128, 256);
            soft.restore();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
        // 地面线：两端各 20% 渐隐
        GuiShapes.begin(g);
        float gw = w * 0.16F;
        int ground = GuiShapes.argb(FxPalette.KUVA_PALE, 0.25F * eFrame);
        int clear = ground & 0x00FFFFFF;
        float gx0 = cx - gw * 0.5F;
        GuiShapes.hairline(g, gx0, feet, gx0 + gw * 0.2F, feet, lw, clear, ground);
        GuiShapes.hairline(g, gx0 + gw * 0.2F, feet, gx0 + gw * 0.8F, feet, lw, ground);
        GuiShapes.hairline(g, gx0 + gw * 0.8F, feet, gx0 + gw, feet, lw, ground, clear);
        GuiShapes.end();

        // 模型：显形那 400 ms 从暗剪影亮起来；没有玄骸时一直是剪影、不说话
        if (eBody > 0.0F) {
            float dim = lich ? 1.0F - eBody : 1.0F;
            boolean talking = talkPlanned && now >= talkStartClock && now < subtitleEndClock;
            int seed = lich ? st.seed : 0;
            int weapon = lich ? st.weapon : -1;
            LichPuppet.Pose p = pose;
            if (p == null || p.seed() != seed || p.weapon() != weapon || p.talking() != talking
                    || Math.abs(p.dim() - dim) > 1.0E-3F) {
                p = new LichPuppet.Pose(seed, weapon, talking, dim);
                pose = p;
            }
            int heightPx = Math.round(h * 0.58F);
            LichPuppet.renderFull(g, Math.round(cx), Math.round(feet), heightPx, modelYaw(now), pt, p);
        }

        // 漂浮微粒：8 个 1 像素的赤毒点，在模型周围往上飘、淡入淡出
        GuiShapes.begin(g);
        float boxW = w * 0.22F;
        float boxH = h * 0.6F;
        float top = feet - boxH;
        for (int i = 0; i < 8; i++) {
            float life = 2000.0F + 2000.0F * hash(i, 7);
            float phase = hash(i, 3) * life;
            float tt = now + phase;
            int cycle = (int) (tt / life);
            float u = (tt - cycle * life) / life;
            float x = cx + (hash(i, cycle * 2 + 11) - 0.5F) * boxW;
            float y = top + boxH * (0.15F + 0.85F * hash(i, cycle * 2 + 12)) - u * (life / 1000.0F) * 0.03F * h;
            float a = (0.3F + 0.4F * hash(i, cycle + 5)) * Mth.sin(u * Mth.PI) * eFrame;
            if (a > 0.01F) {
                GuiShapes.rect(g, x, y, x + lw, y + lw, GuiShapes.argb(FxPalette.KUVA, a));
            }
        }
        GuiShapes.end();
    }

    /**
     * 模型、背光、字幕的中线。854×480、960×540 这类小窗口左列宽到四成多，模型持武器的一侧会盖住名册行尾的遣散叉，
     * 这时往右让到不压左列，右边不越过分栏线。0.55 / 0.32 是模型连武器向左、向右伸出的宽度占模型高度的比例（1080p 截图量的）
     */
    private float stageCx(int w, int h) {
        float body = Math.round(h * 0.58F);
        float need = dossier.leftEdgeGui() + 0.55F * body + 4.0F;
        float max = w * 0.75F - 0.32F * body;
        return Math.max(w * 0.5F, Math.min(need, max));
    }

    /** 模型此刻朝向：拖动中跟手；松手后 1.5 s 缓回默认朝向；其余时间在默认朝向附近慢摆 */
    private float modelYaw(long now) {
        float idle = DEFAULT_YAW + SWAY_DEG * Mth.sin((float) (now % (long) SWAY_PERIOD_MS) / SWAY_PERIOD_MS * Mth.TWO_PI);
        if (dragging) {
            return yawNow;
        }
        long since = now - returnStartClock;
        if (since >= 0 && since < YAW_RETURN_MS) {
            float k = FxCurve.easeOutCubic(since / (float) YAW_RETURN_MS);
            yawNow = returnFromYaw + (idle - returnFromYaw) * k;
            return yawNow;
        }
        yawNow = idle;
        return idle;
    }

    /** 0~1 的伪随机数，只由两个整数决定（微粒用，免得每帧建随机数对象） */
    private static float hash(int a, int b) {
        int x = a * 0x9E3779B1 + b * 0x85EBCA77;
        x ^= x >>> 15;
        x *= 0x2C1B3C6D;
        x ^= x >>> 12;
        x *= 0x297A2D39;
        x ^= x >>> 15;
        return (x >>> 8) / 16777216.0F;
    }

    // ---------- 左栏用的悬停提示和数的写法（{@link ArchiveDossier} 调） ----------

    /** 能力图标的悬停：说明一句，再写这只的档位和具体数 */
    static List<Component> abilityTooltip(int skill, @Nullable LichArchivePacket.Stats stats, boolean varied) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(ABILITY_KEYS[skill]));
        if (stats == null) {
            return lines;
        }
        int tier = LichTraits.unpackTier(stats.skills(), skill);
        String detail = switch (skill) {
            case LichTraits.ADAPT -> I18n.format("kuvalich.archive.skill.adaptive", stats.adaptPct(), stats.adaptStacks(),
                    num(LichTraits.ADAPT_DECAY_TICKS[tier] / 20.0D));
            case LichTraits.FURY -> I18n.format("kuvalich.archive.skill.fury", pct1(stats.furyPermille()));
            case LichTraits.REGEN -> I18n.format("kuvalich.archive.skill.regen", num(LichTraits.REGEN_SCALE[tier]));
            case LichTraits.QUAKE -> I18n.format("kuvalich.archive.skill.quake", num(LichTraits.QUAKE_RADIUS[tier]),
                    num(LichTraits.QUAKE_KNOCK[tier]));
            default -> I18n.format("kuvalich.archive.skill.lifesteal",
                    (int) Math.round(LichTraits.LIFESTEAL_RATIO[tier] * 100.0D));
        };
        lines.add(Component.literal(varied
                ? I18n.format("kuvalich.archive.skill.line", I18n.format("kuvalich.archive.tier." + tier), detail)
                : detail));
        if (varied && tier == LichTraits.SIGNATURE) {
            if (skill == LichTraits.FURY) {
                lines.add(Component.translatable("kuvalich.archive.skill.fury.signature"));
            } else if (skill == LichTraits.LIFESTEAL) {
                lines.add(Component.translatable("kuvalich.archive.skill.lifesteal.signature"));
            }
        }
        return lines;
    }

    /** 等级徽章的悬停：等级怎么涨，下一级生命、护甲和你受到的伤害变成多少 */
    static List<Component> rankTooltip(int rank, @Nullable LichArchivePacket.Data data) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("kuvalich.archive.rank.tooltip", rank));
        if (data == null) {
            return lines;
        }
        LichArchivePacket.Stats st = data.stats();
        double step = st.rankStepPct() / 100.0D;
        if (st.health() > 0 && step > 0.0D) {
            if (rank >= LichTraits.RANK_SCALE_CAP) {
                lines.add(Component.translatable("kuvalich.archive.rank.capped", LichTraits.RANK_SCALE_CAP));
            } else {
                double k = LichTraits.rankScale(rank + 1, step) / LichTraits.rankScale(rank, step);
                lines.add(Component.translatable("kuvalich.archive.rank.next.health", st.health(),
                        (int) Math.round(st.health() * k)));
            }
        }
        if (st.takenStepPct() > 0) {
            lines.add(Component.translatable("kuvalich.archive.rank.next.taken", data.takenPct(),
                    data.takenPct() + st.takenStepPct()));
        }
        return lines;
    }

    /** ×10 存的数写成一位小数，整数不带小数（127 → 12.7，80 → 8） */
    static String tenths(int v) {
        return v % 10 == 0 ? Integer.toString(v / 10) : String.format(Locale.ROOT, "%.1f", v / 10.0F);
    }

    /** 倍率、半径这类小数：最多两位，去掉末尾的 0（1.5、2.2、0.8） */
    private static String num(double v) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    /** 千分比写成百分比，整数不带小数（75 → 7.5，100 → 10） */
    static String pct1(int permille) {
        return permille % 10 == 0 ? Integer.toString(permille / 10)
                : String.format(Locale.ROOT, "%.1f", permille / 10.0F);
    }

    /** 1.20.1 {@code ResourceLocation.tryParse}；1.12.2 的构造不校验字符，不会失败 */
    @Nullable
    private static ResourceLocation tryParse(String id) {
        try {
            return new ResourceLocation(id);
        } catch (RuntimeException e) {
            return null;
        }
    }

    static String biomeName(String id) {
        ResourceLocation rl = tryParse(id);
        if (rl == null) {
            return id;
        }
        String key = "biome." + rl.getResourceDomain() + "." + rl.getResourcePath();
        return I18n.hasKey(key) ? I18n.format(key) : rl.getResourcePath();
    }

    static String dimName(String id) {
        ResourceLocation rl = tryParse(id);
        if (rl == null) {
            return id;
        }
        String key = "kuvalich.dim." + rl.getResourceDomain() + "." + rl.getResourcePath();
        return I18n.hasKey(key) ? I18n.format(key) : rl.getResourcePath();
    }

    // ---------- 右栏 ----------

    private void drawRight(GuiGraphics g, Font f, int mx, int my, float x0, float x1, int w, int h, long now,
                           LichStatePacket st, @Nullable LichArchivePacket.Data data, float a, float lw) {
        float span = x1 - x0;
        // 密语三角最低那枚的下尖，再加互换时弧线往下偏的四分之一个边长（边长同下面 size 的算法）
        float murmurSize = small() ? Math.min(w * 0.035F * 1.4F, span * 0.2F) : w * 0.035F;
        murmurBottom = h * 0.753F + murmurSize * 0.75F;
        if (a <= 0.01F) {
            return;
        }
        // 原排版里右栏宽 0.155W，三列中心在 0.800 / 0.850 / 0.900W，折成栏内比例，小窗口时照样排
        float[] col = {x0 + span * 0.161F, x0 + span * 0.484F, x0 + span * 0.806F};
        float tsS = tsOf(h, 0.016F);
        float sigil = w * 0.026F;
        boolean small = small();
        if (small) {
            sigil = Math.min(sigil * 1.6F, span * 0.18F);
        }

        // 当前安魂卡
        textFit(g, f, I18n.format("kuvalich.archive.cards"), x0, h * 0.085F, tsS, FxPalette.ASH, a, span);
        float cardY = Math.max(h * 0.140F, h * 0.085F + 9.0F * tsS + sigil * 0.5F + Math.max(2.0F, sigil * 0.3F));
        if (data == null) {
            textFit(g, f, unknown(), x0, cardY - 3.5F * tsS, tsS, FxPalette.ASH, a, span);
        } else if (allEmpty(data.cards())) {
            textFit(g, f, I18n.format("kuvalich.archive.cards.none"), x0, cardY - 3.5F * tsS, tsS, FxPalette.TEXT_MID,
                    0.7F * a, span);
        } else {
            drawCards(g, mx, my, col, cardY, w, h, data.cards(), sigil, a, lw);
        }

        // 处决记录：第一行从标题底下排起，符号放大（小窗口）时跟着往下让，不压标题
        float attemptsY = h * 0.215F;
        textFit(g, f, I18n.format("kuvalich.archive.attempts"), x0, attemptsY, tsS, FxPalette.ASH, a, span);
        float rowY0 = attemptsY + 9.0F * tsS + sigil * 0.5F + Math.max(2.0F, sigil * 0.3F);
        if (data == null) {
            textFit(g, f, unknown(), x0, rowY0 - 3.5F * tsS, tsS, FxPalette.ASH, a, span);
        } else if (data.attempts().length == 0) {
            textFit(g, f, I18n.format("kuvalich.archive.attempts.none"), x0, rowY0 - 3.5F * tsS, tsS,
                    FxPalette.TEXT_MID, 0.7F * a, span);
        } else {
            drawAttempts(g, f, mx, my, x0, x1, col, h, rowY0, data.attempts(), sigil, a, tsS, lw);
        }

        // 已揭示的密语
        float my0 = h * 0.642F;
        textFit(g, f, I18n.format("kuvalich.archive.murmurs"), x0, my0, tsS, FxPalette.ASH, a, span);
        GuiShapes.begin(g);
        float hlY = my0 + 9.0F * tsS + 1.0F;
        GuiShapes.hairline(g, x0, hlY, x0 + Math.min(span, w * 0.15F), hlY, lw,
                GuiShapes.argb(FxPalette.KUVA_PALE, 0.35F * a), 0);
        GuiShapes.end();
        if (inRect(mx, my, x0, my0, x0 + span, hlY + 2.0F)) {
            hover(Component.translatable("kuvalich.archive.murmur.order"));
        }
        int[] riddles = data != null ? data.riddles() : null;
        float stageProgress = 0.0F;
        int progress = 0;
        int threshold = 0;
        if (data != null) {
            progress = data.progress();
            threshold = data.threshold();
            stageProgress = threshold < 0 ? 1.0F : threshold == 0 ? 0.0F : Mth.clamp(progress / (float) threshold, 0.0F, 1.0F);
        }
        float size = w * 0.035F;
        if (small) {
            size = Math.min(size * 1.4F, span * 0.2F);
        }
        float tx0 = x0 + span * 0.161F;
        float tx1 = x0 + span * 0.477F;
        float tx2 = x0 + span * 0.790F;
        triangles.update(riddles, now);
        int hovered = triangles.render(g, tx0, h * 0.753F, tx1, h * 0.709F, tx2, h * 0.752F, size, stageProgress, now,
                a, lw, mx, my);
        if (hovered >= 0 && data != null && riddles != null && riddles[hovered] < 0) {
            hover(Component.translatable("kuvalich.archive.murmur.unknown", progress,
                    threshold < 0 ? progress : threshold));
        }
    }

    private static boolean allEmpty(LichArchivePacket.Card[] cards) {
        for (LichArchivePacket.Card c : cards) {
            if (c != null && c.id() >= 0) {
                return false;
            }
        }
        return true;
    }

    private void drawCards(GuiGraphics g, int mx, int my, float[] col, float cy, int w, int h,
                           LichArchivePacket.Card[] cards, float sigil, float a, float lw) {
        float fw = Math.max(w * 0.034F, RequiemSigils.width(sigil) + 3.0F);
        float fh = Math.max(h * 0.060F, sigil + 3.0F);
        float dotY = cy + h * 0.040F;
        float dotStep = h * 0.016F;
        float dot = Math.max(lw * 1.5F, 1.0F);
        for (int i = 0; i < 3; i++) {
            LichArchivePacket.Card c = i < cards.length ? cards[i] : LichArchivePacket.Card.EMPTY;
            float x = col[i];
            float l = x - fw * 0.5F;
            float r = x + fw * 0.5F;
            float t = cy - fh * 0.5F;
            float b = cy + fh * 0.5F;
            GuiShapes.begin(g);
            if (c == null || c.id() < 0) {
                dashedRect(g, l, t, r, b, lw, GuiShapes.argb(FxPalette.KUVA_PALE, 0.25F * a));
                GuiShapes.end();
                continue;
            }
            GuiShapes.rect(g, l, t, r, b, GuiShapes.argb(FxPalette.INK, 0.85F * a));
            frameRect(g, l, t, r, b, lw, GuiShapes.argb(FxPalette.KUVA_PALE, 0.5F * a));
            int max = Math.min(3, Math.max(0, c.maxDamage()));
            int left = Math.max(0, Math.min(max, c.maxDamage() - c.damage()));
            for (int k = 0; k < max; k++) {
                float dx = x + (k - (max - 1) * 0.5F) * dotStep;
                if (k < left) {
                    GuiShapes.rect(g, dx - dot - lw, dotY - dot - lw, dx + dot + lw, dotY + dot + lw,
                            GuiShapes.argb(FxPalette.KUVA_DEEP, 0.8F * a));
                    GuiShapes.rect(g, dx - dot, dotY - dot, dx + dot, dotY + dot, GuiShapes.argb(FxPalette.KUVA, 0.95F * a));
                } else {
                    GuiShapes.rect(g, dx - dot, dotY - dot, dx + dot, dotY + dot, GuiShapes.argb(FxPalette.ASH, 0.3F * a));
                }
            }
            GuiShapes.end();
            RequiemSigils.drawCard(g, c.id(), x, cy, sigil, a);
            if (inRect(mx, my, l, t, r, dotY + dot + 2.0F)) {
                hover(Component.translatable("kuvalich.archive.cards.uses", left));
            }
        }
    }

    private void drawAttempts(GuiGraphics g, Font f, int mx, int my, float x0, float x1, float[] col, int h,
                              float y0, int[] attempts, float sigil, float a, float tsS, float lw) {
        int rows = Math.min(RequiemCard.MAX_ATTEMPTS, attempts.length);
        float rowH = h * 0.067F;
        float span = x1 - x0;
        float markX = x0 + span * 0.968F;
        // 行号右对齐在第一列符号左边，留一点空
        float numX = col[0] - RequiemSigils.width(sigil) * 0.5F - Math.max(2.0F, sigil * 0.2F);
        for (int i = 0; i < rows; i++) {
            int packed = attempts[i];
            float cy = y0 + i * rowH;
            text(g, f, Integer.toString(i + 1), numX, cy - 3.5F * tsS, tsS, FxPalette.ASH, 0.7F * a, 0.0F, 1);
            if (i > 0) {
                GuiShapes.begin(g);
                GuiShapes.hairline(g, x0, cy - rowH * 0.5F, x1, cy - rowH * 0.5F, lw,
                        GuiShapes.argb(FxPalette.KUVA_PALE, 0.12F * a));
                GuiShapes.end();
            }
            for (int pos = 0; pos < 3; pos++) {
                int id = RequiemCard.attemptCardId(packed, pos);
                int result = RequiemCard.attemptResult(packed, pos);
                float x = col[pos];
                boolean noCard = id == RequiemCard.ATTEMPT_NO_CARD;
                if (noCard && result == RequiemCard.ATTEMPT_WRONG) {
                    // 这一位没放卡、按错判：空圈 + 斜杠，和处决 HUD 上的空格一个画法
                    float r = RequiemSigils.width(sigil) * 0.42F;
                    GuiShapes.begin(g);
                    GuiShapes.ring(g, x, cy, r, lw * 1.5F, GuiShapes.argb(FxPalette.KUVA, 0.9F * a), 1.0F);
                    RequiemSigils.slash(g, x, cy, r * 2.0F, lw * 1.5F, GuiShapes.argb(FxPalette.KUVA, a));
                    GuiShapes.end();
                } else {
                    switch (result) {
                        case RequiemCard.ATTEMPT_RIGHT -> RequiemSigils.drawLayers(g, id, x, cy, sigil, 0, 0,
                                GuiShapes.argb(0xFFFFFF, 0.4F * a), GuiShapes.argb(FxPalette.KUVA_PALE, a));
                        case RequiemCard.ATTEMPT_WRONG -> {
                            // 暗红底 + 赤毒色线：线和底同色时整块糊成一片红，看不出是哪个符号
                            RequiemSigils.drawLayers(g, id, x, cy, sigil, GuiShapes.argb(FxPalette.KUVA_DEEP, 0.95F * a), 0, 0,
                                    GuiShapes.argb(FxPalette.KUVA, 0.9F * a));
                            // 斜杠：左下 → 右上，长 = 符号对角线的 0.8 倍
                            float hx = RequiemSigils.width(sigil) * 0.4F;
                            float hy = sigil * 0.4F;
                            GuiShapes.begin(g);
                            GuiShapes.hairline(g, x - hx, cy + hy, x + hx, cy - hy, lw * 1.5F, GuiShapes.argb(FxPalette.KUVA, a));
                            GuiShapes.end();
                        }
                        default -> RequiemSigils.drawLayers(g, id, x, cy, sigil, 0, 0, 0,
                                GuiShapes.argb(FxPalette.ASH, 0.5F * a));
                    }
                }
                float hw = RequiemSigils.width(sigil) * 0.5F;
                if (inRect(mx, my, x - hw, cy - sigil * 0.5F, x + hw, cy + sigil * 0.5F)) {
                    String key = result == RequiemCard.ATTEMPT_RIGHT ? "kuvalich.archive.attempt.correct"
                            : result == RequiemCard.ATTEMPT_WRONG && noCard ? "kuvalich.archive.attempt.empty"
                            : result == RequiemCard.ATTEMPT_WRONG ? "kuvalich.archive.attempt.wrong"
                            : "kuvalich.archive.attempt.untried";
                    hover(Component.translatable(key, pos + 1));
                }
            }
            boolean mercy = RequiemCard.attemptIsMercy(packed);
            float mh = Math.max(2.0F, sigil * 0.22F);
            GuiShapes.begin(g);
            if (mercy) {
                GuiShapes.diamondFill(g, markX, cy, mh * 0.7F, mh, GuiShapes.argb(FxPalette.KUVA_PALE, 0.85F * a));
            } else {
                GuiShapes.diamondOutline(g, markX, cy, mh * 0.7F, mh, lw, GuiShapes.argb(FxPalette.KUVA_PALE, 0.85F * a));
            }
            GuiShapes.end();
            if (inRect(mx, my, markX - mh - 1.0F, cy - mh - 1.0F, markX + mh + 1.0F, cy + mh + 1.0F)) {
                hover(Component.translatable(mercy ? "kuvalich.archive.attempts.mercy" : "kuvalich.archive.attempts.direct"));
            }
        }
    }

    private static void frameRect(GuiGraphics g, float l, float t, float r, float b, float lw, int argb) {
        GuiShapes.hairline(g, l, t, r, t, lw, argb);
        GuiShapes.hairline(g, l, b, r, b, lw, argb);
        GuiShapes.hairline(g, l, t, l, b, lw, argb);
        GuiShapes.hairline(g, r, t, r, b, lw, argb);
    }

    /** 虚线框（空卡槽）：每段 2、间隔 2 */
    private static void dashedRect(GuiGraphics g, float l, float t, float r, float b, float lw, int argb) {
        dashed(g, l, t, r, t, lw, argb);
        dashed(g, l, b, r, b, lw, argb);
        dashed(g, l, t, l, b, lw, argb);
        dashed(g, r, t, r, b, lw, argb);
    }

    private static void dashed(GuiGraphics g, float x0, float y0, float x1, float y1, float lw, int argb) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len <= 0.0F) {
            return;
        }
        float ux = dx / len;
        float uy = dy / len;
        for (float s = 0.0F; s < len; s += 4.0F) {
            float e = Math.min(len, s + 2.0F);
            GuiShapes.hairline(g, x0 + ux * s, y0 + uy * s, x0 + ux * e, y0 + uy * e, lw, argb);
        }
    }

    // ---------- 关闭提示 ----------

    /**
     * 右下角的关闭提示，右栏左边同一行写待领取的件数（有才写）；
     * 状态行、上一只的结局都在左栏名字那一块里（{@link ArchiveDossier}）
     */
    private void drawStatus(GuiGraphics g, Font f, int mx, int my, float x0, int h,
                            @Nullable LichArchivePacket.Data data, float a) {
        if (a <= 0.01F) {
            return;
        }
        float tsS = tsOf(h, 0.016F);
        float y = closeHintTop(h);
        String close = I18n.format("kuvalich.archive.close", KuvaKeyMappings.ARCHIVE.getDisplayName());
        float closeR = width * 0.930F;
        float closeW = text(g, f, close, closeR, y, tsS, FxPalette.ASH, a, 0.0F, 1);
        if (data == null || data.inboxCount() <= 0) {
            return;
        }
        // 截断会把件数截掉。原位放不下就贴着关闭提示往左让，左栏右边线挡住了再退成只写件数
        String full = I18n.format("kuvalich.archive.inbox", data.inboxCount());
        float gapS = 8.0F * tsS;
        float right = closeR - closeW - gapS;
        float fullW = f.width(full) * tsS;
        String s = full;
        float x = x0;
        if (x0 + fullW > right) {
            float leftLimit = dossier.leftEdgeGui() + gapS;
            if (right - fullW >= leftLimit) {
                x = right - fullW;
            } else {
                s = String.valueOf(data.inboxCount());
                x = Math.min(x0, right - f.width(s) * tsS);
                if (x < leftLimit) {
                    return;
                }
            }
        }
        float sw = text(g, f, s, x, y, tsS, FxPalette.ACCENT, a, 0.0F, -1);
        if (inRect(mx, my, x, y, x + sw, y + 9.0F * tsS)) {
            hoverLines = Compat.listOf(Component.literal(full),
                    Component.translatable("kuvalich.archive.inbox.tooltip").withStyle(TextFormatting.GRAY));
        }
    }

    /** 关闭提示的字顶（界面坐标） */
    private static float closeHintTop(int h) {
        return h * 0.955F - 3.5F * tsOf(h, 0.016F);
    }

    /** 左栏、右栏最下面那张卡记下的悬停搬过来（物品优先，后画的盖先画的） */
    private void takeHover() {
        if (!dossier.hoverStack.isEmpty()) {
            hoverStack = dossier.hoverStack;
            hoverSlim = dossier.hoverSlim;
            hoverLines = null;
        } else if (dossier.hoverLines != null) {
            hoverLines = dossier.hoverLines;
            hoverStack = ItemStack.EMPTY;
            hoverSlim = false;
        }
    }

    static String statusLine(LichStatePacket st) {
        String s = switch (st.state) {
            case STALKING, DEPARTING -> I18n.format("kuvalich.archive.status.stalking",
                    I18n.format(RageTier.values()[Mth.clamp(st.tier, 0, RageTier.values().length - 1)].langKey()));
            case COOLDOWN -> I18n.format("kuvalich.archive.status.cooldown", Math.max(1, (st.cooldownSec + 59) / 60));
            case INCOMING -> switch (st.waitReason) {
                case DIMENSION -> I18n.format("kuvalich.archive.status.wait.dimension");
                case PEACEFUL -> I18n.format("kuvalich.archive.status.wait.peaceful");
                case CREATIVE -> I18n.format("kuvalich.archive.status.wait.creative");
                case BUSY, GRACE -> I18n.format("kuvalich.archive.status.wait.busy");
                default -> I18n.format("kuvalich.archive.status.incoming");
            };
            case ARRIVING, PRESENT -> I18n.format("kuvalich.archive.status.present");
            case DOWNED -> I18n.format("kuvalich.archive.status.downed");
            default -> I18n.format("kuvalich.archive.status.unborn");
        };
        if (st.paused) {
            s = s + " · " + I18n.format("kuvalich.archive.status.paused");
        }
        return s;
    }

    // ---------- 字幕 ----------

    private void drawSubtitle(GuiGraphics g, Font f, int w, int h, long now, LichStatePacket st) {
        if (!talkPlanned || now < subtitleStartClock || now >= subtitleEndClock + SUBTITLE_FADE_MS) {
            if (talkPlanned && now >= subtitleEndClock + SUBTITLE_FADE_MS) {
                talkPlanned = false;
            }
            return;
        }
        float ts = tsOf(h, 0.018F);
        if (subtitleLines == null) {
            // 最宽 0.4 屏宽，也不碰到左栏的右边线和中右分栏线（中线两边对称，各留 8 字像素）
            float gs = (float) Window.get().getGuiScale();
            float cx = stageCx(w, h);
            float room = 2.0F * Math.min(cx - dossier.leftEdgeGui(), w * 0.75F - cx) - 16.0F * dossier.u / gs;
            int maxW = Math.max(40, Math.round(Math.min(w * 0.40F, room) / ts));
            List<FormattedCharSequence> lines = CommText.wrap(f, pendingRaw, maxW, st.name);
            // 小窗口一行只放得下八九个字，两行会把一句话截掉后半
            subtitleLines = lines.size() > 3 ? new ArrayList<>(lines.subList(0, 3)) : lines;
            subtitleWidth = 0;
            for (FormattedCharSequence l : subtitleLines) {
                subtitleWidth = Math.max(subtitleWidth, f.width(l));
            }
        }
        if (!voiceStarted) {
            voiceStarted = true;
            voice = LichVoice.speak(talkSeed, pendingPlain, subtitleStartClock, null, true,
                    EffectsDisplayConfig.lichMutter());
        }
        float alpha = now < subtitleEndClock ? 1.0F
                : 1.0F - FxCurve.clamp01((now - subtitleEndClock) / (float) SUBTITLE_FADE_MS);
        float progress = CommText.progressFor(now - subtitleStartClock, wipeMs);
        float lineH = 10.0F;
        float blockW = subtitleWidth * ts;
        float cx = stageCx(w, h);
        float x = cx - blockW * 0.5F;
        float y = h * 0.835F - subtitleLines.size() * lineH * ts * 0.5F;
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(x, y, 0.0F);
        ps.scale(ts, ts, 1.0F);
        CommText.drawWipe(g, f, subtitleLines, 0, 0, Math.round(lineH), GuiShapes.argb(CommText.SUBTITLE_RGB, alpha),
                progress);
        ps.popPose();
        // 字幕上方的全大写名牌，和字幕同一条中线居中；小窗口字号补大后名牌比 0.022 屏高还高，按字高往上让
        float tsS = tsOf(h, 0.016F);
        text(g, f, upper(st.name), cx, y - Math.max(h * 0.022F, 9.5F * tsS), tsS, FxPalette.KUVA, alpha, 1.0F, 0);
    }

    // ==================== 小工具 ====================

    /**
     * 画一行字（{@code align}：-1 左对齐、0 居中、1 右对齐，相对 x），透明度太低时不画
     * （原版字体把 α 低于 4 的颜色当成不透明）
     */
    private float text(GuiGraphics g, Font f, String s, float x, float y, float scale, int rgb, float alpha,
                       float spacing, int align) {
        if (alpha * 255.0F < 5.0F || s.isEmpty()) {
            return 0.0F;
        }
        float tw = (spacing == 0.0F ? f.width(s) : SpacedText.width(f, s, spacing)) * scale;
        float left = align < 0 ? x : align == 0 ? x - tw * 0.5F : x - tw;
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(left, y, 0.0F);
        ps.scale(scale, scale, 1.0F);
        SpacedText.draw(g, f, s, 0.0F, 0.0F, spacing, GuiShapes.argb(rgb, alpha), false);
        ps.popPose();
        return tw;
    }

    /** 右栏的标题和空状态只有一行，小窗口字号补到 2 像素后英文会伸出分栏，放不下就只把这一行缩到刚好放下 */
    private float textFit(GuiGraphics g, Font f, String s, float x, float y, float scale, int rgb, float alpha,
                          float maxW) {
        float tw = f.width(s) * scale;
        return text(g, f, s, x, y, tw > maxW ? scale * maxW / tw : scale, rgb, alpha, 0.0F, -1);
    }

    private void hover(Component line) {
        hoverLines = Compat.listOf(line);
    }

    private static boolean inRect(double mx, double my, float l, float t, float r, float b) {
        return mx >= l && mx <= r && my >= t && my <= b;
    }

    static String unknown() {
        return I18n.format("kuvalich.archive.unknown");
    }

    static String upper(String s) {
        return s == null ? "" : s.toUpperCase(Locale.ROOT);
    }

    // ==================== 已揭示的密语（三角） ====================

    /**
     * 右栏下方的三枚：已揭示的画这张卡的符号（线描，不填色、不发光），未揭示的画赤毒菱晶。
     * 菱晶和解密 HUD、灭骸之扉是同一个画法（{@link MurmurTriangle#drawCrystal}）：正在解的那一枚外圈从上顶点
     * 顺时针点亮、液面同一比例，表示这一阶段的密语进度，后面还没轮到的是空的
     *
     * <p>位置和打开时的淡入跟着档案的版面走，所以换位、悬停在这里自己算，没有直接用 {@link MurmurTriangle} 的固定三角。</p>
     *
     * <p>每 3 秒（对齐 3 秒的整网格）随机挑两枚互换位置，五次里大约跳过一次；走 970 ms，前 730 ms 缓入缓出走完 95%，
     * 剩下的慢慢停住，两枚走弧线擦肩而过，一个往上、一个往下偏。某一格刚揭示时菱晶 300 ms 淡出、符号 750 ms 淡入。
     * 打开档案的那个不完整的周期不换，免得一打开就看到半截动作。</p>
     */
    private static final class ArchiveTriangles {

        private static final int CYCLE_MS = 3000;
        private static final int MOVE_MS = 970;
        private static final int EASE_MS = 730;
        private static final int REVEAL_OUT_MS = 300;
        private static final int REVEAL_IN_MS = 750;

        private final int[] riddles = {-1, -1, -1};
        private final long[] revealAt = {Long.MIN_VALUE / 4, Long.MIN_VALUE / 4, Long.MIN_VALUE / 4};
        private boolean primed;
        /** 第 i 枚现在在哪个位置（0 左 / 1 中 / 2 右） */
        private final int[] posOf = {0, 1, 2};
        private long cycle = Long.MIN_VALUE;
        private int swapA = -1;
        private int swapB = -1;
        private long swapStart;
        private final float[] bx = new float[3];
        private final float[] by = new float[3];

        void update(@Nullable int[] r, long now) {
            for (int i = 0; i < 3; i++) {
                int v = r == null || i >= r.length ? -1 : r[i];
                if (primed && riddles[i] < 0 && v >= 0) {
                    revealAt[i] = now;
                }
                riddles[i] = v;
            }
            if (r != null) {
                primed = true;
            }
            long c = Math.floorDiv(now, CYCLE_MS);
            if (c == cycle) {
                return;
            }
            boolean first = cycle == Long.MIN_VALUE;
            if (swapA >= 0) {
                int t = posOf[swapA];
                posOf[swapA] = posOf[swapB];
                posOf[swapB] = t;
            }
            swapA = -1;
            swapB = -1;
            cycle = c;
            if (first || hash((int) c, 91) < 0.2F) {
                return;
            }
            int pair = Math.min(2, (int) (hash((int) c, 92) * 3.0F));
            swapA = pair == 2 ? 0 : pair;
            swapB = pair == 0 ? 1 : 2;
            swapStart = c * CYCLE_MS;
        }

        /** @return 鼠标悬停的那一枚（第几条密语），没有为 -1 */
        int render(GuiGraphics g, float x0, float y0, float x1, float y1, float x2, float y2, float size,
                   float stageProgress, long now, float alpha, float lw, int mx, int my) {
            bx[0] = x0;
            by[0] = y0;
            bx[1] = x1;
            by[1] = y1;
            bx[2] = x2;
            by[2] = y2;
            int hovered = -1;
            int active = firstUnrevealed();
            for (int i = 0; i < 3; i++) {
                float x = bx[posOf[i]];
                float y = by[posOf[i]];
                if (i == swapA || i == swapB) {
                    int other = i == swapA ? swapB : swapA;
                    long t = now - swapStart;
                    float k = t >= MOVE_MS ? 1.0F : t <= 0 ? 0.0F : t < EASE_MS
                            ? 0.95F * easeInOutSine(t / (float) EASE_MS)
                            : 0.95F + 0.05F * FxCurve.easeOutCubic((t - EASE_MS) / (float) (MOVE_MS - EASE_MS));
                    float tx = bx[posOf[other]];
                    float ty = by[posOf[other]];
                    float bend = Mth.sin(k * Mth.PI) * size * 0.25F * (i == swapA ? -1.0F : 1.0F);
                    x = x + (tx - x) * k;
                    y = y + (ty - y) * k + bend;
                }
                drawOne(g, i, x, y, size, i == active ? stageProgress : 0.0F, now, alpha, lw);
                if (inRect(mx, my, x - size * 0.5F, y - size * 0.5F, x + size * 0.5F, y + size * 0.5F)) {
                    hovered = i;
                }
            }
            return hovered;
        }

        private void drawOne(GuiGraphics g, int i, float x, float y, float size, float p, long now, float alpha,
                             float lw) {
            int id = riddles[i];
            long since = now - revealAt[i];
            if (id < 0 || since < REVEAL_OUT_MS) {
                // 刚揭示的那一枚淡出时是满的（它这一阶段刚走完）
                float a = id < 0 ? alpha : alpha * (1.0F - since / (float) REVEAL_OUT_MS);
                if (a > 0.004F) {
                    MurmurTriangle.drawCrystal(g, x, y, size * 0.5F, id < 0 ? p : 1.0F, a, 0.0F, lw, now);
                }
                return;
            }
            float a = alpha * MurmurTriangle.easeInOutSine((since - REVEAL_OUT_MS) / (float) REVEAL_IN_MS);
            if (a > 0.004F) {
                RequiemSigils.draw(g, id, x, y, size, GuiShapes.argb(FxPalette.KUVA_PALE, a), 0);
            }
        }

        private int firstUnrevealed() {
            for (int i = 0; i < 3; i++) {
                if (riddles[i] < 0) {
                    return i;
                }
            }
            return -1;
        }

        private static float easeInOutSine(float t) {
            return MurmurTriangle.easeInOutSine(t);
        }
    }

    /**
     * 档案开着时整个 HUD 不画：底板只压暗到 85%，聊天栏的字、热栏会从底下透出来，正好叠在左栏和状态行上。
     * HUD 在界面之前画、中间清过深度，靠 z 挡不住，只能不画。安魂系列的方块界面（{@link ArchivePageScreen}）同理
     */
    @EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
    public static final class HideHud {
        private HideHud() {
        }

        @SubscribeEvent(order = 1)
        public static void onOverlay(RenderGuiLayerEvent.Pre event) {
            if (Minecraft.getMinecraft().currentScreen instanceof LichArchiveScreen
                    || Minecraft.getMinecraft().currentScreen instanceof ArchivePageScreen<?>) {
                event.setCanceled(true);
            }
        }
    }
}
