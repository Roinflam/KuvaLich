package pers.roinflam.kuvalich.fabric.event.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.client.CustomizeGuiOverlayEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiLayerEvent;
import pers.roinflam.kuvalich.client.KuvaHudLayers;
import pers.roinflam.kuvalich.mixin.client.hud.GuiHudAccessor;

import java.util.ArrayList;
import java.util.List;

/**
 * HUD 那几种事件和本模组 12 层在 Fabric 上的落点，由 {@code mixin/client/hud} 里的注入调过来。只在渲染线程用。
 * <p>
 * 本模组的层照 NeoForge 的三个锚点各自插进原版的 {@code LayeredDraw}：最前面、聊天层前面、最后面，一层占一格，
 * 层与层之间的 z 间隔和 NeoForge 一样。
 * Fabric 没有带名字的 HUD 层，层的 Pre 事件只能模拟：每帧开头把 NeoForge 的原版层名按它的层表先后各发一次 Pre，
 * 全放行就照常画原版；有一层被取消，就整段不画原版，自己补画首领条、聊天、字幕这三层里放行的，加上本模组各层。
 * 别的原版层没法单独画，这种时候一起不画（本模组会取消原版层的几个场合，放行的只有这三层）。
 * </p>
 */
public final class FabricHud {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final ResourceLocation[] VANILLA_IDS =
            KuvaHudLayers.Vanilla.ORDER.toArray(new ResourceLocation[0]);
    private static final int BOSS = KuvaHudLayers.Vanilla.ORDER.indexOf(KuvaHudLayers.Vanilla.BOSS_BAR);
    private static final int SUBTITLES = KuvaHudLayers.Vanilla.ORDER.indexOf(KuvaHudLayers.Vanilla.SUBTITLES);
    private static final int CHAT = KuvaHudLayers.Vanilla.ORDER.indexOf(KuvaHudLayers.Vanilla.CHAT);

    private static final List<KuvaHudLayers.Layer> BELOW_ALL = new ArrayList<>();
    private static final List<KuvaHudLayers.Layer> BELOW_CHAT = new ArrayList<>();
    private static final List<KuvaHudLayers.Layer> ABOVE_ALL = new ArrayList<>();

    private static final boolean[] allowed = new boolean[VANILLA_IDS.length];
    private static float partialTick;
    private static boolean belowChatDrawn;

    private static boolean bossPosted;
    private static boolean bossCanceled;
    private static int bossIncrement;

    static {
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

    /** {@code Gui} 构造器里，层表刚建出来、原版还没往里加的时候。 */
    public static void addBelowAll(LayeredDraw layers) {
        for (KuvaHudLayers.Layer layer : BELOW_ALL) {
            layers.add((g, d) -> drawLayer(layer, g, true));
        }
    }

    /** 原版往第二组里加聊天层之前。按了 F1 时这一组整个不画，留给 {@link #addAboveAll} 的第一层补。 */
    public static void addBelowChat(LayeredDraw group) {
        for (KuvaHudLayers.Layer layer : BELOW_CHAT) {
            group.add((g, d) -> {
                belowChatDrawn = true;
                drawLayer(layer, g, true);
            });
        }
    }

    /** {@code Gui} 构造器末尾，原版的层都加完之后。 */
    public static void addAboveAll(LayeredDraw layers) {
        boolean first = true;
        for (KuvaHudLayers.Layer layer : ABOVE_ALL) {
            boolean catchUp = first;
            first = false;
            layers.add((g, d) -> {
                if (catchUp && !belowChatDrawn) {
                    belowChatDrawn = true;
                    for (KuvaHudLayers.Layer below : BELOW_CHAT) {
                        drawLayer(below, g, false);
                    }
                }
                drawLayer(layer, g, false);
            });
        }
    }

    // ==================== Gui#render ====================

    /** {@code Gui#render} 开头。返回 true 时原版整段不画。 */
    public static boolean renderStart(Gui gui, GuiGraphics g, DeltaTracker deltaTracker) {
        partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        belowChatDrawn = false;
        if (KuvaBus.hasListeners(GuiPre.class) && KuvaBus.post(new GuiPre(g)).isCanceled()) {
            return true;
        }
        if (!probeVanillaLayers()) {
            return false;
        }
        boolean hideGui = Minecraft.getInstance().options.hideGui;
        // 照原版 Gui#render 和 LayeredDraw：开深度测试，每画一层往上抬一格
        RenderSystem.enableDepthTest();
        g.pose().pushPose();
        for (KuvaHudLayers.Layer layer : BELOW_ALL) {
            drawLayer(layer, g, true);
            nextLayer(g);
        }
        if (allowed[BOSS] && !hideGui) {
            gui.getBossOverlay().render(g);
            nextLayer(g);
        }
        for (KuvaHudLayers.Layer layer : BELOW_CHAT) {
            drawLayer(layer, g, true);
            nextLayer(g);
        }
        if (allowed[CHAT] && !hideGui) {
            ((GuiHudAccessor) gui).kuvalich$renderChat(g, deltaTracker);
            nextLayer(g);
        }
        if (allowed[SUBTITLES] && !hideGui) {
            ((GuiHudAccessor) gui).kuvalich$subtitleOverlay().render(g);
            nextLayer(g);
        }
        for (KuvaHudLayers.Layer layer : ABOVE_ALL) {
            drawLayer(layer, g, false);
            nextLayer(g);
        }
        g.pose().popPose();
        RenderSystem.disableDepthTest();
        renderEnd(g);
        return true;
    }

    private static void nextLayer(GuiGraphics g) {
        g.pose().translate(0.0F, 0.0F, LayeredDraw.Z_SEPARATION);
    }

    /** {@code Gui#render} 末尾，Fabric API 的 HUD 回调之后。 */
    public static void renderEnd(GuiGraphics g) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        if (KuvaBus.hasListeners(GuiPost.class)) {
            KuvaBus.post(new GuiPost(g));
        }
    }

    /** 原版各层的 Pre 都发一遍（首领条位置的统计靠它每帧清零）。返回有没有被取消的。 */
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

    // 层自己出错由 KuvaHudLayers 兜住，这里兜的是监听 Pre 的
    private static void drawLayer(KuvaHudLayers.Layer layer, GuiGraphics g, boolean vanillaNext) {
        try {
            if (KuvaBus.hasListeners(LayerPre.class) && KuvaBus.post(new LayerPre(layer.id())).isCanceled()) {
                return;
            }
            layer.painter().render(g, partialTick, g.guiWidth(), g.guiHeight());
        } catch (Exception e) {
            LOGGER.error("Error rendering overlay '{}'", layer.id(), e);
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
