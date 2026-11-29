package pers.roinflam.kuvalich.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo.BiomeInfo;
import pers.roinflam.kuvalich.init.KuvaLichBiomeModifierSerializers;

/**
 * 往群系里加矿石的 NeoForge 入口；加哪些群系、加什么在 {@link KuvaOreGeneration}。
 * 放置特征按配置现造、以 {@code Holder.direct} 加进去，不进注册表。
 */
public class KuvaLichBiomeModifier implements BiomeModifier {

    public static final KuvaLichBiomeModifier INSTANCE = new KuvaLichBiomeModifier();

    public static final MapCodec<KuvaLichBiomeModifier> CODEC = MapCodec.unit(INSTANCE);

    private KuvaLichBiomeModifier() {}

    @Override
    public void modify(Holder<Biome> biome, Phase phase, BiomeInfo.Builder builder) {
        if (phase != Phase.ADD || !KuvaOreGeneration.shouldGenerateIn(biome)) {
            return;
        }
        for (PlacedFeature feature : KuvaOreGeneration.createOrePlacements()) {
            builder.getGenerationSettings().addFeature(GenerationStep.Decoration.UNDERGROUND_ORES, Holder.direct(feature));
        }
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return KuvaLichBiomeModifierSerializers.KUVALICH_MODIFIER_CODEC.get();
    }
}
