package pers.roinflam.kuvalich.fabric.event.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.slf4j.Logger;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.client.CustomizeGuiOverlayEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiLayerEvent;
import pers.roinflam.kuvalich.client.KuvaHudLayers;
import pers.roinflam.kuvalich.mixin.client.hud.GuiHudAccessor;

import java.util.ArrayList;
import java.util.List;
import pers.roinflam.kuvalich.utils.KuvaIds;

/**
 * HUD 那几种事件和本模组 12 层在 Fabric 上的落点，由 {@code mixin/client/hud} 里的注入调过来。只在渲染线程用。
 * <p>
 * Fabric 没有分层的 HUD，层的 Pre 事件只能模拟：每帧开头把 Forge 的原版层名按 Forge 层表的先后各发一次 Pre，
 * 全放行就照常画原版；有一层被取消，就整段不画原版，自己补画聊天、字幕、Boss 条这三层里放行的，加上本模组各层。
 * 别的原版层没法单独画，这种时候一起不画（本模组会取消原版层的几个场合，放行的只有这三层）。
 * </p>
 */
public final class FabricHud {

    private static final Logger LOGGER = LogUtils.getLogger();

    // Forge 层表里原版层的先后（基准里导出的最终层表），模拟 Pre 时照这个发
    private static final String[] VANILLA_LAYERS = {
            "vignette", "spyglass", "helmet", "frostbite", "portal", "hotbar", "crosshair", "boss_event_progress",
            "player_health", "armor_level", "food_level", "air_level", "mount_health", "jump_bar", "experience_bar",
            "item_name", "sleep_fade", "potion_icons", "debug_text", "fps_graph", "record_overlay", "title_text",
            "subtitles", "scoreboard", "chat_panel", "player_list"};
    private static final ResourceLocation[] VANILLA_IDS = new ResourceLocation[VANILLA_LAYERS.length];
    private static final int BOSS = indexOf("boss_event_progress");
    private static final int SUBTITLES = indexOf("subtitles");
    private static final int CHAT = indexOf("chat_panel");

    private static final List<KuvaHudLayers.Layer> BELOW_ALL = new ArrayList<>();
    private static final List<KuvaHudLayers.Layer> BELOW_CHAT = new ArrayList<>();
    private static final List<KuvaHudLayers.Layer> ABOVE_ALL = new ArrayList<>();

    private static final boolean[] allowed = new boolean[VANILLA_LAYERS.length];
    private static float partialTick;
    private static boolean belowChatDrawn;

    private static boolean bossPosted;
    private static boolean bossCanceled;
    private static int bossIncrement;

    static {
        for (int i = 0; i < VANILLA_LAYERS.length; i++) {
            VANILLA_IDS[i] = KuvaIds.of("minecraft", VANILLA_LAYERS[i]);
        }
        for (KuvaHudLayers.Layer layer : KuvaHudLayers.all()) {
            switch (layer.anchor()) {
                case BELOW_ALL -> BELOW_ALL.add(layer);
                case BELOW_CHAT -> BELOW_CHAT.add(layer);
                case ABOVE_ALL -> ABOVE_ALL.add(layer);
            }
        }
    }

    private FabricHud() {
    }

    public static void init() {
        KuvaBus.provide(
                RenderGuiEvent.Pre.class,
                RenderGuiEvent.Post.class,
                RenderGuiLayerEvent.Pre.class,
                CustomizeGuiOverlayEvent.BossEventProgress.class,
                CustomizeGuiOverlayEvent.DebugText.class);
    }

    private static int indexOf(String path) {
        for (int i = 0; i < VANILLA_LAYERS.length; i++) {
            if (VANILLA_LAYERS[i].equals(path)) {
                return i;
            }
        }
        throw new IllegalArgumentException(path);
    }

    // ==================== Gui#render ====================

    /** {@code Gui#render} 开头。返回 true 时原版整段不画。 */
    public static boolean renderStart(Gui gui, GuiGraphics g, float pt) {
        partialTick = pt;
        belowChatDrawn = false;
        if (KuvaBus.hasListeners(GuiPre.class) && KuvaBus.post(new GuiPre(g)).isCanceled()) {
            return true;
        }
        if (!probeVanillaLayers()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean hideGui = mc.options.hideGui;
        drawLayers(BELOW_ALL, g, true);
        if (allowed[BOSS] && !hideGui) {
            gui.getBossOverlay().render(g);
        }
        if (allowed[SUBTITLES] && !hideGui) {
            ((GuiHudAccessor) gui).kuvalich$subtitleOverlay().render(g);
        }
        drawLayers(BELOW_CHAT, g, true);
        if (allowed[CHAT] && !hideGui) {
            RenderSystem.enableBlend();
            Window w = mc.getWindow();
            int mx = Mth.floor(mc.mouseHandler.xpos() * w.getGuiScaledWidth() / w.getScreenWidth());
            int my = Mth.floor(mc.mouseHandler.ypos() * w.getGuiScaledHeight() / w.getScreenHeight());
            gui.getChat().render(g, gui.getGuiTicks(), mx, my);
        }
        drawLayers(ABOVE_ALL, g, false);
        renderEnd(g);
        return true;
    }

    /** 屏幕宽高记下之后、暗角之前。 */
    public static void renderBelowAll(GuiGraphics g) {
        drawLayers(BELOW_ALL, g, true);
    }

    /** 聊天栏之前；按了 F1 时原版不画聊天，走不到这里，留给 {@link #renderAboveAll} 补。 */
    public static void renderBelowChat(GuiGraphics g) {
        belowChatDrawn = true;
        drawLayers(BELOW_CHAT, g, true);
    }

    public static void renderAboveAll(GuiGraphics g) {
        if (!belowChatDrawn) {
            drawLayers(BELOW_CHAT, g, true);
        }
        drawLayers(ABOVE_ALL, g, false);
        renderEnd(g);
    }

    private static void renderEnd(GuiGraphics g) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        if (KuvaBus.hasListeners(GuiPost.class)) {
            KuvaBus.post(new GuiPost(g));
        }
    }

    /** 原版各层的 Pre 都发一遍（Boss 条位置的统计靠它每帧清零）。返回有没有被取消的。 */
    private static boolean probeVanillaLayers() {
        if (!KuvaBus.hasListeners(LayerPre.class)) {
            return false;
        }
        boolean any = false;
        for (int i = 0; i < VANILLA_IDS.length; i++) {
            boolean ok = !KuvaBus.post(new LayerPre(VANILLA_IDS[i])).isCanceled();
            allowed[i] = ok;
            any |= !ok;
        }
        return any;
    }

    // 同 ForgeGui：一层出错只记日志，别的层照画
    private static void drawLayers(List<KuvaHudLayers.Layer> layers, GuiGraphics g, boolean vanillaNext) {
        if (layers.isEmpty()) {
            return;
        }
        boolean listened = KuvaBus.hasListeners(LayerPre.class);
        int w = g.guiWidth();
        int h = g.guiHeight();
        for (KuvaHudLayers.Layer layer : layers) {
            try {
                if (listened && KuvaBus.post(new LayerPre(layer.id())).isCanceled()) {
                    continue;
                }
                layer.painter().render(g, partialTick, w, h);
            } catch (Exception e) {
                LOGGER.error("Error rendering overlay '{}'", layer.id(), e);
            }
        }
        // 后面还有原版要画（暗角、聊天栏），它们默认这几个状态是好的，层里改了没还原的话会跟着歪
        if (vanillaNext) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    // ==================== Boss 条 ====================

    /** 每条 Boss 条画之前。返回 false 时这一条不画。 */
    public static boolean bossBar(GuiGraphics g, LerpingBossEvent boss, int y, int increment) {
        bossPosted = false;
        if (!KuvaBus.hasListeners(BossProgress.class)) {
            return true;
        }
        BossProgress e = KuvaBus.post(new BossProgress(g, boss, y, increment));
        bossPosted = true;
        bossCanceled = e.isCanceled();
        bossIncrement = e.getIncrement();
        return !bossCanceled;
    }

    public static boolean bossNameVisible() {
        return !bossPosted || !bossCanceled;
    }

    /** 下一条的 y。{@code vanillaNext} 是原版算出来的（当前 y 加 {@code vanillaIncrement}）。 */
    public static int bossNextY(int vanillaNext, int vanillaIncrement) {
        if (!bossPosted) {
            return vanillaNext;
        }
        bossPosted = false;
        return vanillaNext - vanillaIncrement + bossIncrement;
    }

    // ==================== F3 ====================

    public static List<String> debugLeft(GuiGraphics g, List<String> left) {
        if (!KuvaBus.hasListeners(DebugText.class)) {
            return left;
        }
        List<String> copy = new ArrayList<>(left);
        KuvaBus.post(new DebugText(g, copy));
        return copy;
    }

    // ==================== 事件 ====================

    static final class GuiPre extends RenderGuiEvent.Pre {
        private final GuiGraphics g;

        GuiPre(GuiGraphics g) {
            this.g = g;
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return g;
        }
    }

    static final class GuiPost extends RenderGuiEvent.Post {
        private final GuiGraphics g;

        GuiPost(GuiGraphics g) {
            this.g = g;
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return g;
        }
    }

    static final class LayerPre extends RenderGuiLayerEvent.Pre {
        private final ResourceLocation name;

        LayerPre(ResourceLocation name) {
            this.name = name;
        }

        @Override
        public ResourceLocation getName() {
            return name;
        }
    }

    static final class BossProgress extends CustomizeGuiOverlayEvent.BossEventProgress {
        private final GuiGraphics g;
        private final LerpingBossEvent boss;
        private final int y;
        private int increment;

        BossProgress(GuiGraphics g, LerpingBossEvent boss, int y, int increment) {
            this.g = g;
            this.boss = boss;
            this.y = y;
            this.increment = increment;
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return g;
        }

        @Override
        public LerpingBossEvent getBossEvent() {
            return boss;
        }

        @Override
        public int getY() {
            return y;
        }

        @Override
        public int getIncrement() {
            return increment;
        }

        @Override
        public void setIncrement(int increment) {
            this.increment = increment;
        }
    }

    static final class DebugText extends CustomizeGuiOverlayEvent.DebugText {
        private final GuiGraphics g;
        private final List<String> left;

        DebugText(GuiGraphics g, List<String> left) {
            this.g = g;
            this.left = left;
        }

        @Override
        public GuiGraphics getGuiGraphics() {
            return g;
        }

        @Override
        public List<String> getLeft() {
            return left;
        }
    }
}
