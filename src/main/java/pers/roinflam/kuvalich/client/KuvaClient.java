package pers.roinflam.kuvalich.client;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.color.IItemColor;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import pers.roinflam.kuvalich.client.comm.CommShaders;
import pers.roinflam.kuvalich.client.fx.KuvaParticleProviders;
import pers.roinflam.kuvalich.client.gui.guide.GuideLookup;
import pers.roinflam.kuvalich.client.gui.guide.GuideReloadListener;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.client.mercy.ParazonLayer;
import pers.roinflam.kuvalich.client.renderer.damage.DamageRenderer;
import pers.roinflam.kuvalich.client.sound.SoundRanges;
import pers.roinflam.kuvalich.client.tooltip.ClientTooltipComponent;
import pers.roinflam.kuvalich.client.tooltip.KuvaTooltipCoordinator;
import pers.roinflam.kuvalich.client.tooltip.TooltipTakeover;
import pers.roinflam.kuvalich.client.tooltip.card.HoverCardController;
import pers.roinflam.kuvalich.mc112.geo.GeoItem;
import pers.roinflam.kuvalich.mc112.gui.TooltipComponent;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 客户端启动时的各项登记，平台入口在各自的时机调。
 * <p>
 * 每个方法里的先后照 Forge 上原来各监听的实际先后写死（重载监听的先后决定谁先失效、谁先重建，
 * 着色器的先后决定回调的先后），别按类名重排。
 * </p>
 */
public final class KuvaClient {

    private KuvaClient() {
    }

    /** 客户端设置，在主线程上调一次。 */
    public static void setup() {
        // 1.12.2：没有组件工厂的登记事件，在这里登记；TooltipTakeover 要赶在加载完成的总线核对之前
        tooltipFactories(TooltipTakeover::register);
        MercyClient.installAnimHooks();
        KuvaClientHooks.install();
        EphemeraIconSetup.registerItemProperties();
        ClientSetup.setup();
    }

    /** 配置文件加载、重载、卸载之后，接在两端共用的那些配置监听后面。 */
    public static void onConfigEvent() {
        ClientSetup.onConfigReload();
    }

    public static void reloadListeners(BiConsumer<ResourceLocation, IResourceManagerReloadListener> sink) {
        // 1.20.1 粒子贴图由粒子引擎自己的重载监听拼，比模组登记的都早
        sink.accept(id("particle_sprites"), KuvaParticleProviders.reloadListener());
        sink.accept(id("hover_card"), HoverCardController.reloadListener());
        sink.accept(id("parazon"), ParazonLayer.reloadListener());
        sink.accept(id("guide"), new GuideReloadListener());
        sink.accept(id("comm_shaders"), CommShaders.reloadListener());
        sink.accept(id("sound_ranges"), SoundRanges.reloadListener());
        sink.accept(id("damage_icons"), DamageRenderer.iconReloadListener());
    }

    public static void tooltipFactories(TooltipSink sink) {
        KuvaTooltipCoordinator.registerTooltipFactories(sink);
        GuideLookup.registerTooltipFactories(sink);
    }

    public static void itemColors(ItemColorSink sink) {
        EphemeraIconSetup.registerItemColors(sink);
    }

    /**
     * 1.12.2：物品模型要逐个指定。本模组的物品都用 {@code models/item/<名字>.json}；
     * 有 GeckoLib 渲染器的两个由 {@code GeoItemModels} 自己登记，这里跳过。在 {@code ModelRegistryEvent} 里调。
     */
    public static void itemModels() {
        for (Item item : ForgeRegistries.ITEMS) {
            ResourceLocation id = item.getRegistryName();
            if (id == null || !Reference.MOD_ID.equals(id.getResourceDomain())) {
                continue;
            }
            if (item instanceof GeoItem && ((GeoItem) item).rendererClassName() != null) {
                continue;
            }
            ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(id, "inventory"));
        }
    }

    /** 每个玩家渲染器（宽臂、细臂两种）各调一次。 */
    public static void addPlayerLayers(RenderPlayer renderer, boolean slim,
                                       Consumer<LayerRenderer<AbstractClientPlayer>> sink) {
        sink.accept(new ParazonLayer(renderer, slim));
    }

    private static ResourceLocation id(String path) {
        return KuvaIds.of(Reference.MOD_ID, path);
    }

    @FunctionalInterface
    public interface TooltipSink {
        <T extends TooltipComponent> void register(Class<T> type,
                                                   Function<? super T, ? extends ClientTooltipComponent> factory);
    }

    @FunctionalInterface
    public interface ItemColorSink {
        void register(IItemColor color, Item... items);
    }
}
