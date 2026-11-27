package pers.roinflam.kuvalich.fabric.client;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import pers.roinflam.kuvalich.client.KuvaClient;
import pers.roinflam.kuvalich.client.KuvaKeyMappings;
import pers.roinflam.kuvalich.mixin.client.platform.PlayerModelAccessor;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * Forge 那边 MOD 总线上的几项客户端登记。HUD 各层由 {@code FabricHud} 自己按层表接，不在这里。
 */
public final class FabricClientSetup {

    private FabricClientSetup() {
    }

    public static void register() {
        KuvaClient.particleProviders(new KuvaClient.ParticleSink() {
            @Override
            public <T extends ParticleOptions> void registerSpriteSet(ParticleType<T> type,
                                                                      Function<SpriteSet, ParticleProvider<T>> factory) {
                ParticleFactoryRegistry.getInstance().register(type, factory::apply);
            }
        });

        KuvaClient.itemColors(ColorProviderRegistry.ITEM::register);

        KuvaKeyMappings.all().forEach(KeyBindingHelper::registerKeyBinding);

        CoreShaderRegistrationCallback.EVENT.register(context -> KuvaClient.shaders(context::register));

        // Forge 按组件的确切类查工厂，这里也只认确切类
        KuvaClient.tooltipFactories(new KuvaClient.TooltipSink() {
            @Override
            public <T extends TooltipComponent> void register(Class<T> type,
                                                              Function<? super T, ? extends ClientTooltipComponent> factory) {
                TooltipComponentCallback.EVENT.register(data -> data.getClass() == type ? factory.apply(type.cast(data)) : null);
            }
        });

        // Fabric 对没声明依赖的监听保持登记的先后，三个监听的先后照表
        ResourceManagerHelper resources = ResourceManagerHelper.get(PackType.CLIENT_RESOURCES);
        KuvaClient.reloadListeners((id, listener) -> resources.registerReloadListener(new NamedReloadListener(id, listener)));

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer player) {
                boolean slim = ((PlayerModelAccessor) (Object) player.getModel()).kuvalich$slim();
                KuvaClient.addPlayerLayers(player, slim, helper::register);
            }
        });
    }

    private record NamedReloadListener(ResourceLocation id, PreparableReloadListener delegate)
            implements IdentifiableResourceReloadListener {

        @Override
        public ResourceLocation getFabricId() {
            return id;
        }

        @Override
        public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager,
                                              ProfilerFiller prepareProfiler, ProfilerFiller applyProfiler,
                                              Executor backgroundExecutor, Executor gameExecutor) {
            return delegate.reload(barrier, manager, prepareProfiler, applyProfiler, backgroundExecutor, gameExecutor);
        }

        @Override
        public String getName() {
            return delegate.getName();
        }
    }
}
