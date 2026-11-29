package pers.roinflam.kuvalich.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.client.ClientPlayerNetworkEvent;
import pers.roinflam.kuvalich.client.comm.CommHud;
import pers.roinflam.kuvalich.client.fx.KuvaScreenFx;
import pers.roinflam.kuvalich.client.gui.hud.DecryptionHudOverlay;
import pers.roinflam.kuvalich.client.gui.hud.LichEdgePulse;
import pers.roinflam.kuvalich.client.gui.hud.NoticeHud;
import pers.roinflam.kuvalich.client.gui.hud.ThrallMarkerOverlay;
import pers.roinflam.kuvalich.client.larvling.LarvlingTag;
import pers.roinflam.kuvalich.client.mercy.MercyCamera;
import pers.roinflam.kuvalich.client.mercy.MercyChoiceHud;
import pers.roinflam.kuvalich.client.mercy.MercyHud;
import pers.roinflam.kuvalich.client.mercy.MercyPrompt;
import pers.roinflam.kuvalich.client.mercy.RankUpBanner;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.List;

/**
 * 本模组的 12 层 HUD。
 * <p>
 * 表里的先后就是最终画的先后（同一锚点内从下往上），照 Forge 上实际的层表写死：
 * 谁压谁全看这个，平台入口按表登记，别按类名或别的顺序重排。
 * </p>
 */
public final class KuvaHudLayers {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final List<Layer> ALL = List.of(
            layer(id("kuva_screen_fx"), Anchor.BELOW_ALL, KuvaScreenFx::render),
            layer(id("lich_edge_pulse"), Anchor.BELOW_ALL, LichEdgePulse::render),
            layer(id("thrall_marker"), Anchor.BELOW_ALL, ThrallMarkerOverlay::render),
            layer(MercyCamera.SHADE_ID, Anchor.BELOW_ALL, MercyCamera::renderShade),

            layer(MercyPrompt.OVERLAY_ID, Anchor.BELOW_CHAT, MercyPrompt::renderCard),
            layer(LarvlingTag.OVERLAY_ID, Anchor.BELOW_CHAT, LarvlingTag::render),
            layer(CommHud.OVERLAY_ID, Anchor.BELOW_CHAT, CommHud::renderOverlay),

            layer(RankUpBanner.OVERLAY_ID, Anchor.ABOVE_ALL, RankUpBanner::render),
            layer(MercyHud.OVERLAY_ID, Anchor.ABOVE_ALL, MercyHud::render),
            layer(MercyChoiceHud.OVERLAY_ID, Anchor.ABOVE_ALL, MercyChoiceHud::render),
            layer(NoticeHud.OVERLAY_ID, Anchor.ABOVE_ALL, NoticeHud::render),
            layer(id("requiem_decryption_hud"), Anchor.ABOVE_ALL, DecryptionHudOverlay::render));

    private KuvaHudLayers() {
    }

    public static List<Layer> all() {
        return ALL;
    }

    private static Layer layer(ResourceLocation id, Anchor anchor, Painter painter) {
        return new Layer(id, anchor, new Guarded(id, painter));
    }

    private static ResourceLocation id(String path) {
        return KuvaIds.of(Reference.MOD_ID, path);
    }

    // 1.21.1 原版层的名字和先后（NeoForge 的 VanillaGuiLayers，按 Gui 构造器里登记的顺序）。按名字放行、隐藏原版层的地方
    // 和 Fabric 模拟发层事件都从这里取，两端发出的层名序列才一样。单独一个类，取这几个名字不会把外面那张层表连带建出来
    public static final class Vanilla {
        public static final ResourceLocation CHAT = vanilla("chat");
        public static final ResourceLocation SUBTITLES = vanilla("subtitle_overlay");
        public static final ResourceLocation BOSS_BAR = vanilla("boss_overlay");

        public static final List<ResourceLocation> ORDER = List.of(
                vanilla("camera_overlays"), vanilla("crosshair"), vanilla("hotbar"), vanilla("jump_meter"),
                vanilla("experience_bar"), vanilla("player_health"), vanilla("armor_level"), vanilla("food_level"),
                vanilla("vehicle_health"), vanilla("air_level"), vanilla("selected_item_name"),
                vanilla("spectator_tooltip"), vanilla("experience_level"), vanilla("effects"), BOSS_BAR,
                vanilla("sleep_overlay"), vanilla("demo_overlay"), vanilla("debug_overlay"),
                vanilla("scoreboard_sidebar"), vanilla("overlay_message"), vanilla("title"), CHAT,
                vanilla("tab_list"), SUBTITLES, vanilla("saving_indicator"));

        private Vanilla() {
        }

        private static ResourceLocation vanilla(String path) {
            return KuvaIds.of("minecraft", path);
        }
    }

    // 单独一个类：订阅清单登记时不去初始化外面那张层表（层表一建就会加载各层的类）
    @EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
    public static final class HudLayerReset {
        private HudLayerReset() {
        }

        /** 重新进世界时把出过错停掉的层放回来 */
        @SubscribeEvent
        public static void onHudLayersLogin(ClientPlayerNetworkEvent.LoggingIn event) {
            for (Layer layer : ALL) {
                ((Guarded) layer.painter()).failed = false;
            }
        }
    }

    // NeoForge 1.21.1 不再逐层兜异常，一层抛出去整个 HUD 都没了；这里自己兜住，出错的层记一次日志后停画，到下次进世界
    private static final class Guarded implements Painter {
        private final ResourceLocation id;
        private final Painter painter;
        private volatile boolean failed;

        Guarded(ResourceLocation id, Painter painter) {
            this.id = id;
            this.painter = painter;
        }

        @Override
        public void render(GuiGraphics graphics, float partialTick, int width, int height) {
            if (failed) {
                return;
            }
            try {
                painter.render(graphics, partialTick, width, height);
            } catch (RuntimeException | LinkageError e) {
                failed = true;
                LOGGER.error("Error rendering HUD layer '{}', disabled until next login", id, e);
            }
        }
    }

    public enum Anchor {
        /** 整张层表的最底下，比原版暗角还早画。 */
        BELOW_ALL,
        /** 原版 HUD 都画完、聊天栏之前。 */
        BELOW_CHAT,
        /** 最上面。 */
        ABOVE_ALL
    }

    @FunctionalInterface
    public interface Painter {
        void render(GuiGraphics graphics, float partialTick, int width, int height);
    }

    public record Layer(ResourceLocation id, Anchor anchor, Painter painter) {
    }
}
