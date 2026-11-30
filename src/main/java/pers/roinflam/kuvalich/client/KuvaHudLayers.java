package pers.roinflam.kuvalich.client;

import pers.roinflam.kuvalich.mc112.gui.GuiGraphics;
import net.minecraft.util.ResourceLocation;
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
import com.github.bsideup.jabel.Desugar;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 本模组的 12 层 HUD。
 * <p>
 * 表里的先后就是最终画的先后（同一锚点内从下往上），照 Forge 上实际的层表写死：
 * 谁压谁全看这个，平台入口按表登记，别按类名或别的顺序重排。
 * </p>
 */
public final class KuvaHudLayers {

    private static final List<Layer> ALL = Compat.listOf(
            new Layer(id("kuva_screen_fx"), Anchor.BELOW_ALL, KuvaScreenFx::render),
            new Layer(id("lich_edge_pulse"), Anchor.BELOW_ALL, LichEdgePulse::render),
            new Layer(id("thrall_marker"), Anchor.BELOW_ALL, ThrallMarkerOverlay::render),
            new Layer(MercyCamera.SHADE_ID, Anchor.BELOW_ALL, MercyCamera::renderShade),

            new Layer(MercyPrompt.OVERLAY_ID, Anchor.BELOW_CHAT, MercyPrompt::renderCard),
            new Layer(LarvlingTag.OVERLAY_ID, Anchor.BELOW_CHAT, LarvlingTag::render),
            new Layer(CommHud.OVERLAY_ID, Anchor.BELOW_CHAT, CommHud::renderOverlay),

            new Layer(RankUpBanner.OVERLAY_ID, Anchor.ABOVE_ALL, RankUpBanner::render),
            new Layer(MercyHud.OVERLAY_ID, Anchor.ABOVE_ALL, MercyHud::render),
            new Layer(MercyChoiceHud.OVERLAY_ID, Anchor.ABOVE_ALL, MercyChoiceHud::render),
            new Layer(NoticeHud.OVERLAY_ID, Anchor.ABOVE_ALL, NoticeHud::render),
            new Layer(id("requiem_decryption_hud"), Anchor.ABOVE_ALL, DecryptionHudOverlay::render));

    private KuvaHudLayers() {
    }

    public static List<Layer> all() {
        return ALL;
    }

    private static ResourceLocation id(String path) {
        return KuvaIds.of(Reference.MOD_ID, path);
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

    public @Desugar record Layer(ResourceLocation id, Anchor anchor, Painter painter) {
    }
}
