package pers.roinflam.kuvalich.worldgen;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.biome.Biome;
import net.minecraft.block.Block;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.guide.GuideConfigSnapshot;
import pers.roinflam.kuvalich.init.KuvaLichBlocks;

import java.util.ArrayList;
import java.util.List;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 两种矿石的生成规则：哪些群系生成、按配置造出来的放置特征。往群系里加由平台做。
 * <p>
 * 除末地外所有维度都生成（靠方块 tag 过滤，没有石头的维度自然不会生成）。
 * 实体不往任何群系的刷怪表里加：玄骸、奴仆、幼体都由各自的导演放。
 * {@code kuvaSlaveSpawnWeight} 等几项旧配置留着不删（老配置文件不报错），已经不读了。
 * </p>
 */
public final class KuvaOreGeneration {

    private static final TagKey<Biome> IS_END_TAG = TagKey.create(
            Registries.BIOME,
            KuvaIds.of("minecraft", "is_end")
    );

    private KuvaOreGeneration() {
    }

    /** 这个群系要不要加矿：末地不加（tag 和注册名双重判定）。 */
    public static boolean shouldGenerateIn(Holder<Biome> biome) {
        return !biome.is(IS_END_TAG) && !isEnd(biome);
    }

    /**
     * 按当前配置造放置特征，先安魂矿后经验矿，脉数为 0 的那种不造。
     * 每次调用都新造、都重新读配置，调用方每个群系调一次。
     */
    public static List<PlacedFeature> createOrePlacements() {
        List<PlacedFeature> out = new ArrayList<>(2);
        PlacedFeature requiem = requiemOre();
        if (requiem != null) {
            out.add(requiem);
        }
        PlacedFeature experience = experienceOre();
        if (experience != null) {
            out.add(experience);
        }
        return out;
    }

    /**
     * 读一项配置，并登记给冒险指南
     *
     * <p>这里的值只在服务端启动时读一次、烘焙进世界生成，热重载改 toml 要重启才生效。
     * 登记后指南显示的是这次启动实际用上的值，而不是热重载后还没生效的新值。</p>
     */
    private static <T> T pinned(ForgeConfigSpec.ConfigValue<T> spec) {
        T value = spec.get();
        GuideConfigSnapshot.pinStartupValue(spec, value);
        return value;
    }

    private static boolean isEnd(Holder<Biome> biome) {
        return biome.unwrapKey()
                .map(key -> {
                    String path = key.location().getPath();
                    return path.equals("the_end") || path.equals("end_barrens")
                            || path.equals("end_highlands") || path.equals("end_midlands")
                            || path.equals("small_end_islands");
                })
                .orElse(false);
    }

    private static PlacedFeature requiemOre() {
        int veinCount = pinned(ModConfig.ORE_GEN.requiemOreVeinCount);
        if (veinCount <= 0) return null;

        ConfiguredFeature<?, ?> configuredFeature = new ConfiguredFeature<>(Feature.ORE,
                new OreConfiguration(targets(KuvaLichBlocks.REQUIEM_ORE.get()),
                        pinned(ModConfig.ORE_GEN.requiemOreVeinSize), 0.0f));

        return placed(configuredFeature, veinCount, HeightRangePlacement.triangle(
                VerticalAnchor.absolute(pinned(ModConfig.ORE_GEN.requiemOreMinHeight)),
                VerticalAnchor.absolute(pinned(ModConfig.ORE_GEN.requiemOreMaxHeight))
        ));
    }

    private static PlacedFeature experienceOre() {
        int veinCount = pinned(ModConfig.ORE_GEN.experienceOreVeinCount);
        if (veinCount <= 0) return null;

        ConfiguredFeature<?, ?> configuredFeature = new ConfiguredFeature<>(Feature.ORE,
                new OreConfiguration(targets(KuvaLichBlocks.EXPERIENCE_ORE.get()),
                        pinned(ModConfig.ORE_GEN.experienceOreVeinSize), 0.0f));

        return placed(configuredFeature, veinCount, HeightRangePlacement.uniform(
                VerticalAnchor.absolute(pinned(ModConfig.ORE_GEN.experienceOreMinHeight)),
                VerticalAnchor.absolute(pinned(ModConfig.ORE_GEN.experienceOreMaxHeight))
        ));
    }

    private static List<OreConfiguration.TargetBlockState> targets(Block ore) {
        return Compat.listOf(
                OreConfiguration.target(new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES), ore.defaultBlockState()),
                OreConfiguration.target(new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES), ore.defaultBlockState())
        );
    }

    private static PlacedFeature placed(ConfiguredFeature<?, ?> feature, int veinCount, PlacementModifier height) {
        return new PlacedFeature(
                Holder.direct(feature),
                Compat.listOf(
                        CountPlacement.of(veinCount),
                        InSquarePlacement.spread(),
                        height,
                        BiomeFilter.biome()
                )
        );
    }
}
