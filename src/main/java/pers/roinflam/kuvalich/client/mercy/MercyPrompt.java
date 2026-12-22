package pers.roinflam.kuvalich.client.mercy;

import pers.roinflam.kuvalich.mc112.gui.Ui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.text.TextFormatting;
import pers.roinflam.kuvalich.mc112.gui.Window;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.render.BufferBuilder;
import pers.roinflam.kuvalich.mc112.render.BufferUploader;
import pers.roinflam.kuvalich.mc112.render.GlPreset;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.render.Mode;
import pers.roinflam.kuvalich.mc112.render.Tesselator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import pers.roinflam.kuvalich.mc112.render.Camera;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.Keys;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.mc112.math.Vector4f;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.base.entity.AbstractKuva;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.EventStage;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientTickEvent;
import pers.roinflam.kuvalich.bus.event.client.InputEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderLevelStageEvent;
import pers.roinflam.kuvalich.client.KuvaKeyMappings;
import pers.roinflam.kuvalich.client.fx.FxCurve;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.gui.requiem.GuiShapes;
import pers.roinflam.kuvalich.client.larvling.LarvlingTag;
import pers.roinflam.kuvalich.client.lich.LichNameplates;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.mc112.math.Vec3s;
import pers.roinflam.kuvalich.mercy.MercyRules;
import pers.roinflam.kuvalich.mercy.MercyState;
import pers.roinflam.kuvalich.network.packet.MercyRequestPacket;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import pers.roinflam.kuvalich.platform.ClientPlatform;
import pers.roinflam.kuvalich.platform.KuvaNet;
import pers.roinflam.kuvalich.platform.Services;
import static pers.roinflam.kuvalich.mc112.entity.Entities.isRemoved;

/**
 * 倒地的玄骸 / 奴仆身上的提示，和处决键
 *
 * <p><b>世界里的标记</b>（所有人都看得到）：目标头顶一枚赤毒晶体下挂三滴，一道细光束往下连到锚点（玄骸胸口、奴仆头），
 * 锚点上一圈倒计时弧（从 12 点顺时针，剩下的亮、过去的暗，最后 10 秒剩下那段按 2 Hz 呼吸，颜色见 {@link RingStyle}）。
 * 锚点取渲染器这一帧记下的姿势位置（{@link #noteAnchor}），跪下、趴倒、整个人挪开时圈和小牌都跟着走。本地玩家能处决它时标记是猩红，
 * 别人的猎物是灰的；隔着墙再淡淡画一遍标记。投影到屏幕上太小（不到 0.046H）就放大，远处也认得出。没有资格人的奴仆
 * 只画灰色标记，没有光束和圆环。都是加法混合的面片（关掉「加法发光」时改普通透明混合）。</p>
 *
 * <p><b>屏幕上的小牌</b>：挂在锚点圆环的右边。本地玩家是资格人、站得够近（不超过同步下来的可处决距离）、
 * 视线和身体夹角不超过 45°（或者准星正指着它）时，画骨白底的「[键] 安魂 怜悯之击」（奴仆「密语」、幼体「诞生」）；
 * 别人的猎物在 8 格内看着它时画暗灰底的「某某 的猎物」。同时有好几只倒地时只给夹角最小的一只画，处决键也只对它发请求。
 * 字和线都按物理像素画，GUI 缩放大的时候不糊、不变粗。</p>
 *
 * <p><b>幼体例外</b>：倒地的幼体不画世界里的标记和这块小牌，改由 {@link LarvlingTag} 在屏幕上画一条引线标注
 * （武器、等级、元素、倒计时，处决提示并在标注里）。选目标、处决键照旧走这里，标注用 {@link #promptAlpha} 跟着小牌的淡入淡出。</p>
 *
 * <p><b>处决键</b>：小牌显示着时按一下发一个 {@link MercyRequestPacket}，客户端每秒最多 4 个（按住不放的自动连发也算在内）；
 * 小牌没显示时按了什么都不做。能不能捅以服务端校验为准。</p>
 *
 * <p><b>和同键的别的按键</b>：处决键只在小牌亮着（或自己正在处决）时激活（{@link #mercyKeyActive}），平时按 X 落不到这里。
 * 激活时这一下会同时落到同键的别的映射上，所以在 Forge 的按键事件里（各映射刚分完点击，谁都还没读）当场把同键、同修饰键的
 * 别的映射这一下的点击和按下状态清掉；按住不放时一直清到松开为止。同样监听按键事件、自己直接响应的模组拦不住。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class MercyPrompt {

    /** 覆盖层 id */
    public static final ResourceLocation OVERLAY_ID = KuvaIds.of(Reference.MOD_ID, "mercy_prompt");

    /** 渲染器没记到姿势时的锚点高度（占头顶高度的比例）：玄骸胸口、奴仆头 */
    private static final double LICH_ANCHOR = 0.62D;
    private static final double THRALL_ANCHOR = 0.82D;
    /** 标记最下沿在头顶（有名牌时是名牌最上沿）上方多高 */
    private static final double MARKER_GAP = 0.1D;
    /** 有名牌时光束的上端在头顶上方多高 */
    private static final double BEAM_FROM_HEAD = 0.05D;
    /** 本地玩家的猎物 / 别人的猎物：多远以内画世界标记 */
    private static final double DRAW_RANGE_OWN = 32.0D;
    private static final double DRAW_RANGE_OTHER = 16.0D;
    /** 别人的猎物：多远以内、看着它时画小牌 */
    private static final double OTHER_CARD_RANGE = 8.0D;
    /** 视线夹角上限 */
    private static final double MAX_ANGLE_COS = Math.cos(Math.toRadians(45.0D));
    // 贴脸时锚点常落在视线 45° 以外（低头看倒地的身体），近处放宽到 75°
    private static final double CLOSE_RANGE = 1.6D;
    private static final double CLOSE_ANGLE_COS = Math.cos(Math.toRadians(75.0D));
    /** 选中的那只要被别的超过这么多（余弦）才换，免得两只差不多时小牌来回跳 */
    private static final double SWITCH_MARGIN = 0.006D;
    /** 扫倒地实体的半径 */
    private static final double SCAN_RANGE = 40.0D;

    /** 标记的尺寸（格）：整体高约 0.52，晶体 0.12 × 0.32，三滴 0.04 */
    private static final float MARK_TOP = 0.27F;
    private static final float CRYSTAL_H = 0.32F;
    private static final float CRYSTAL_HW = 0.06F;
    private static final float DROP_HALF = 0.02F;
    private static final float[] DROP_X = {-0.06F, 0.0F, 0.06F};
    private static final float[] DROP_FALL = {0.10F, 0.18F, 0.12F};
    private static final float THREAD_HW = 0.005F;
    /** 标记底部（最低那一滴的下沿）相对标记中心 */
    private static final float MARK_BOTTOM = MARK_TOP - CRYSTAL_H - 0.18F - DROP_HALF;
    private static final float MARK_HEIGHT = MARK_TOP - MARK_BOTTOM;
    /** 标记投影到屏幕上的最小高度（屏幕高的比例） */
    private static final float MIN_SCREEN_H = 0.046F;
    private static final float BEAM_HW = 0.006F;
    private static final float RING_R = 0.2F;
    private static final float RING_HW = 0.015F;
    private static final int RING_SEGMENTS = 48;
    /** 旧金那一版圈的颜色（比贴图上的金亮一档，加法混合下才不发暗） */
    private static final int RING_GOLD = 0xE2C26E;
    /** 渲染器记下的锚点超过这么久没更新（这一帧没画本体）就不信，退回按头顶高度估 */
    private static final long ANCHOR_STALE_MS = 250L;
    /** 隔墙那一遍的透明度系数 */
    private static final float XRAY = 0.35F;
    private static final int PASS_NORMAL = 0, PASS_XRAY = 1, PASS_FIRE_BACK = 2, PASS_FIRE = 3;

    /** 小牌：淡入 / 淡出时长 */
    private static final float CARD_IN_MS = 80.0F;
    private static final float CARD_OUT_MS = 100.0F;
    /** 资格人小牌的字色（框色同字色）、别人小牌的底色 */
    private static final int CARD_INK = 0x2A2F33;
    private static final int CARD_OTHER_BG = 0x5E6870;

    /** 每秒最多发几个请求 */
    private static final int SEND_PER_SECOND = 4;

    /** 倒计时圈的颜色：赤毒红（和头顶标记同色）、骨白（和小牌同色）、旧金（和玄骸的金饰同路）；别人的猎物一律灰 */
    public enum RingStyle {
        KUVA, BONE, GOLD
    }

    /** 当前用哪一版（开发命令 {@code /kuvafxc mercyring} 切） */
    public static RingStyle ringStyle = RingStyle.BONE;

    /** 这一 tick 视野里倒地的目标（每 tick 重扫；画的时候只读） */
    private static final List<AbstractKuva> DOWNED = new ArrayList<>();

    /** 倒地实体此刻锚点相对实体原点的世界偏移（格）和记下的时刻，渲染器画本体时记 */
    private static final Int2ObjectOpenHashMap<PoseAnchor> ANCHORS = new Int2ObjectOpenHashMap<>();
    /** 自己的猎物里眼前没有方块挡着的：才亮小牌，圆环也不让火焰、草和别的怪盖住 */
    private static final IntOpenHashSet IN_VIEW = new IntOpenHashSet();
    /** 算锚点用（只在主线程用） */
    private static final double[] AW = new double[3];

    /** 选中的那只（画小牌、处决键对它）；-1 = 没有 */
    private static int selectedId = -1;
    /** 选中的那只本地玩家能不能处决（能 = 资格人小牌；不能 = 「某某 的猎物」） */
    private static boolean selectedOwn;
    /** 处决键收下过的那一下还按着没松开 */
    private static boolean holdClaimed;
    private static boolean pressClaimed;
    /** 正在画（或淡出中）的小牌对应的实体 */
    private static int cardId = -1;
    private static boolean cardOwn;
    private static float cardAlpha;
    private static long cardLastMs;

    // 小牌文字：只在语言、按键、名字变了的时候重算
    private static String cardLangKey = "";
    private static String keyText = "";
    private static String lichText = "";
    private static String thrallText = "";
    private static String larvlingText = "";
    private static String otherText = "";
    private static String otherName = null;
    private static String cachedLang = null;
    private static int cachedKey = Integer.MIN_VALUE;
    private static Object cachedModifier = null;

    /** 最近几次发请求的时刻（真实毫秒，环形） */
    private static final long[] SENT = new long[SEND_PER_SECOND];
    private static int sentIdx;

    // 这一帧的投影矩阵、视图矩阵和相机位置（世界阶段记下，界面阶段投影小牌用）
    private static final Matrix4f PROJ = new Matrix4f();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Vector4f TMP4 = new Vector4f();
    private static double camX, camY, camZ;
    private static boolean matricesValid;

    // 画世界标记时复用的向量（只在渲染线程用）
    private static final Vector3f LEFT = new Vector3f();
    private static final Vector3f UP = new Vector3f();
    private static final Vector3f LOOK = new Vector3f();
    private static final float[] HEX = new float[12];
    private static final GlPreset MARKER_STATE = GlPresets.spec().lighting(false).lightmap(false).fog(false).white();

    private MercyPrompt() {
    }

    // ==================== 选目标、处决键 ====================

    /** 自己能处决的那只的小牌正亮着（处决键此时激活） */
    static boolean offering() {
        return selectedId >= 0 && selectedOwn;
    }

    /** 处决键这时归本模组：小牌亮着，或自己正在处决。别的时候同键归原版和别的模组 */
    public static boolean mercyKeyActive() {
        return offering() || MercyClient.isActive();
    }

    /** 键盘：这个事件在各绑定刚分完这一下的点击之后触发，处决键收下的话当场把同键别的绑定的清掉 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, order = 1)
    public static void claimMercyKeyboard(InputEvent.Key event) {
        // 1.12.2：绑定比的是 LWJGL 键码
        claimMercyInput(event.getScanCode(), event.getAction());
    }

    /** 鼠标键（处决键改绑到鼠标侧键之类时）：同上，Post 在分点击之后触发 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, order = 1)
    public static void claimMercyMouse(InputEvent.MouseButton.Post event) {
        claimMercyInput(event.getButton() - 100, event.getAction());
    }

    /**
     * 处决键这一下归怜悯之击：同键、同修饰键的别的绑定这一下的点击和按下状态清掉
     *
     * <p>按下时看处决键这一下有没有收到（{@code KeyMapping.click} 只分给激活中的绑定，同一时刻再问一遍激活条件结果一样），
     * 收到了就一直归它到松开：按住不放时原版每次自动连发都会再点一次同键的绑定，处决演完小牌没了、手还按着的话，
     * 那些连发也不能落到别的按键上。收下的点击留给 tick 末尾的 {@link #handleKey}。</p>
     */
    private static void claimMercyInput(int key, int action) {
        KeyBinding mercy = KuvaKeyMappings.MERCY;
        ClientPlatform client = Services.client();
        if (key != client.boundKey(mercy)) {
            return;
        }
        if (action == Keys.RELEASE) {
            holdClaimed = false;
            return;
        }
        if (action == Keys.PRESS) {
            holdClaimed = client.isActiveAndMatches(mercy, key);
            if (holdClaimed && offering()) {
                pressClaimed |= client.drainPresses(mercy) > 0;
            }
        }
        if (!holdClaimed) {
            return;
        }
        Object mod = client.keyModifier(mercy);
        for (KeyBinding k : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (k != mercy && key == client.boundKey(k) && client.keyModifier(k) == mod) {
                while (k.isPressed()) {
                    // 这一下是处决，不给同键的别的按键
                }
                Keys.unpress(k);
            }
        }
    }

    @SubscribeEvent(order = 3)
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.player;
        WorldClient level = mc.world;
        DOWNED.clear();
        IN_VIEW.clear();
        if (player == null || level == null) {
            selectedId = -1;
            holdClaimed = false;
            pressClaimed = false;
            drainKey();
            return;
        }
        double r2 = SCAN_RANGE * SCAN_RANGE;
        for (Entity e : level.loadedEntityList) {
            if (e instanceof AbstractKuva kuva && kuva.isEntityAlive() && kuva.getMercyState() == MercyState.DOWNED
                    && kuva.getDistanceSq(player) <= r2) {
                DOWNED.add(kuva);
                if (isOwn(kuva, player) && MercyRules.hasSight(player, kuva)) {
                    IN_VIEW.add(kuva.getEntityId());
                }
            }
        }
        // 先处理按下时亮着的小牌，不能因为这刻转了头就把请求发给另一只。
        handleKey(mc, player);
        select(mc, player);
        refreshTexts(mc);
        pruneAnchors();
    }

    // ==================== 锚点 ====================

    private static final class PoseAnchor {
        float x;
        float y;
        float z;
        long atMs;
    }

    /**
     * 渲染器画倒地实体的本体时调：锚点（玄骸胸口、奴仆头）此刻相对实体原点（插值后的位置）的世界偏移，单位格
     */
    public static void noteAnchor(int entityId, float dx, float dy, float dz) {
        PoseAnchor a = ANCHORS.get(entityId);
        if (a == null) {
            a = new PoseAnchor();
            ANCHORS.put(entityId, a);
        }
        a.x = dx;
        a.y = dy;
        a.z = dz;
        a.atMs = KuvaFxDirector.clockMs();
    }

    /**
     * 锚点的世界坐标写进 {@code out}（还没往相机方向挪）：这一帧画过本体就用渲染器记下的姿势位置，
     * 否则退回「头顶高度 × 比例」
     */
    private static void anchorWorld(AbstractKuva k, float pt, double[] out) {
        double x = Mth.lerp(pt, k.prevPosX, k.posX);
        double y = Mth.lerp(pt, k.prevPosY, k.posY);
        double z = Mth.lerp(pt, k.prevPosZ, k.posZ);
        PoseAnchor a = ANCHORS.get(k.getEntityId());
        if (a != null && KuvaFxDirector.clockMs() - a.atMs <= ANCHOR_STALE_MS) {
            out[0] = x + a.x;
            out[1] = y + a.y;
            out[2] = z + a.z;
        } else {
            out[0] = x;
            out[1] = y + LichNameplates.poseTop(k) * anchorFrac(k);
            out[2] = z;
        }
    }

    private static void pruneAnchors() {
        if (ANCHORS.isEmpty()) {
            return;
        }
        long now = KuvaFxDirector.clockMs();
        ObjectIterator<Int2ObjectMap.Entry<PoseAnchor>> it = ANCHORS.int2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().atMs > 1000L) {
                it.remove();
            }
        }
    }

    /** 本地玩家眼下能不能看小牌、按处决键：活着、不是旁观、没骑东西、没睡觉、没开界面、不在处决里 */
    private static boolean playerReady(Minecraft mc, EntityPlayerSP player) {
        return player.isEntityAlive() && !player.isSpectator() && !player.isRiding() && !player.isPlayerSleeping()
                && mc.currentScreen == null && !MercyClient.isActive();
    }

    private static void select(Minecraft mc, EntityPlayerSP player) {
        int best = -1;
        boolean bestOwn = false;
        double bestCos = -2.0D;
        double keepCos = -2.0D;
        boolean keepOwn = false;
        if (!DOWNED.isEmpty() && playerReady(mc, player)) {
            Vec3d eye = player.getPositionEyes(1.0F);
            double ex = eye.x, ey = eye.y, ez = eye.z;
            float yaw = player.rotationYaw * Mth.DEG_TO_RAD, pitch = player.rotationPitch * Mth.DEG_TO_RAD;
            double lx = -Mth.sin(yaw) * Mth.cos(pitch), ly = -Mth.sin(pitch), lz = Mth.cos(yaw) * Mth.cos(pitch);
            Entity aimed = mc.pointedEntity;
            for (int i = 0, n = DOWNED.size(); i < n; i++) {
                AbstractKuva k = DOWNED.get(i);
                anchorWorld(k, 1.0F, AW);
                double ax = AW[0] - ex, ay = AW[1] - ey, az = AW[2] - ez;
                double d = Math.sqrt(ax * ax + ay * ay + az * az);
                boolean own = isOwn(k, player);
                double range = own ? k.getMercyReach() : OTHER_CARD_RANGE;
                double near = Math.min(d, MercyRules.distance(eye, k));
                if (near > range || (own ? !IN_VIEW.contains(k.getEntityId()) : !hasClaimant(k))) {
                    continue;
                }
                double anchorCos = d < 1.0E-4D ? 1.0D : (ax * lx + ay * ly + az * lz) / d;
                double cos = Math.max(anchorCos, bodyCos(k.getEntityBoundingBox(), eye, lx, ly, lz));
                if (k != aimed && cos < (near < CLOSE_RANGE ? CLOSE_ANGLE_COS : MAX_ANGLE_COS)) {
                    continue;
                }
                // 准星指着的排第一，其次是自己的猎物；两只叠在一起时看谁的锚点更正
                cos += 0.1D * anchorCos + (k == aimed ? 4.0D : own ? 2.0D : 0.0D);
                if (k.getEntityId() == selectedId) {
                    keepCos = cos;
                    keepOwn = own;
                }
                if (cos > bestCos) {
                    bestCos = cos;
                    best = k.getEntityId();
                    bestOwn = own;
                }
            }
        }
        if (keepCos > -2.0D && keepCos + SWITCH_MARGIN >= bestCos) {
            best = selectedId;
            bestOwn = keepOwn;
        }
        selectedId = best;
        selectedOwn = bestOwn;
    }

    /** 视线和身体的夹角余弦：取视线上离身体中心最近的点，夹进碰撞箱再量 */
    private static double bodyCos(AxisAlignedBB box, Vec3d eye, double lx, double ly, double lz) {
        Vec3d c = Vec3s.center(box);
        double along = Math.max(0.0D, (c.x - eye.x) * lx + (c.y - eye.y) * ly + (c.z - eye.z) * lz);
        double x = Mth.clamp(eye.x + lx * along, box.minX, box.maxX) - eye.x;
        double y = Mth.clamp(eye.y + ly * along, box.minY, box.maxY) - eye.y;
        double z = Mth.clamp(eye.z + lz * along, box.minZ, box.maxZ) - eye.z;
        double d = Math.sqrt(x * x + y * y + z * z);
        return d < 1.0E-4D ? 1.0D : (x * lx + y * ly + z * lz) / d;
    }

    /** 本地玩家是不是这只的资格人（玄骸 = 主人，奴仆 = 打倒它的人） */
    private static boolean isOwn(AbstractKuva k, EntityPlayerSP player) {
        if (k.getMercyActorId() == player.getEntityId()) {
            return true;
        }
        if (k instanceof KuvaMasterEntity lich) {
            UUID owner = lich.getOwnerUUID();
            return owner != null && owner.equals(player.getUniqueID());
        }
        return false;
    }

    /** 这只有没有资格人（玄骸看有没有主人，奴仆看同步下来的资格人） */
    private static boolean hasClaimant(AbstractKuva k) {
        if (k instanceof KuvaMasterEntity lich) {
            return lich.getOwnerUUID() != null || !lich.getOwnerName().isEmpty();
        }
        return k.getMercyActorId() >= 0;
    }

    /** 别人看到的「某某 的猎物」里的名字；拿不到（资格人不在本客户端的视野里）返回 null */
    private static String claimantName(AbstractKuva k) {
        if (k instanceof KuvaMasterEntity lich) {
            String name = lich.getOwnerName();
            return name.isEmpty() ? null : name;
        }
        WorldClient level = Minecraft.getMinecraft().world;
        Entity actor = level == null || k.getMercyActorId() < 0 ? null : level.getEntityByID(k.getMercyActorId());
        return actor == null ? null : TextFormatting.getTextWithoutFormattingCodes(actor.getDisplayName().getUnformattedText());
    }

    private static double anchorFrac(AbstractKuva k) {
        return k instanceof KuvaMasterEntity ? LICH_ANCHOR : THRALL_ANCHOR;
    }

    /** 同一刻的按下事件和按键轮询只算一次。资格、距离和视线仍由服务端复核。 */
    private static void handleKey(Minecraft mc, EntityPlayerSP player) {
        boolean pressed = Services.client().drainPresses(KuvaKeyMappings.MERCY) > 0 || pressClaimed;
        pressClaimed = false;
        if (!pressed || !offering() || !playerReady(mc, player)
                || !(mc.world.getEntityByID(selectedId) instanceof AbstractKuva k)
                || !k.isEntityAlive() || k.getMercyState() != MercyState.DOWNED || !isOwn(k, player)) {
            return;
        }
        long now = Ui.millis();
        if (now - SENT[sentIdx] < 1000L) {
            return;
        }
        SENT[sentIdx] = now;
        sentIdx = (sentIdx + 1) % SENT.length;
        KuvaNet.toServer(new MercyRequestPacket(selectedId));
        if (Services.platform().isDevEnv()) {
            LogUtil.info("mercy request sent: entity " + selectedId);
        }
    }

    private static void drainKey() {
        // 没进世界时按的不攒到进世界以后
        Services.client().drainPresses(KuvaKeyMappings.MERCY);
    }

    /** 语言、键位、资格人名字变了才重算小牌上的字 */
    private static void refreshTexts(Minecraft mc) {
        String lang = mc.gameSettings.language;
        int key = Services.client().boundKey(KuvaKeyMappings.MERCY);
        Object mod = Services.client().keyModifier(KuvaKeyMappings.MERCY);
        if (!lang.equals(cachedLang) || key != cachedKey || mod != cachedModifier) {
            cachedLang = lang;
            cachedKey = key;
            cachedModifier = mod;
            keyText = KuvaKeyMappings.MERCY.getDisplayName();
            lichText = I18n.format("kuvalich.mercy.prompt.lich");
            thrallText = I18n.format("kuvalich.mercy.prompt.thrall");
            larvlingText = I18n.format("kuvalich.mercy.prompt.larvling");
            otherName = null;
        }
        if (selectedId >= 0 && !selectedOwn && mc.world != null
                && mc.world.getEntityByID(selectedId) instanceof AbstractKuva k) {
            String name = claimantName(k);
            if (name != null && !name.equals(otherName)) {
                otherName = name;
                otherText = I18n.format("kuvalich.mercy.prompt.other", name);
            }
        }
    }

    // ==================== 世界标记 ====================

    @SubscribeEvent(order = 2, stage = EventStage.AFTER_PARTICLES)
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Camera cam = event.getCamera();
        PROJ.set(event.getProjectionMatrix());
        VIEW.set(event.getPoseStack().last().pose());
        camX = cam.getPosition().x;
        camY = cam.getPosition().y;
        camZ = cam.getPosition().z;
        matricesValid = true;

        Minecraft mc = Minecraft.getMinecraft();
        if (DOWNED.isEmpty() || mc.gameSettings.hideGUI || mc.player == null || MercyClient.hidesHud()) {
            return;
        }
        LEFT.set(cam.getLeftVector());
        UP.set(cam.getUpVector());
        LOOK.set(cam.getLookVector());
        float pt = event.getPartialTick();
        boolean additive = EffectsDisplayConfig.additiveGlow();

        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        // 1.12.2：position_color 着色器不吃光照和雾，固定管线这几项得自己关
        GlStateSnapshot state = MARKER_STATE.enter();
        try {
            Matrix4f m = event.getPoseStack().last().pose();
            RenderSystem.enableBlend();
            if (additive) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            } else {
                RenderSystem.defaultBlendFunc();
            }
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            // 第一遍照常被方块挡；第二遍关深度测试只画标记、淡一些，隔着墙也认得出在哪
            drawAll(m, mc.player, pt, additive, PASS_NORMAL);
            RenderSystem.disableDepthTest();
            drawAll(m, mc.player, pt, additive, PASS_XRAY);
            if (anyOnTop()) {
                // 火焰、草和别的怪会挡住圆环，亮焰上的红白圈也认不出；先垫一圈暗底，再不经深度测试重画圆环
                RenderSystem.defaultBlendFunc();
                drawAll(m, mc.player, pt, additive, PASS_FIRE_BACK);
                if (additive) {
                    RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                }
                drawAll(m, mc.player, pt, additive, PASS_FIRE);
            }
            RenderSystem.enableDepthTest();
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            state.restore();
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static boolean onTop(AbstractKuva k) {
        return k.canRenderOnFire() || IN_VIEW.contains(k.getEntityId());
    }

    private static boolean anyOnTop() {
        for (int i = 0, n = DOWNED.size(); i < n; i++) {
            if (onTop(DOWNED.get(i))) {
                return true;
            }
        }
        return false;
    }

    private static void drawAll(Matrix4f m, EntityPlayerSP player, float pt, boolean additive, int pass) {
        boolean xray = pass == PASS_XRAY;
        boolean fire = pass >= PASS_FIRE_BACK;
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(Mode.TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0, n = DOWNED.size(); i < n; i++) {
            AbstractKuva k = DOWNED.get(i);
            // 幼体的标记在屏幕标注里（LarvlingTag），世界里不画晶体、光束和圆环
            if (isRemoved(k) || k.getMercyState() != MercyState.DOWNED || k instanceof KuvaLarvlingEntity
                    || fire && !onTop(k)) {
                continue;
            }
            boolean own = isOwn(k, player);
            boolean claimed = own || hasClaimant(k);
            double x = Mth.lerp(pt, k.prevPosX, k.posX);
            double y = Mth.lerp(pt, k.prevPosY, k.posY);
            double z = Mth.lerp(pt, k.prevPosZ, k.posZ);
            // 按这一帧模型实际的姿势算头顶：倒地动画还没接上（刚进视野、开发命令摆的倒地）时它还站着，
            // 碰撞箱却已经矮了，按碰撞箱算标记会埋进头里
            double h = LichNameplates.poseTop(k);
            // 名牌也按这个头顶摆，标记放在名牌上面，不压字
            double plateTop = LichNameplates.plateTopAboveHead(k);
            double lift = plateTop + MARKER_GAP - MARK_BOTTOM;
            double mx = x - camX, my = y + h + lift - camY, mz = z - camZ;
            double range = own ? DRAW_RANGE_OWN : DRAW_RANGE_OTHER;
            if (mx * mx + my * my + mz * mz > range * range) {
                continue;
            }
            float add = additive ? KuvaFxDirector.additiveScale(x, y + h, z) : 1.0F;
            int markRgb = own ? FxPalette.KUVA : FxPalette.ASH;
            float markA = (own ? 0.95F : 0.7F) * add * (xray ? XRAY : 1.0F);
            float fx = (float) mx, fy = (float) my, fz = (float) mz;
            float scale = markerScale(fx, fy, fz);
            // 放大时以底部为基准往上长（沿相机的上方向挪中心），不往实体身上压
            float shift = MARK_BOTTOM * (1.0F - scale);
            if (!fire) {
                drawMarker(buf, m, fx + UP.x() * shift, fy + UP.y() * shift, fz + UP.z() * shift, scale, markRgb, markA, own);
            }
            if (!xray && claimed) {
                // 锚点在身体里面，圆环往相机方向挪出身体表面，免得被模型挡住
                anchorWorld(k, pt, AW);
                float ax = (float) (AW[0] - camX), ay = (float) (AW[1] - camY), az = (float) (AW[2] - camZ);
                float pull = towardCamera(ax, ay, az, k.width);
                float dist = Mth.sqrt(ax * ax + ay * ay + az * az);
                if (dist > 1.0E-4F) {
                    float f = 1.0F - pull / dist;
                    ax *= f;
                    ay *= f;
                    az *= f;
                }
                // 光束从标记底连到圆环顶（两端都沿相机的上方向量）；头顶有名牌时从头顶起，不从字中间穿过
                float sx = fx + UP.x() * MARK_BOTTOM, sy = fy + UP.y() * MARK_BOTTOM, sz = fz + UP.z() * MARK_BOTTOM;
                if (plateTop > 0.0D) {
                    sx = fx;
                    sy = (float) (y + h + BEAM_FROM_HEAD - camY);
                    sz = fz;
                }
                float ex = ax + UP.x() * RING_R, ey = ay + UP.y() * RING_R, ez = az + UP.z() * RING_R;
                if (pass == PASS_FIRE_BACK) {
                    arc(buf, m, ax, ay, az, 0.0F, Mth.TWO_PI, 0x140002, 0.6F, RING_HW * 4.0F);
                    continue;
                }
                if (!fire) {
                    int beamRgb = own ? FxPalette.KUVA_PALE : FxPalette.ASH;
                    beam(buf, m, sx, sy, sz, ex, ey, ez, beamRgb, (own ? 0.45F : 0.3F) * add);
                }
                float total = k.getMercyTotalSeconds() * 20.0F;
                float left = total > 0.0F ? Mth.clamp(k.getMercyRemainingTicks(pt) / total, 0.0F, 1.0F) : 1.0F;
                float leftA = 0.9F;
                if (k.getMercyRemainingTicks(pt) <= 200.0F) {
                    // 最后 10 秒：剩下那段 0.6 ↔ 1.0 按 2 Hz 呼吸
                    float phase = (KuvaFxDirector.clockMs() % 500L) / 500.0F;
                    leftA = 0.8F + 0.2F * Mth.cos(phase * Mth.TWO_PI);
                }
                ring(buf, m, ax, ay, az, own, left, leftA * add, 0.2F * add);
            }
        }
        BufferBuilder.RenderedBuffer rb = buf.endOrDiscardIfEmpty();
        if (rb != null) {
            BufferUploader.drawWithShader(rb);
        }
    }

    /**
     * 锚点（相机相对坐标）要往相机方向挪多远才在身体外面：碰撞箱半宽多一点，但不越过相机前 0.3 格
     */
    private static float towardCamera(float x, float y, float z, float bbWidth) {
        float dist = Mth.sqrt(x * x + y * y + z * z);
        return Math.max(0.0F, Math.min(bbWidth * 0.6F, dist - 0.3F));
    }

    /** 标记投影后不到屏幕高 0.046 时要放大多少倍（1 = 不放大） */
    private static float markerScale(float x, float y, float z) {
        float depth = x * LOOK.x() + y * LOOK.y() + z * LOOK.z();
        if (depth <= 0.05F) {
            return 1.0F;
        }
        float frac = MARK_HEIGHT * PROJ.m11() / (2.0F * depth);
        return frac >= MIN_SCREEN_H ? 1.0F : MIN_SCREEN_H / frac;
    }

    /** 晶体（竖长六边形，外层淡、里层亮）+ 三根细线挂三颗小菱形 */
    private static void drawMarker(BufferBuilder buf, Matrix4f m, float cx, float cy, float cz, float s, int rgb,
                                   float a, boolean own) {
        int core = FxCurve.lerpColor(rgb, own ? FxPalette.KUVA_PALE : FxPalette.BONE, 0.35F);
        float top = MARK_TOP * s;
        float ccy = top - CRYSTAL_H * 0.5F * s;
        float hh = CRYSTAL_H * 0.5F * s, hw = CRYSTAL_HW * s;
        hexagon(buf, m, cx, cy, cz, 0.0F, ccy, hw, hh, rgb, a * 0.55F);
        hexagon(buf, m, cx, cy, cz, 0.0F, ccy + hh * 0.12F, hw * 0.5F, hh * 0.62F, core, a);
        float bottom = ccy - hh;
        float shoulder = ccy - hh * 0.5F;
        for (int i = 0; i < 3; i++) {
            float dx = DROP_X[i] * s;
            float from = i == 1 ? bottom : shoulder;
            float dy = bottom - DROP_FALL[i] * s;
            float half = DROP_HALF * s;
            // 细线
            bquad(buf, m, cx, cy, cz, dx - THREAD_HW * s, from, dx + THREAD_HW * s, dy + half, rgb, a * 0.6F);
            // 小菱形
            bvert(buf, m, cx, cy, cz, dx, dy + half, rgb, a);
            bvert(buf, m, cx, cy, cz, dx + half, dy, rgb, a);
            bvert(buf, m, cx, cy, cz, dx, dy - half, rgb, a);
            bvert(buf, m, cx, cy, cz, dx, dy + half, rgb, a);
            bvert(buf, m, cx, cy, cz, dx, dy - half, rgb, a);
            bvert(buf, m, cx, cy, cz, dx - half, dy, rgb, a);
        }
    }

    /** 面向相机平面里的竖长六边形（上下两尖、左右两条竖边），扇形三角 */
    private static void hexagon(BufferBuilder buf, Matrix4f m, float ox, float oy, float oz, float x, float y,
                                float hw, float hh, int rgb, float a) {
        HEX[0] = x;
        HEX[1] = y + hh;
        HEX[2] = x + hw;
        HEX[3] = y + hh * 0.45F;
        HEX[4] = x + hw;
        HEX[5] = y - hh * 0.45F;
        HEX[6] = x;
        HEX[7] = y - hh;
        HEX[8] = x - hw;
        HEX[9] = y - hh * 0.45F;
        HEX[10] = x - hw;
        HEX[11] = y + hh * 0.45F;
        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            bvert(buf, m, ox, oy, oz, x, y, rgb, a);
            bvert(buf, m, ox, oy, oz, HEX[i * 2], HEX[i * 2 + 1], rgb, a);
            bvert(buf, m, ox, oy, oz, HEX[j * 2], HEX[j * 2 + 1], rgb, a);
        }
    }

    /** 面向相机平面里的一个点：原点 (ox, oy, oz) 加上 右 × u + 上 × v（相机相对坐标） */
    private static void bvert(BufferBuilder buf, Matrix4f m, float ox, float oy, float oz, float u, float v, int rgb,
                              float a) {
        float px = ox - LEFT.x() * u + UP.x() * v;
        float py = oy - LEFT.y() * u + UP.y() * v;
        float pz = oz - LEFT.z() * u + UP.z() * v;
        vert(buf, m, px, py, pz, rgb, a);
    }

    /** 面向相机平面里的轴对齐矩形（两个三角） */
    private static void bquad(BufferBuilder buf, Matrix4f m, float ox, float oy, float oz, float u0, float v0,
                              float u1, float v1, int rgb, float a) {
        bvert(buf, m, ox, oy, oz, u0, v0, rgb, a);
        bvert(buf, m, ox, oy, oz, u1, v0, rgb, a);
        bvert(buf, m, ox, oy, oz, u1, v1, rgb, a);
        bvert(buf, m, ox, oy, oz, u0, v0, rgb, a);
        bvert(buf, m, ox, oy, oz, u1, v1, rgb, a);
        bvert(buf, m, ox, oy, oz, u0, v1, rgb, a);
    }

    private static void vert(BufferBuilder buf, Matrix4f m, float x, float y, float z, int rgb, float a) {
        int alpha = Math.round(Mth.clamp(a, 0.0F, 1.0F) * 255.0F);
        buf.vertex(m, x, y, z).color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, alpha).endVertex();
    }

    /** 光束：两端之间一条细带，宽度方向取「光束方向 × 视线」，从哪个角度看都是正面 */
    private static void beam(BufferBuilder buf, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
                             int rgb, float a) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        // 宽度方向 = 光束方向 × 视线（视线取这段中点到相机的方向，近处也对）
        float vx = (x0 + x1) * 0.5F, vy = (y0 + y1) * 0.5F, vz = (z0 + z1) * 0.5F;
        float wx = dy * vz - dz * vy, wy = dz * vx - dx * vz, wz = dx * vy - dy * vx;
        float len = Mth.sqrt(wx * wx + wy * wy + wz * wz);
        if (len < 1.0E-5F) {
            return;
        }
        float k = BEAM_HW / len;
        wx *= k;
        wy *= k;
        wz *= k;
        vert(buf, m, x0 - wx, y0 - wy, z0 - wz, rgb, a);
        vert(buf, m, x0 + wx, y0 + wy, z0 + wz, rgb, a);
        vert(buf, m, x1 + wx, y1 + wy, z1 + wz, rgb, a);
        vert(buf, m, x0 - wx, y0 - wy, z0 - wz, rgb, a);
        vert(buf, m, x1 + wx, y1 + wy, z1 + wz, rgb, a);
        vert(buf, m, x1 - wx, y1 - wy, z1 - wz, rgb, a);
    }

    /** 倒计时圈：从 12 点顺时针，前 {@code left} 圈是剩下的（{@code leftA}），其余是过去的（{@code goneA}） */
    private static void ring(BufferBuilder buf, Matrix4f m, float x, float y, float z, boolean own, float left,
                             float leftA, float goneA) {
        int rgb = !own ? FxPalette.ASH : switch (ringStyle) {
            case KUVA -> FxPalette.KUVA;
            case BONE -> FxPalette.BONE;
            case GOLD -> RING_GOLD;
        };
        float split = left * Mth.TWO_PI;
        arc(buf, m, x, y, z, 0.0F, split, rgb, leftA);
        arc(buf, m, x, y, z, split, Mth.TWO_PI, rgb, goneA);
    }

    private static void arc(BufferBuilder buf, Matrix4f m, float x, float y, float z, float a0, float a1, int rgb,
                            float a) {
        arc(buf, m, x, y, z, a0, a1, rgb, a, RING_HW);
    }

    private static void arc(BufferBuilder buf, Matrix4f m, float x, float y, float z, float a0, float a1, int rgb,
                            float a, float hw) {
        if (a1 - a0 < 1.0E-4F || a <= 0.002F) {
            return;
        }
        int n = Math.max(2, Mth.ceil(RING_SEGMENTS * (a1 - a0) / Mth.TWO_PI));
        float r0 = RING_R - hw, r1 = RING_R + hw;
        float prevS = Mth.sin(a0), prevC = Mth.cos(a0);
        for (int i = 1; i <= n; i++) {
            float ang = a0 + (a1 - a0) * i / n;
            float s = Mth.sin(ang), c = Mth.cos(ang);
            // 角度从上方顺时针：u = sin（往右），v = cos（往上）
            bvert(buf, m, x, y, z, prevS * r0, prevC * r0, rgb, a);
            bvert(buf, m, x, y, z, prevS * r1, prevC * r1, rgb, a);
            bvert(buf, m, x, y, z, s * r1, c * r1, rgb, a);
            bvert(buf, m, x, y, z, prevS * r0, prevC * r0, rgb, a);
            bvert(buf, m, x, y, z, s * r1, c * r1, rgb, a);
            bvert(buf, m, x, y, z, s * r0, c * r0, rgb, a);
            prevS = s;
            prevC = c;
        }
    }

    // ==================== 小牌 ====================

    public static void renderCard(GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getMinecraft();
        long now = KuvaFxDirector.clockMs();
        float dt = Mth.clamp(now - cardLastMs, 0L, 100L);
        cardLastMs = now;
        boolean blocked = mc.gameSettings.hideGUI || mc.currentScreen != null || MercyClient.isActive() || mc.world == null;
        if (blocked) {
            cardAlpha = 0.0F;
            return;
        }
        if (selectedId >= 0 && (selectedId != cardId || selectedOwn != cardOwn)) {
            // 换了一只（或者身份变了）：直接换过去重新淡入
            cardId = selectedId;
            cardOwn = selectedOwn;
            cardAlpha = 0.0F;
        }
        boolean show = selectedId >= 0 && selectedId == cardId;
        cardAlpha = show ? Math.min(1.0F, cardAlpha + dt / CARD_IN_MS) : Math.max(0.0F, cardAlpha - dt / CARD_OUT_MS);
        if (cardAlpha <= 0.0F || cardId < 0 || !matricesValid) {
            return;
        }
        if (!(mc.world.getEntityByID(cardId) instanceof AbstractKuva k) || isRemoved(k)) {
            cardAlpha = 0.0F;
            return;
        }
        if (k instanceof KuvaLarvlingEntity) {
            // 幼体的提示行画在 LarvlingTag 的标注里，这里只算淡入淡出（promptAlpha）
            return;
        }
        String text = cardOwn ? (k instanceof KuvaMasterEntity ? lichText
                : k instanceof KuvaLarvlingEntity ? larvlingText : thrallText) : otherText;
        if (!cardOwn && otherName == null) {
            return;
        }
        // 锚点投到屏幕（和世界里的圆环同一个锚点）
        anchorWorld(k, partialTick, AW);
        float rx = (float) (AW[0] - camX), ry = (float) (AW[1] - camY), rz = (float) (AW[2] - camZ);
        float dist = Mth.sqrt(rx * rx + ry * ry + rz * rz);
        if (dist > 1.0E-4F) {
            // 和世界里的圆环挪到同一处，小牌才贴着圆环
            float f = 1.0F - towardCamera(rx, ry, rz, k.width) / dist;
            rx *= f;
            ry *= f;
            rz *= f;
        }
        TMP4.set(rx, ry, rz, 1.0F);
        VIEW.transform(TMP4);
        PROJ.transform(TMP4);
        Window win = Window.get();
        float physW = win.getWidth(), physH = win.getHeight();
        if (TMP4.w() <= 0.0F) {
            // 贴着身体低头看脚，头已经在镜头后面：小牌留在屏幕上沿
            drawCard(g, Font.get(), win, physW * 0.5F, 0.0F, physH, cardOwn, text, cardAlpha);
            return;
        }
        float ndcX = TMP4.x() / TMP4.w(), ndcY = TMP4.y() / TMP4.w();
        float sx = (ndcX + 1.0F) * 0.5F * physW;
        float sy = (1.0F - ndcY) * 0.5F * physH;
        // 圆环外缘在屏幕上离锚点多远：小牌从外缘再往右 0.0107H 起
        float ringPx = (RING_R + RING_HW) * PROJ.m11() / TMP4.w() * physH * 0.5F;
        drawCard(g, Font.get(), win, sx + ringPx, sy, physH, cardOwn, text, cardAlpha);
    }

    /**
     * 画一块小牌（全部按物理像素量）：圆环外缘右边 0.0107H 起，竖直居中对齐锚点，出了屏幕就推回边上
     *
     * @param ax 圆环外缘最右点的屏幕 x（物理像素）
     * @param ay 锚点的屏幕 y（物理像素）
     */
    static void drawCard(GuiGraphics g, Font font, Window win, float ax, float ay, float physH, boolean own,
                         String text, float alpha) {
        float gs = (float) win.getGuiScale();
        // 汉字的位图是 16 像素的，按 1 倍（8 像素）画就糊成一团认不出：带宽字符的时候至少 2 倍
        int p = Math.max(hasWide(text) ? 2 : 1, Math.round(physH / 540.0F));
        int lw = GuiShapes.lineWidthPx();
        int textH = 8 * p;
        int padV = Math.max(1, Math.round(physH * 0.004F));
        int padH = Math.max(1, Math.round(physH * 0.0053F));
        int boxPad = Math.max(1, Math.round(physH * 0.002F));
        int cardH = textH + padV * 2;
        int labelW = font.width(text) * p;
        int boxW = own ? font.width(keyText) * p + boxPad * 2 + lw * 2 : 0;
        int gap = own ? p * 3 : 0;
        int cardW = padH * 2 + boxW + gap + labelW;
        int margin = Math.round(physH * 0.03F);
        int x0 = Mth.clamp(Math.round(ax + physH * 0.0107F), margin, Math.max(margin, win.getWidth() - margin - cardW));
        int y0 = Mth.clamp(Math.round(ay - cardH * 0.5F), margin,
                Math.max(margin, win.getHeight() - Math.round(50 * gs) - cardH));

        int bg = own ? GuiShapes.argb(FxPalette.BONE, 0.92F * alpha) : GuiShapes.argb(CARD_OTHER_BG, 0.75F * alpha);
        int inkRgb = own ? CARD_INK : FxPalette.BONE;
        int ink = GuiShapes.argb(inkRgb, alpha);

        g.pose().pushPose();
        g.pose().scale(1.0F / gs, 1.0F / gs, 1.0F);
        GuiShapes.begin(g);
        GuiShapes.rect(g, x0, y0, x0 + cardW, y0 + cardH, bg);
        int tx = x0 + padH;
        if (own) {
            // 键名外面的细框：上下贴着牌的上下内边，左右留 0.2%H
            int bx0 = tx, bx1 = tx + boxW, by0 = y0 + padV - p, by1 = y0 + cardH - padV + p;
            GuiShapes.rect(g, bx0, by0, bx1, by0 + lw, ink);
            GuiShapes.rect(g, bx0, by1 - lw, bx1, by1, ink);
            GuiShapes.rect(g, bx0, by0 + lw, bx0 + lw, by1 - lw, ink);
            GuiShapes.rect(g, bx1 - lw, by0 + lw, bx1, by1 - lw, ink);
        }
        GuiShapes.end();
        if (alpha >= 0.02F) {
            int ty = y0 + padV;
            if (own) {
                text(g, font, keyText, tx + lw + boxPad, ty, p, ink);
                tx += boxW + gap;
            }
            text(g, font, text, tx, ty, p, ink);
        }
        g.pose().popPose();
    }

    /** 有没有汉字之类的宽字符（只看首个落在 CJK 区段的字，不分配） */
    static boolean hasWide(String s) {
        for (int i = 0, n = s.length(); i < n; i++) {
            if (s.charAt(i) >= 0x2E80) {
                return true;
            }
        }
        return false;
    }

    /** 在当前（物理像素）坐标下按 {@code p} 倍画一行字，不带阴影 */
    private static void text(GuiGraphics g, Font font, String s, float x, float y, int p, int argb) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(p, p, 1.0F);
        g.drawString(font, s, 0, 0, argb, false);
        g.pose().popPose();
    }

    // ==================== 给幼体标注用 ====================

    /** 倒地实体锚点（玄骸胸口、奴仆 / 幼体头的中心）此刻的世界坐标，写进 {@code out} */
    public static void anchorOf(AbstractKuva k, float pt, double[] out) {
        anchorWorld(k, pt, out);
    }

    /**
     * 世界坐标投到屏幕：{@code out[0..1]} 是物理像素坐标，{@code out[2]} 是到相机的深度（裁剪空间 w）。
     * 这一帧的矩阵在 {@code AFTER_PARTICLES} 记下；还没记过或者点在相机后面返回 false
     */
    public static boolean toScreen(double wx, double wy, double wz, float[] out) {
        if (!matricesValid) {
            return false;
        }
        TMP4.set((float) (wx - camX), (float) (wy - camY), (float) (wz - camZ), 1.0F);
        VIEW.transform(TMP4);
        PROJ.transform(TMP4);
        if (TMP4.w() <= 0.05F) {
            return false;
        }
        Window win = Window.get();
        out[0] = (TMP4.x() / TMP4.w() + 1.0F) * 0.5F * win.getWidth();
        out[1] = (1.0F - TMP4.y() / TMP4.w()) * 0.5F * win.getHeight();
        out[2] = TMP4.w();
        return true;
    }

    /** 这只的提示行该多亮（0~1）：它是选中的那只时跟着小牌淡入淡出，否则 0 */
    public static float promptAlpha(int entityId) {
        return entityId == cardId ? cardAlpha : 0.0F;
    }

    /** 选中的这只本地玩家能不能处决（提示行画「[键] 诞生 怜悯之击」还是「某某 的猎物」） */
    public static boolean promptOwn(int entityId) {
        return entityId == cardId && cardOwn;
    }

    /** 处决键的显示名 */
    public static String keyText() {
        return keyText;
    }

    /** 资格人提示行的字（幼体「诞生 怜悯之击」） */
    public static String larvlingText() {
        return larvlingText;
    }

    /** 别人看到的「某某 的猎物」；资格人不在本客户端的视野里时为 null */
    @Nullable
    public static String otherText(AbstractKuva k) {
        return claimantName(k) == null ? null : otherText;
    }

    /** 调试命令用：现在选中的那只（-1 = 没有）和本地玩家能不能处决它 */
    static int selectedId() {
        return selectedId;
    }

    static boolean selectedOwn() {
        return selectedOwn;
    }
}
