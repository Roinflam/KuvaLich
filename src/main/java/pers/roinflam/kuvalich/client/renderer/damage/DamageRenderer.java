package pers.roinflam.kuvalich.client.renderer.damage;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.mc112.gui.Font;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.math.Axis;
import pers.roinflam.kuvalich.mc112.math.Matrix4f;
import pers.roinflam.kuvalich.mc112.math.Mth;
import pers.roinflam.kuvalich.mc112.math.Vector3f;
import pers.roinflam.kuvalich.mc112.render.BufferBuilder;
import pers.roinflam.kuvalich.mc112.render.BufferUploader;
import pers.roinflam.kuvalich.mc112.render.Camera;
import pers.roinflam.kuvalich.mc112.render.GlPreset;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.render.Mode;
import pers.roinflam.kuvalich.mc112.text.FormattedCharSequence;
import pers.roinflam.kuvalich.mc112.text.TextColor;
import pers.roinflam.kuvalich.client.fx.FxPalette;
import pers.roinflam.kuvalich.client.fx.KuvaFxDirector;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.client.motion.FirstPersonMelee;
import pers.roinflam.kuvalich.config.EffectsDisplayConfig;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.network.packet.DamageInfo;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nonnull;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * 伤害数字渲染器
 *
 * <p>暴击分档全在数字上，世界里不再另加特效：颜色直接写 RGB（白 {@code #FCFBFC}、护盾蓝 {@code #55FFFF}、
 * 一档黄 {@code #F8FA2E}、二档橙 {@code #E8833A}、三档红 {@code #E6131E}、紫 {@code #FF55FF}），
 * 黄 / 橙 / 红三档外面先描一圈暗边再画正文（白天亮背景上一档黄字也能一眼分出来），
 * 新建的暴击数字第一帧放大、100 ms 内缩回常驻字号，不回弹、首帧就是满不透明。</p>
 *
 * <p>字号：白 0.045、蓝和黄 0.057、橙 0.072、红 0.09，档与档之间约 1.26 / 1.58 倍；持续伤害（白色的元素伤害）再小一号、不弹。</p>
 *
 * <p>数字的坐标原点是相机位置：这个渲染阶段的矩阵栈以相机为原点。新建时在相机平面里随机偏一点、之后不变，
 * 每秒只上升 0.15 格，几条同时冒出来的数字不会排成一条竖线。</p>
 *
 * <p><b>合并</b>（{@code mergeDamageNumbers}，默认开）：同一只怪身上、合并窗口内的多条数字并成一条，
 * 数值累加、档位取最高、图标取并集；本模组的元素伤害单独分组（同元素才互相合并）。合并进来的不再弹。</p>
 *
 * <p>描边开销：每个彩色数字 9 次绘制；只给最新的 60 个彩色数字描边，再多的不描（满屏刷怪时看不出来）。
 * 渲染循环里不分配：字形序列和字宽都缓存在每条数字上。</p>
 */
public class DamageRenderer {

    private final ArrayDeque<DamageInfo> damageInfos = new ArrayDeque<>();
    /** 调试用的停表时刻，小于 0 = 不停 */
    private static long devFreezeMs = -1L;

    /** 合并槽位：受击实体 + 分组 → 该分组当前还能接收合并的那条数字 */
    private final Map<DamageInfo.MergeKey, DamageInfo> mergeSlots = new HashMap<>();

    private static volatile DamageRenderer instance;

    /** 上升速度：0.15 格/秒 */
    private static final double RISE_PER_MS = 0.15D / 1000.0D;

    /** 新建时在相机平面里的随机偏移（格） */
    private static final double SPREAD = 0.25D;

    private static final int MAX_DAMAGE_INFOS = 500;

    /** 只给最新的这么多个彩色数字描边 */
    private static final int MAX_OUTLINED = 60;

    private static final int CLEANUP_INTERVAL = 20;

    private int cleanupTimer = 0;

    // 字号（白色是基准）
    private static final float SCALE_WHITE = 0.045F;
    private static final float SCALE_BLUE = 0.057F;
    private static final float SCALE_YELLOW = 0.057F;
    private static final float SCALE_ORANGE = 0.072F;
    private static final float SCALE_RED = 0.09F;
    /** 持续伤害数字再小一号 */
    private static final float DOT_SCALE = 0.85F;

    /** 第一帧放大的量（黄 / 橙 / 红），100 ms 缩回 */
    private static final float POP_YELLOW = 0.30F;
    private static final float POP_ORANGE = 0.35F;
    private static final float POP_RED = 0.40F;
    private static final float POP_MS = 100.0F;

    /** 紫字（真实伤害），和原来的颜色码不同：原来的暗紫在夜里看不清 */
    private static final int PURPLE = 0xFF55FF;
    private static final int BLUE = 0x55FFFF;

    /** 描边色：比原作粗、暗，白天亮背景上更显眼 */
    private static final int OUTLINE_YELLOW = 0x3E3F0B;
    private static final int OUTLINE_ORANGE = 0x3A2110;
    private static final int OUTLINE_RED = 0x3A0610;
    private static final float OUTLINE_ALPHA = 0.85F;

    /** 描边的 8 个方向（字体像素） */
    private static final float[] OUT_DX = {-1, 0, 1, -1, 1, -1, 0, 1};
    private static final float[] OUT_DY = {-1, -1, -1, 0, 0, 1, 1, 1};

    private static final int FULL_BRIGHT = 15728880;

    private final Random random = new Random();

    // 1.12.2：数字后面的图标都在基本平面以外，原版字体画不出，换成照 1.20.1 字形截的贴图
    private static final ResourceLocation ICON_TEXTURE = KuvaIds.of(Reference.MOD_ID, "textures/gui/damage_icon/elements.png");
    private static final ResourceLocation ICON_TABLE = KuvaIds.of(Reference.MOD_ID, "textures/gui/damage_icon/elements.json");
    /** 图标字形高固定 8，顶边和文字顶边齐 */
    private static final float ICON_HEIGHT = 8.0F;
    private static Map<Integer, Icon> icons;
    private static final GlPreset ICON_STATE = GlPresets.spec().bind(ICON_TEXTURE).texture(true).blend(true)
            .blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
            .cull(false).depthTest(false).depthMask(false).lighting(false);
    private static final BufferBuilder ICON_BUFFER = new BufferBuilder(4096);
    /** 字形序列 → 拆好的文字段和图标，跟着数字一起丢 */
    private final Map<FormattedCharSequence, Layout> layouts = new WeakHashMap<>();

    private DamageRenderer() {
    }

    public static DamageRenderer getInstance() {
        if (instance == null) {
            synchronized (DamageRenderer.class) {
                if (instance == null) {
                    instance = new DamageRenderer();
                    // 不进自带总线，和原来一样第一次用到时才挂上，在 Forge 监听表里的位置不变
                    Services.client().hookDamageRenderer(instance::clientTickEnd, instance::renderAfterParticles);
                }
            }
        }
        return instance;
    }

    /**
     * 收到一条伤害数字：能合并就并入已有的那条，不能就新起一条（客户端主线程调用）
     *
     * @param entityId        受击实体 ID；小于 0 表示未知，此时不参与合并
     * @param mergeGroup      合并分组；普通伤害为空串，元素伤害为元素名
     * @param amount          伤害数值
     * @param colorCode       颜色码（只用来判档位）
     * @param prefix          数字前缀，可为空串
     * @param suffix          数字后缀（图标串），可为空串
     * @param hitShield       是否打到护盾
     * @param position        显示位置
     * @param displayDuration 包里带的显示时长（不再使用，寿命由档位定）
     */
    public void addDamage(int entityId, @Nonnull String mergeGroup, float amount, @Nonnull String colorCode,
                          @Nonnull String prefix, @Nonnull String suffix, boolean hitShield,
                          @Nonnull Vec3d position, long displayDuration) {
        long now = now();

        DamageInfo.MergeKey key = null;
        long windowMs = 0L;
        if (entityId >= 0 && ModConfig.KUVA_LICH.mergeDamageNumbers.get()) {
            windowMs = ModConfig.KUVA_LICH.mergeDamageWindowMs.get();
            if (windowMs > 0L) {
                key = new DamageInfo.MergeKey(entityId, mergeGroup);
                DamageInfo slot = mergeSlots.get(key);
                if (slot != null && slot.canMergeAt(now)) {
                    slot.merge(amount, colorCode, prefix, suffix, hitShield, now);
                    return;
                }
            }
        }

        DamageInfo info = new DamageInfo(amount, colorCode, prefix, suffix, hitShield,
                position, now, key, mergeGroup, windowMs, EffectsDisplayConfig.damageNumberPop());
        scatter(info, entityId);
        addDamageInfo(info);
        if (key != null) {
            mergeSlots.put(key, info);
        }
    }

    private void scatter(DamageInfo info, int entityId) {
        Camera cam = KuvaFxDirector.camera();
        if (cam == null) {
            return;
        }
        Vector3f left = cam.getLeftVector();
        Vector3f up = cam.getUpVector();
        double a = (random.nextDouble() * 2.0D - 1.0D) * SPREAD;
        double b = (random.nextDouble() * 2.0D - 1.0D) * SPREAD;
        // 咬合时机身横过画面中央，数字出生在副手一侧，之后仍跟随世界坐标上浮。
        if (FirstPersonMelee.sawTarget(entityId)) {
            Minecraft mc = Minecraft.getMinecraft();
            Vec3d delta = info.position.subtract(cam.getPosition());
            Vector3f look = cam.getLookVector();
            double depth = delta.x * look.x() + delta.y * look.y() + delta.z * look.z();
            double side = delta.x * left.x() + delta.y * left.y() + delta.z * left.z();
            if (depth > 0 && Math.abs(side) < .4 * depth) {
                double sign = mc.player.getPrimaryHand() == EnumHandSide.RIGHT ? 1 : -1;
                double halfHeight = depth * Math.tan(Math.toRadians(mc.gameSettings.fovSetting * .5));
                boolean down = FirstPersonMelee.sawDownstroke();
                double gap = down && !info.isDot() ? .92 : .79;
                a = sign * halfHeight * gap - side + a * .30;
                // 下压时上一击还没淡完，两种数字分别往上下两侧让开。
                double height = delta.x * up.x() + delta.y * up.y() + delta.z * up.z();
                double row = info.isDot() ? (down ? -.25 : -.03) : (down ? .60 : .25);
                b = halfHeight * row - height + b * .30;
            }
        }
        info.offX = left.x() * a + up.x() * b;
        info.offY = left.y() * a + up.y() * b;
        info.offZ = left.z() * a + up.z() * b;
    }

    public void addDamageInfo(DamageInfo info) {
        if (info == null) {
            return;
        }
        if (damageInfos.size() >= MAX_DAMAGE_INFOS) {
            DamageInfo evicted = damageInfos.pollFirst();
            // 被挤掉的条目如果还占着合并槽位，一并释放，后续数字不会并进一条已经不显示的记录
            if (evicted != null && evicted.getMergeKey() != null) {
                mergeSlots.remove(evicted.getMergeKey(), evicted);
            }
        }
        damageInfos.addLast(info);
    }

    public void clientTickEnd() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) {
            clear();
            return;
        }
        if (++cleanupTimer >= CLEANUP_INTERVAL) {
            cleanupTimer = 0;
            cleanupExpired();
        }
    }

    private void cleanupExpired() {
        long now = now();
        if (!mergeSlots.isEmpty()) {
            mergeSlots.values().removeIf(info -> !info.canMergeAt(now));
        }
        if (damageInfos.isEmpty()) {
            return;
        }
        Iterator<DamageInfo> iterator = damageInfos.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().isExpired(now)) {
                iterator.remove();
            }
        }
    }

    public void renderAfterParticles(PoseStack poseStack) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != null && mc.world.isRemote) {
            renderDamageInfos(poseStack);
        }
    }

    /**
     * 画全部伤害数字。相机位置已由原版按 partialTick 插值，第三人称的镜头后移也处理好了
     */
    private void renderDamageInfos(PoseStack poseStack) {
        if (damageInfos.isEmpty() || MercyClient.hidesHud()) {
            return;
        }
        Camera camera = Camera.main();
        if (!camera.isInitialized()) {
            return;
        }
        long now = now();
        Vec3d cameraPos = camera.getPosition();
        Font font = Font.get();
        float yaw = -camera.getYRot();
        float pitch = camera.getXRot();

        // 先数一遍彩色数字，只有最新的 MAX_OUTLINED 个描边
        int colored = 0;
        for (DamageInfo info : damageInfos) {
            if (info.tier() >= DamageInfo.TIER_YELLOW) {
                colored++;
            }
        }
        int outlineFrom = colored - MAX_OUTLINED;

        RenderSystem.disableDepthTest();
        // 分两遍画：先全部的描边 / 阴影，冲掉批次再画正文。文字的渲染类型上传时按远近重排四边形，
        // 同一批里描边、阴影和正文谁先谁后说不准，正文会被压成零星几个点
        // 1.12.2：字是当场画的，图标每遍攒成一批，跟在这一遍的字后面画
        for (int pass = 0; pass < 2; pass++) {
            renderPass(poseStack, font, now, cameraPos, yaw, pitch, outlineFrom, pass == 0);
            flushIcons();
        }
        RenderSystem.enableDepthTest();
    }

    private void renderPass(PoseStack poseStack, Font font, long now,
                            Vec3d cameraPos, float yaw, float pitch, int outlineFrom, boolean back) {
        int coloredIndex = 0;
        float userScale = ModConfig.KUVA_LICH.damageNumberScale.get().floatValue();
        for (DamageInfo info : damageInfos) {
            int tier = info.tier();
            boolean isColored = tier >= DamageInfo.TIER_YELLOW;
            boolean outline = isColored && coloredIndex++ >= outlineFrom;
            float alpha = info.alphaAt(now);
            if (alpha < DamageInfo.MIN_ALPHA) {
                continue;
            }
            long age = info.ageMs(now);
            double rise = age * RISE_PER_MS;
            double x = info.position.x + info.offX - cameraPos.x;
            double y = info.position.y + info.offY - cameraPos.y + rise;
            double z = info.position.z + info.offZ - cameraPos.z;

            float scale = scaleOf(tier) * userScale;
            if (info.isDot()) {
                scale *= DOT_SCALE;
            } else if (info.pop) {
                scale *= popScaleAt(tier, age);
            }

            Layout layout = layoutOf(info.body(), font);
            if (info.width < 0) {
                info.width = layout.width;
            }
            renderOne(poseStack, font, info, layout, x, y, z, yaw, pitch, scale, alpha, outline, back);
        }
    }

    private void renderOne(PoseStack poseStack, Font font, DamageInfo info, Layout layout,
                           double x, double y, double z, float yaw, float pitch, float scale, float alpha,
                           boolean outline, boolean back) {
        int tier = info.tier();
        int rgb = colorOf(tier);
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        poseStack.pushPose();
        try {
            poseStack.translate(x, y, z);
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.scale(-scale, -scale, scale);
            Matrix4f mat = poseStack.last().pose();
            float x0 = -info.width / 2.0F;
            if (back) {
                if (outline) {
                    int oa = Mth.clamp((int) (alpha * OUTLINE_ALPHA * 255.0F), 0, 255);
                    int oc = (oa << 24) | outlineOf(tier);
                    for (int i = 0; i < OUT_DX.length; i++) {
                        drawLayout(layout, font, x0 + OUT_DX[i], OUT_DY[i], oc, true, mat);
                    }
                } else {
                    // 没描边的（白、蓝、紫）垫一层原版同款阴影（颜色 × 0.25，右下各偏一像素）压住背景
                    int sc = (a << 24) | ((rgb & 0xFCFCFC) >> 2);
                    drawLayout(layout, font, x0 + 1.0F, 1.0F, sc, true, mat);
                }
            } else {
                drawLayout(layout, font, x0, 0.0F, (a << 24) | rgb, false, mat);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static float scaleOf(int tier) {
        return switch (tier) {
            case DamageInfo.TIER_BLUE -> SCALE_BLUE;
            case DamageInfo.TIER_YELLOW -> SCALE_YELLOW;
            case DamageInfo.TIER_ORANGE -> SCALE_ORANGE;
            case DamageInfo.TIER_RED -> SCALE_RED;
            default -> SCALE_WHITE;
        };
    }

    /**
     * 弹出阶段的放大倍数：刚出现时是 1 + k，按 easeOutCubic 单调回落，满 100 ms 正好回到 1，中间不回弹
     */
    public static float popScaleAt(int tier, long ageMs) {
        if (ageMs >= POP_MS) {
            return 1.0F;
        }
        float t = Math.max(0.0F, ageMs / POP_MS);
        float inv = 1.0F - t;
        float easeOutCubic = 1.0F - inv * inv * inv;
        return 1.0F + popOf(tier) * (1.0F - easeOutCubic);
    }

    /** 调试命令用：让数字的时钟停在 {@code ms} 这一刻（小于 0 恢复走动），弹出过程能逐帧截图 */
    public static void devFreeze(long ms) {
        devFreezeMs = ms;
    }

    /** 数字用的时钟：平时就是演出时钟 */
    public static long now() {
        return devFreezeMs >= 0L ? devFreezeMs : KuvaFxDirector.clockMs();
    }

    private static float popOf(int tier) {
        return switch (tier) {
            case DamageInfo.TIER_YELLOW -> POP_YELLOW;
            case DamageInfo.TIER_ORANGE -> POP_ORANGE;
            case DamageInfo.TIER_RED -> POP_RED;
            default -> 0.0F;
        };
    }

    private static int colorOf(int tier) {
        return switch (tier) {
            case DamageInfo.TIER_BLUE -> BLUE;
            case DamageInfo.TIER_PURPLE -> PURPLE;
            case DamageInfo.TIER_YELLOW -> FxPalette.CRIT_Y;
            case DamageInfo.TIER_ORANGE -> FxPalette.CRIT_O;
            case DamageInfo.TIER_RED -> FxPalette.CRIT_R;
            default -> FxPalette.DMG_WHITE;
        };
    }

    private static int outlineOf(int tier) {
        return switch (tier) {
            case DamageInfo.TIER_ORANGE -> OUTLINE_ORANGE;
            case DamageInfo.TIER_RED -> OUTLINE_RED;
            default -> OUTLINE_YELLOW;
        };
    }

    public void clear() {
        damageInfos.clear();
        mergeSlots.clear();
        layouts.clear();
        cleanupTimer = 0;
    }

    // ==================== 1.12.2：图标贴图 ====================

    /**
     * 一串字形拆成文字段和图标。{@code plain} 时全部用 {@code color}（描边、阴影那一遍，同 1.20.1 的 {@code outline()}），
     * 否则带了颜色的段（护盾图标）用自己的 RGB、透明度跟着 {@code color}
     */
    private void drawLayout(Layout layout, Font font, float x, float y, int color, boolean plain, Matrix4f mat) {
        for (int i = 0; i < layout.size; i++) {
            int c = color;
            if (!plain && layout.rgb[i] >= 0) {
                c = (color & 0xFF000000) | layout.rgb[i];
            }
            float px = x + layout.offset[i];
            Icon icon = layout.icon[i];
            if (icon == null) {
                font.drawInBatch(layout.text[i], px, y, c, false, mat, null, Font.DisplayMode.SEE_THROUGH, 0, FULL_BRIGHT);
            } else {
                iconQuad(mat, px, y, icon, c);
            }
        }
    }

    private static void iconQuad(Matrix4f mat, float x, float y, Icon icon, int argb) {
        if (!ICON_BUFFER.building()) {
            ICON_BUFFER.begin(Mode.QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        }
        int a = argb >>> 24;
        int r = argb >> 16 & 0xFF;
        int g = argb >> 8 & 0xFF;
        int b = argb & 0xFF;
        float x1 = x + icon.width;
        float y1 = y + ICON_HEIGHT;
        ICON_BUFFER.vertex(mat, x, y, 0.0F).uv(icon.u0, icon.v0).color(r, g, b, a).endVertex();
        ICON_BUFFER.vertex(mat, x, y1, 0.0F).uv(icon.u0, icon.v1).color(r, g, b, a).endVertex();
        ICON_BUFFER.vertex(mat, x1, y1, 0.0F).uv(icon.u1, icon.v1).color(r, g, b, a).endVertex();
        ICON_BUFFER.vertex(mat, x1, y, 0.0F).uv(icon.u1, icon.v0).color(r, g, b, a).endVertex();
    }

    private static void flushIcons() {
        if (!ICON_BUFFER.building()) {
            return;
        }
        BufferBuilder.RenderedBuffer buffer = ICON_BUFFER.endOrDiscardIfEmpty();
        if (buffer == null) {
            return;
        }
        GlStateSnapshot state = ICON_STATE.enter();
        try {
            BufferUploader.draw(buffer);
        } finally {
            state.restore();
        }
    }

    private Layout layoutOf(FormattedCharSequence seq, Font font) {
        Layout layout = layouts.get(seq);
        if (layout == null) {
            layout = buildLayout(seq, font);
            layouts.put(seq, layout);
        }
        return layout;
    }

    private static Layout buildLayout(FormattedCharSequence seq, Font font) {
        Map<Integer, Icon> table = iconTable();
        List<String> texts = new ArrayList<>();
        List<Icon> pieceIcons = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        StringBuilder run = new StringBuilder();
        int[] runRgb = {-1};
        seq.accept((index, style, cp) -> {
            TextColor tc = style.getColor();
            int rgb = tc == null ? -1 : tc.getValue() & 0xFFFFFF;
            Icon icon = table.get(cp);
            if (icon != null || rgb != runRgb[0]) {
                if (run.length() > 0) {
                    texts.add(run.toString());
                    pieceIcons.add(null);
                    colors.add(runRgb[0]);
                    run.setLength(0);
                }
                runRgb[0] = rgb;
            }
            if (icon != null) {
                texts.add(null);
                pieceIcons.add(icon);
                colors.add(rgb);
            } else {
                run.appendCodePoint(cp);
            }
            return true;
        });
        if (run.length() > 0) {
            texts.add(run.toString());
            pieceIcons.add(null);
            colors.add(runRgb[0]);
        }
        Layout layout = new Layout(texts.size());
        float x = 0.0F;
        for (int i = 0; i < layout.size; i++) {
            layout.text[i] = texts.get(i);
            layout.icon[i] = pieceIcons.get(i);
            layout.rgb[i] = colors.get(i);
            layout.offset[i] = x;
            x += layout.icon[i] != null ? layout.icon[i].advance : font.width(layout.text[i]);
        }
        layout.width = Mth.ceil(x);
        return layout;
    }

    public static IResourceManagerReloadListener iconReloadListener() {
        return manager -> icons = null;
    }

    private static Map<Integer, Icon> iconTable() {
        Map<Integer, Icon> m = icons;
        if (m == null) {
            m = loadIcons();
            icons = m;
        }
        return m;
    }

    private static Map<Integer, Icon> loadIcons() {
        Map<Integer, Icon> out = new HashMap<>();
        try (IResource res = Minecraft.getMinecraft().getResourceManager().getResource(ICON_TABLE);
             Reader reader = new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8)) {
            JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
            float texW = root.get("width").getAsFloat();
            float texH = root.get("height").getAsFloat();
            for (JsonElement el : root.getAsJsonArray("icons")) {
                JsonObject o = el.getAsJsonObject();
                float u = o.get("u").getAsFloat();
                float v = o.get("v").getAsFloat();
                out.put(o.get("cp").getAsInt(), new Icon(u / texW, v / texH,
                        (u + o.get("w").getAsFloat()) / texW, (v + o.get("h").getAsFloat()) / texH,
                        o.get("width").getAsFloat(), o.get("advance").getAsFloat()));
            }
        } catch (Exception e) {
            LogUtil.error("读不了伤害数字的图标表，图标按原版字体画", e);
        }
        return out;
    }

    private static final class Icon {
        final float u0;
        final float v0;
        final float u1;
        final float v1;
        final float width;
        final float advance;

        Icon(float u0, float v0, float u1, float v1, float width, float advance) {
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
            this.width = width;
            this.advance = advance;
        }
    }

    private static final class Layout {
        final int size;
        final String[] text;
        final Icon[] icon;
        final int[] rgb;
        final float[] offset;
        int width;

        Layout(int size) {
            this.size = size;
            this.text = new String[size];
            this.icon = new Icon[size];
            this.rgb = new int[size];
            this.offset = new float[size];
        }
    }

    public int size() {
        return damageInfos.size();
    }
}
