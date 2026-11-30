package pers.roinflam.kuvalich.client.gui.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiSubtitleOverlay;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL11;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiEvent;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiLayerEvent;
import pers.roinflam.kuvalich.client.KuvaHudLayers;
import pers.roinflam.kuvalich.client.gui.guide.GuideScreen;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.PoseStack;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.render.GlPreset;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;
import pers.roinflam.kuvalich.mc112.util.Reflect;
import pers.roinflam.kuvalich.utils.KuvaIds;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 处决运镜时藏 HUD。1.12.2 的标题、物品名、计分板、唱片字没有自己的层，按层取消藏不干净，
 * 所以整个 HUD 取消，再补画字幕、聊天栏和本模组的各层。补画的每一层照样先发层事件，留不留还是看
 * {@link MercyClient#HUD_ALLOW}；别的模组的 HUD 一并藏掉。
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public final class WholeHudHide {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");

    private static final ResourceLocation CHAT = KuvaIds.of("minecraft", "chat_panel");
    private static final ResourceLocation SUBTITLES = KuvaIds.of("minecraft", "subtitles");

    // 原版 renderChat 之前设的：普通混合（目标 alpha 写 0）、关 alpha 测试
    private static final GlPreset CHAT_STATE = GlPresets.spec().blend(true)
            .blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO).alphaTest(false);

    private static final Set<ResourceLocation> FAILED = new HashSet<>();
    private static Field subtitleField;
    private static boolean subtitleFieldMissing;

    private WholeHudHide() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH, order = 1)
    public static void onHudPre(RenderGuiEvent.Pre event) {
        if (!MercyClient.hidesHud()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        // 指南换了界面倍数要等整个 HUD 的 Post 换回来，取消了就收不到
        if (mc.currentScreen instanceof GuideScreen) {
            return;
        }
        event.setCanceled(true);
        paint(event.getGuiGraphics(), mc);
    }

    private static void paint(GuiGraphics g, Minecraft mc) {
        ScaledResolution res = new ScaledResolution(mc);
        int width = res.getScaledWidth();
        int height = res.getScaledHeight();
        // 1.12.2：事件里不带这一帧的插值，取计时器的（暂停时和原版传给 HUD 的略有出入）
        float partialTick = mc.getRenderPartialTicks();
        List<KuvaHudLayers.Layer> layers = KuvaHudLayers.all();

        paintLayers(g, layers, KuvaHudLayers.Anchor.BELOW_ALL, partialTick, width, height);
        if (allowed(SUBTITLES)) {
            guarded(g, SUBTITLES, () -> drawSubtitles(mc, res));
        }
        paintLayers(g, layers, KuvaHudLayers.Anchor.BELOW_CHAT, partialTick, width, height);
        if (allowed(CHAT)) {
            guarded(g, CHAT, () -> drawChat(g, mc, height));
        }
        paintLayers(g, layers, KuvaHudLayers.Anchor.ABOVE_ALL, partialTick, width, height);
    }

    private static void paintLayers(GuiGraphics g, List<KuvaHudLayers.Layer> layers, KuvaHudLayers.Anchor anchor,
                                    float partialTick, int width, int height) {
        for (KuvaHudLayers.Layer layer : layers) {
            if (layer.anchor() != anchor || !allowed(layer.id())) {
                continue;
            }
            guarded(g, layer.id(), () -> {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                layer.painter().render(g, partialTick, width, height);
            });
        }
    }

    private static void guarded(GuiGraphics g, ResourceLocation id, Runnable body) {
        g.flush();
        GlStateSnapshot saved = GlPresets.capture();
        g.pose().pushPose();
        try {
            body.run();
            g.flush();
        } catch (RuntimeException ex) {
            if (FAILED.add(id)) {
                LOGGER.error("藏 HUD 时补画 {} 出错，之后同样的错不再记", id, ex);
            }
        } finally {
            g.pose().popPose();
            saved.restore();
        }
    }

    private static boolean allowed(ResourceLocation id) {
        return !KuvaBus.post(new LayerPre(id)).isCanceled();
    }

    // 1.12.2：别的模组在聊天栏事件里挪的位置这里不认，固定在原版的 (0, 高 - 48)
    private static void drawChat(GuiGraphics g, Minecraft mc, int height) {
        GuiIngame gui = mc.ingameGUI;
        GlStateSnapshot s = CHAT_STATE.enter();
        g.pose().pushPose();
        g.pose().translate(0.0F, height - 48.0F, 0.0F);
        PoseStack.glPush(g.pose().last().pose());
        try {
            gui.getChatGUI().drawChat(gui.getUpdateCounter());
        } finally {
            PoseStack.glPop();
            g.pose().popPose();
            s.restore();
        }
    }

    private static void drawSubtitles(Minecraft mc, ScaledResolution res) {
        GuiSubtitleOverlay overlay = subtitles(mc.ingameGUI);
        if (overlay != null) {
            overlay.renderSubtitles(res);
        }
    }

    private static GuiSubtitleOverlay subtitles(GuiIngame gui) {
        if (subtitleField == null && !subtitleFieldMissing) {
            subtitleField = Reflect.fieldOrNull(GuiIngame.class, "overlaySubtitle", "field_184049_t");
            subtitleFieldMissing = subtitleField == null;
            if (subtitleFieldMissing) {
                LOGGER.warn("找不到原版字幕层，藏 HUD 时不补画字幕");
            }
        }
        return subtitleField == null ? null : Reflect.get(subtitleField, gui);
    }

    private static final class LayerPre extends RenderGuiLayerEvent.Pre {
        private final ResourceLocation name;

        LayerPre(ResourceLocation name) {
            this.name = name;
        }

        @Override
        public ResourceLocation getName() {
            return name;
        }
    }
}
