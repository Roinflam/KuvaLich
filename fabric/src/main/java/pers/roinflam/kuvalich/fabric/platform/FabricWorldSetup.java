package pers.roinflam.kuvalich.fabric.platform;

import com.mojang.serialization.Lifecycle;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.registry.DynamicRegistrySetupCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.init.KuvaAttributes;
import pers.roinflam.kuvalich.init.KuvaSpawnRules;
import pers.roinflam.kuvalich.mixin.logic.spawn.SpawnPlacementsInvoker;
import pers.roinflam.kuvalich.platform.SpawnRuleSink;
import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.worldgen.KuvaOreGeneration;

import java.util.ArrayList;
import java.util.List;

/** 实体属性、刷怪规则、命令、矿石生成、标签补充包在 Fabric 上的登记，主入口在内容注册完之后调一次。 */
public final class FabricWorldSetup {

    private static boolean installed;
    private static volatile List<ResourceKey<PlacedFeature>> oreKeys = List.of();

    private FabricWorldSetup() {
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;

        KuvaAttributes.forEach(FabricDefaultAttributeRegistry::register);
        KuvaSpawnRules.register(new SpawnRuleSink() {
            @Override
            @SuppressWarnings("unchecked")
            public <T extends Entity> void register(EntityType<T> type, SpawnPlacements.Type placement,
                                                    Heightmap.Types heightmap,
                                                    SpawnPlacements.SpawnPredicate<T> predicate) {
                // 本模组登记的都是生物；原版签名要 Mob，这里只是泛型上转一下
                SpawnPlacementsInvoker.kuvalich$register((EntityType<Mob>) (EntityType<?>) type, placement, heightmap,
                        (SpawnPlacements.SpawnPredicate<Mob>) (SpawnPlacements.SpawnPredicate<?>) predicate);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                KuvaBus.post(new RegisterCommandsEvent(dispatcher, selection, buildContext)));
        KuvaBus.provide(RegisterCommandsEvent.class);

        installOres();
        installTagPack();
    }

    /*
     * Forge 版按配置现造放置特征、以 Holder.direct 加进群系；Fabric 的群系修改只认注册表里的键，
     * 所以每次加载世界生成注册表时（读数据包之前）把这次按配置造出来的几项注册进去，群系修改再按键去加。
     * 键只在这一次加载里有效，不进存档。
     */
    private static void installOres() {
        DynamicRegistrySetupCallback.EVENT.register(view ->
                view.getOptional(Registries.PLACED_FEATURE).ifPresent(FabricWorldSetup::registerOres));
        BiomeModifications.create(new ResourceLocation(Reference.MOD_ID, "ores"))
                .add(ModificationPhase.ADDITIONS,
                        selection -> KuvaOreGeneration.shouldGenerateIn(selection.getBiomeRegistryEntry()),
                        (selection, modification) -> {
                            for (ResourceKey<PlacedFeature> key : oreKeys) {
                                modification.getGenerationSettings()
                                        .addFeature(GenerationStep.Decoration.UNDERGROUND_ORES, key);
                            }
                        });
    }

    private static void registerOres(Registry<PlacedFeature> registry) {
        List<PlacedFeature> features = KuvaOreGeneration.createOrePlacements();
        List<ResourceKey<PlacedFeature>> keys = new ArrayList<>(features.size());
        for (int i = 0; i < features.size(); i++) {
            ResourceKey<PlacedFeature> key = ResourceKey.create(Registries.PLACED_FEATURE,
                    new ResourceLocation(Reference.MOD_ID, "configured_ore_" + i));
            ((WritableRegistry<PlacedFeature>) registry).register(key, features.get(i), Lifecycle.stable());
            keys.add(key);
        }
        oreKeys = List.copyOf(keys);
    }

    /*
     * 挖矿倍率认的矿石标签要在 Fabric 上再并进 #c:ores。同一个 jar 里放不下两份同路径的标签文件（common 那份会和它撞），
     * 所以放进模组自带的一个常开数据包里，按 replace:false 合并。
     */
    private static void installTagPack() {
        FabricLoader.getInstance().getModContainer(Reference.MOD_ID).ifPresent(container ->
                ResourceManagerHelper.registerBuiltinResourcePack(
                        new ResourceLocation(Reference.MOD_ID, "fabric_tags"), container,
                        Component.literal("Kuva Lich Fabric Tags"), ResourcePackActivationType.ALWAYS_ENABLED));
    }
}
