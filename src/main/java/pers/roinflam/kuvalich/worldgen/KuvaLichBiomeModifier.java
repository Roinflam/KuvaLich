package pers.roinflam.kuvalich.worldgen;

import net.minecraft.block.state.pattern.BlockMatcher;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.fml.common.IWorldGenerator;

import java.util.List;
import java.util.Random;

/**
 * 往世界里放矿石的 Forge 入口；放在哪些群系、放什么在 {@link KuvaOreGeneration}。
 * <p>
 * 1.12.2 没有群系修改器，改成世界生成器：每个区块装饰时按放法逐脉放，每一脉落点的群系不对就跳过
 * （对应 1.20.1 放置特征里的群系过滤）。放法在开服时按配置烘一次，之后不变。
 * </p>
 */
public final class KuvaLichBiomeModifier implements IWorldGenerator {

    public static final KuvaLichBiomeModifier INSTANCE = new KuvaLichBiomeModifier();

    private volatile List<KuvaOreGeneration.OrePlacement> placements;

    private KuvaLichBiomeModifier() {}

    /** 开服时调：按当前配置重新烘放法 */
    public void bake() {
        placements = KuvaOreGeneration.createOrePlacements();
    }

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator chunkGenerator,
                         IChunkProvider chunkProvider) {
        List<KuvaOreGeneration.OrePlacement> list = placements;
        if (list == null) {
            bake();
            list = placements;
        }
        for (KuvaOreGeneration.OrePlacement placement : list) {
            int count = placement.rollCount(random);
            WorldGenMinable feature = null;
            for (int i = 0; i < count; i++) {
                // 原版 WorldGenMinable 自己会再往 +8 偏，落点取区块内即可
                BlockPos pos = new BlockPos(chunkX * 16 + random.nextInt(16), placement.rollY(random),
                        chunkZ * 16 + random.nextInt(16));
                if (!KuvaOreGeneration.shouldGenerateIn(world.getBiome(pos))) {
                    continue;
                }
                if (feature == null) {
                    feature = new WorldGenMinable(placement.state, placement.veinSize, BlockMatcher.forBlock(Blocks.STONE));
                }
                feature.generate(world, random, pos);
            }
        }
    }
}
