package pers.roinflam.kuvalich.forge.forward.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.client.RenderGuiLayerEvent;
import pers.roinflam.kuvalich.client.KuvaHudLayers;
import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import pers.roinflam.kuvalich.mc112.gui.RenderSystem;
import pers.roinflam.kuvalich.mc112.render.GlPresets;
import pers.roinflam.kuvalich.mc112.render.GlStateSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 本模组的 HUD 层。1.12.2 没有层表，按锚点挂在原版 HUD 的几个时刻上画：
 * 整张表最底下 = 整个 HUD 的 Pre 发完之后，聊天栏之前 = 聊天栏那个事件里，最上面 = 整个 HUD 的 Post 发出去之前。
 * 每层画之前照样发一次层事件，被取消就跳过这一层。
 */
public final class HudLayerHost {

    private static final Logger LOGGER = LogManager.getLogger("kuvalich");

    private static List<KuvaHudLayers.Layer> belowAll = Collections.emptyList();
    private static List<KuvaHudLayers.Layer> belowChat = Collections.emptyList();
    private static List<KuvaHudLayers.Layer> aboveAll = Collections.emptyList();
    private static final Set<ResourceLocation> FAILED = new HashSet<>();
    private static boolean installed;

    private HudLayerHost() {
    }

    /** 表里的先后就是从下往上画的先后。 */
    public static synchronized void install(List<KuvaHudLayers.Layer> layers) {
        if (installed) {
            throw new IllegalStateException("HUD 层已经登记过了");
        }
        installed = true;
        List<KuvaHudLayers.Layer> below = new ArrayList<>();
        List<KuvaHudLayers.Layer> chat = new ArrayList<>();
        List<KuvaHudLayers.Layer> above = new ArrayList<>();
        for (KuvaHudLayers.Layer layer : layers) {
            switch (layer.anchor()) {
                case BELOW_ALL:
                    below.add(layer);
                    break;
                case BELOW_CHAT:
                    chat.add(layer);
                    break;
                default:
                    above.add(layer);
                    break;
            }
        }
        belowAll = below;
        belowChat = chat;
        aboveAll = above;

        // 排在转发之后：本模组和别的模组的 Pre 都发完、没被取消才画
        ClientForwarders.listen(RenderGameOverlayEvent.Pre.class, EventPriority.LOWEST, false, e -> {
            if (e.getType() == RenderGameOverlayEvent.ElementType.ALL) {
                paint(belowAll, e.getPartialTicks());
            }
        });
        // 聊天栏被取消不影响画在它下面的层
        ClientForwarders.listen(RenderGameOverlayEvent.Chat.class, EventPriority.LOWEST, true,
                e -> paint(belowChat, e.getPartialTicks()));
    }

    /** 由 {@link ClientForwarders} 在整个 HUD 的 Post 转发之前调（那时界面倍数还没被换走）。 */
    static void paintAboveAll(RenderGameOverlayEvent.Post e) {
        if (e.getType() == RenderGameOverlayEvent.ElementType.ALL) {
            paint(aboveAll, e.getPartialTicks());
        }
    }

    private static void paint(List<KuvaHudLayers.Layer> layers, float partialTick) {
        if (layers.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        // 现取：指南改界面倍数时事件里那份分辨率是旧的
        ScaledResolution res = new ScaledResolution(mc);
        int width = res.getScaledWidth();
        int height = res.getScaledHeight();
        GuiGraphics graphics = ClientForwarders.hudGraphics();
        for (KuvaHudLayers.Layer layer : layers) {
            if (KuvaBus.post(new OwnLayerPre(layer.id())).isCanceled()) {
                continue;
            }
            GlStateSnapshot saved = GlPresets.capture();
            graphics.pose().pushPose();
            try {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                layer.painter().render(graphics, partialTick, width, height);
                graphics.flush();
            } catch (RuntimeException ex) {
                if (FAILED.add(layer.id())) {
                    LOGGER.error("HUD 层 {} 画的时候出错，之后同样的错不再记", layer.id(), ex);
                }
            } finally {
                graphics.pose().popPose();
                saved.restore();
            }
        }
    }

    static final class OwnLayerPre extends RenderGuiLayerEvent.Pre {
        private final ResourceLocation name;

        OwnLayerPre(ResourceLocation name) {
            this.name = name;
        }

        @Override
        public ResourceLocation getName() {
            return name;
        }
    }
}
