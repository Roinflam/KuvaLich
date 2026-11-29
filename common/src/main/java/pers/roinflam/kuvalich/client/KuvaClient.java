package pers.roinflam.kuvalich.client;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.level.ItemLike;
import pers.roinflam.kuvalich.client.comm.CommShaders;
import pers.roinflam.kuvalich.client.fx.KuvaParticleProviders;
import pers.roinflam.kuvalich.client.fx.KuvaParticleShaders;
import pers.roinflam.kuvalich.client.gui.guide.GuideLookup;
import pers.roinflam.kuvalich.client.gui.guide.GuideReloadListener;
import pers.roinflam.kuvalich.client.mercy.MercyClient;
import pers.roinflam.kuvalich.client.mercy.ParazonLayer;
import pers.roinflam.kuvalich.client.tooltip.KuvaTooltipCoordinator;
import pers.roinflam.kuvalich.client.tooltip.card.HoverCardController;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.KuvaRegistries;
import pers.roinflam.kuvalich.utils.Reference;

import java.io.IOException;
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
        // 现取现用：没连着世界（主界面、配置阶段、断开以后）时本地玩家是空的，返回 null 让上层退回服务器或内置注册表，
        // 不用在登入登出时各设一遍，也不会留着上一个世界的注册表
        KuvaRegistries.setClientSource(() -> {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            return connection != null ? connection.registryAccess() : null;
        });
        MercyClient.installAnimHooks();
        KuvaClientHooks.install();
        EphemeraIconSetup.registerItemProperties();
        ClientSetup.setup();
    }

    /** 配置文件加载、重载、卸载之后，接在两端共用的那些配置监听后面。 */
    public static void onConfigEvent() {
        ClientSetup.onConfigReload();
    }

    public static void reloadListeners(BiConsumer<ResourceLocation, PreparableReloadListener> sink) {
        sink.accept(id("hover_card"), HoverCardController.reloadListener());
        sink.accept(id("parazon"), ParazonLayer.reloadListener());
        sink.accept(id("guide"), new GuideReloadListener());
    }

    public static void shaders(ShaderSink sink) {
        KuvaParticleShaders.registerShaders(sink);
        CommShaders.registerShaders(sink);
    }

    public static void tooltipFactories(TooltipSink sink) {
        KuvaTooltipCoordinator.registerTooltipFactories(sink);
        GuideLookup.registerTooltipFactories(sink);
    }

    /** 自制粒子的提供者（只给 {@code /particle} 调试用，演出里的粒子由脚本直接生成）。 */
    public static void particleProviders(ParticleSink sink) {
        KuvaParticleProviders.register(sink);
    }

    public static void itemColors(ItemColorSink sink) {
        EphemeraIconSetup.registerItemColors(sink);
    }

    /** 每个玩家渲染器（宽臂、细臂两种）各调一次。 */
    public static void addPlayerLayers(PlayerRenderer renderer, boolean slim,
                                       Consumer<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> sink) {
        sink.accept(new ParazonLayer(renderer, slim));
    }

    private static ResourceLocation id(String path) {
        return KuvaIds.of(Reference.MOD_ID, path);
    }

    @FunctionalInterface
    public interface ShaderSink {
        /** 建着色器并登记，建好、资源重载完成后交给 {@code onLoaded}；建失败抛出来，由调用方决定怎么退。 */
        void register(ResourceLocation name, VertexFormat format, Consumer<ShaderInstance> onLoaded) throws IOException;
    }

    @FunctionalInterface
    public interface TooltipSink {
        <T extends TooltipComponent> void register(Class<T> type,
                                                   Function<? super T, ? extends ClientTooltipComponent> factory);
    }

    @FunctionalInterface
    public interface ParticleSink {
        <T extends ParticleOptions> void registerSpriteSet(ParticleType<T> type,
                                                           Function<SpriteSet, ParticleProvider<T>> factory);
    }

    @FunctionalInterface
    public interface ItemColorSink {
        void register(ItemColor color, ItemLike... items);
    }
}
