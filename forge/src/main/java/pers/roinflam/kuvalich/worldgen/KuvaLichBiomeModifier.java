package pers.roinflam.kuvalich.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo.BiomeInfo;
import pers.roinflam.kuvalich.init.KuvaLichBiomeModifierSerializers;

/**
 * 往群系里加矿石的 Forge 入口；加哪些群系、加什么在 {@link KuvaOreGeneration}。
 * 放置特征按配置现造、以 {@code Holder.direct} 加进去，不进注册表。
 */
public class KuvaLichBiomeModifier implements BiomeModifier {

    public static final KuvaLichBiomeModifier INSTANCE = new KuvaLichBiomeModifier();

    public static final Codec<KuvaLichBiomeModifier> CODEC = Codec.unit(INSTANCE);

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
    public Codec<? extends BiomeModifier> codec() {
        return KuvaLichBiomeModifierSerializers.KUVALICH_MODIFIER_CODEC.get();
    }
}
