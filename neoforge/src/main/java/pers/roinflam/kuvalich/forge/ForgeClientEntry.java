package pers.roinflam.kuvalich.forge;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import pers.roinflam.kuvalich.client.KuvaClient;
import pers.roinflam.kuvalich.client.gui.WeaponIcons;
import pers.roinflam.kuvalich.client.network.KuvaClientPackets;
import pers.roinflam.kuvalich.client.renderer.MeleeParts;
import pers.roinflam.kuvalich.client.KuvaHudLayers;
import pers.roinflam.kuvalich.client.KuvaKeyMappings;
import pers.roinflam.kuvalich.config.KuvaConfigs;
import pers.roinflam.kuvalich.forge.platform.ForgeClientPlatform;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.List;
import java.util.function.Function;

/**
 * NeoForge 客户端入口：MOD 总线上的客户端事件都在这里接，转给 {@link KuvaClient} 等通用的登记表。
 * 只在客户端由主类构造函数调 {@link #register}，专用服上不加载这个类。
 */
public final class ForgeClientEntry {

    private ForgeClientEntry() {
    }

    public static void register(IEventBus modBus) {
        // 配置在构造函数里登记、构造完才加载，这里设上就赶得上第一次加载
        KuvaConfigs.setClientListener((fileName, type) -> KuvaClient.onConfigEvent());
        modBus.register(ForgeClientEntry.class);
        KuvaClientPackets.register();
    }

    @SubscribeEvent
    public static void onAdditionalModels(ModelEvent.RegisterAdditional event) {
        WeaponIcons.registerModels(id -> event.register(ModelResourceLocation.standalone(id)));
        MeleeParts.registerModels(id -> event.register(ModelResourceLocation.standalone(id)));
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(KuvaClient::setup);
        LogUtil.debug("赤毒玄骸模组客户端设置完成");
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        KuvaClient.particleProviders(new KuvaClient.ParticleSink() {
            @Override
            public <T extends ParticleOptions> void registerSpriteSet(ParticleType<T> type,
                                                                      Function<SpriteSet, ParticleProvider<T>> factory) {
                event.registerSpriteSet(type, factory::apply);
            }
        });
    }

    @SubscribeEvent
    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        ForgeClientPlatform.captureMenuScreens(event);
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        KuvaClient.itemColors(event::register);
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        KuvaKeyMappings.all().forEach(event::register);
    }

    /**
     * 表里是最终从下往上的先后。{@code registerBelowAll} 每次插到整张层表最前面，所以这一组倒着登记；
     * 另两组按表的先后登记，插进去的位置就是表里的先后。
     */
    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        List<KuvaHudLayers.Layer> layers = KuvaHudLayers.all();
        for (int i = layers.size() - 1; i >= 0; i--) {
            KuvaHudLayers.Layer layer = layers.get(i);
            if (layer.anchor() == KuvaHudLayers.Anchor.BELOW_ALL) {
                event.registerBelowAll(id(layer), guiLayer(layer));
            }
        }
        for (KuvaHudLayers.Layer layer : layers) {
            switch (layer.anchor()) {
                case BELOW_CHAT -> event.registerBelow(KuvaHudLayers.Vanilla.CHAT, id(layer), guiLayer(layer));
                case ABOVE_ALL -> event.registerAboveAll(id(layer), guiLayer(layer));
                case BELOW_ALL -> {
                }
            }
        }
    }

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) {
        KuvaClient.shaders((name, format, onLoaded) -> event.registerShader(
                Services.client().createShader(event.getResourceProvider(), name, format), onLoaded));
    }

    @SubscribeEvent
    public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        KuvaClient.tooltipFactories(event::register);
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        KuvaClient.reloadListeners((id, listener) -> event.registerReloadListener(listener));
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)
                manager -> pers.roinflam.kuvalich.compat.tacz.client.KuvaGunMaterials.clear());
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            EntityRenderer<? extends Player> renderer = event.getSkin(skin);
            if (renderer instanceof PlayerRenderer player) {
                KuvaClient.addPlayerLayers(player, skin == PlayerSkin.Model.SLIM, player::addLayer);
            }
        }
    }

    // 表里应当全是本模组的 id，混进别的命名空间多半是写错了
    private static ResourceLocation id(KuvaHudLayers.Layer layer) {
        if (!Reference.MOD_ID.equals(layer.id().getNamespace())) {
            throw new IllegalArgumentException("HUD 层只能用本模组的命名空间：" + layer.id());
        }
        return layer.id();
    }

    private static LayeredDraw.Layer guiLayer(KuvaHudLayers.Layer layer) {
        KuvaHudLayers.Painter painter = layer.painter();
        return (graphics, delta) -> painter.render(graphics, delta.getGameTimeDeltaPartialTick(false),
                graphics.guiWidth(), graphics.guiHeight());
    }
}
