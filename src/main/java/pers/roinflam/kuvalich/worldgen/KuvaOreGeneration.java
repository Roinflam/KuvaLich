package pers.roinflam.kuvalich.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.guide.GuideConfigSnapshot;
import pers.roinflam.kuvalich.init.KuvaLichBlocks;
import pers.roinflam.kuvalich.mc112.config.ForgeConfigSpec;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 两种矿石的生成规则：哪些群系生成、按配置造出来的放置特征。往世界里放由平台做。
 * <p>
 * 除末地外所有维度都生成（只替换石头，没有石头的维度自然不会生成）。
 * 实体不往任何群系的刷怪表里加：玄骸、奴仆、幼体都由各自的导演放。
 * {@code kuvaSlaveSpawnWeight} 等几项旧配置留着不删（老配置文件不报错），已经不读了。
 * </p>
 * <p>
 * 1.12.2：世界最低 y=0、没有深板岩，配置里低于 {@link #MIN_Y} 的那段截掉，每区块的脉数按留下的高度
 * 占配置高度区间的比例折算（安魂矿石默认 8 → 约 2.06，经验矿石默认 16 → 约 10.28，小数按概率进位）。
 * 分布的形状照 1.20.1：安魂矿石是两个均匀随机数相加的三角分布，经验矿石是均匀分布，都在截过的区间上取。
 * </p>
 */
public final class KuvaOreGeneration {

    /** 最低生成高度：再往下是基岩层 */
    public static final int MIN_Y = 5;
    public static final int MAX_Y = 255;

    private KuvaOreGeneration() {
    }

    /** 这个群系要不要加矿：末地不加（群系词典和注册名双重判定）。 */
    public static boolean shouldGenerateIn(Biome biome) {
        return !BiomeDictionary.hasType(biome, BiomeDictionary.Type.END) && !isEnd(biome);
    }

    /**
     * 按当前配置造放置特征，先安魂矿后经验矿，脉数为 0 的那种不造。
     * 每次调用都新造、都重新读配置。
     */
    public static List<OrePlacement> createOrePlacements() {
        List<OrePlacement> out = new ArrayList<>(2);
        OrePlacement requiem = requiemOre();
        if (requiem != null) {
            out.add(requiem);
        }
        OrePlacement experience = experienceOre();
        if (experience != null) {
            out.add(experience);
        }
        return out;
    }

    /**
     * 读一项配置，并登记给冒险指南
     *
     * <p>这里的值只在服务端启动时读一次、烘焙进世界生成，热重载改配置要重启才生效。
     * 登记后指南显示的是这次启动实际用上的值，而不是热重载后还没生效的新值。</p>
     */
    private static <T> T pinned(ForgeConfigSpec.ConfigValue<T> spec) {
        T value = spec.get();
        GuideConfigSnapshot.pinStartupValue(spec, value);
        return value;
    }

    private static boolean isEnd(Biome biome) {
        ResourceLocation key = biome.getRegistryName();
        if (key == null) {
            return false;
        }
        String path = key.getResourcePath();
        return path.equals("the_end") || path.equals("end_barrens")
                || path.equals("end_highlands") || path.equals("end_midlands")
                || path.equals("small_end_islands");
    }

    @Nullable
    private static OrePlacement requiemOre() {
        int veinCount = pinned(ModConfig.ORE_GEN.requiemOreVeinCount);
        if (veinCount <= 0) return null;

        return placed(KuvaLichBlocks.REQUIEM_ORE.get(), pinned(ModConfig.ORE_GEN.requiemOreVeinSize), veinCount,
                pinned(ModConfig.ORE_GEN.requiemOreMinHeight), pinned(ModConfig.ORE_GEN.requiemOreMaxHeight), true);
    }

    @Nullable
    private static OrePlacement experienceOre() {
        int veinCount = pinned(ModConfig.ORE_GEN.experienceOreVeinCount);
        if (veinCount <= 0) return null;

        return placed(KuvaLichBlocks.EXPERIENCE_ORE.get(), pinned(ModConfig.ORE_GEN.experienceOreVeinSize), veinCount,
                pinned(ModConfig.ORE_GEN.experienceOreMinHeight), pinned(ModConfig.ORE_GEN.experienceOreMaxHeight),
                false);
    }

    @Nullable
    private static OrePlacement placed(Block ore, int veinSize, int veinCount, int minY, int maxY, boolean triangle) {
        int lo = Math.max(minY, MIN_Y);
        int hi = Math.min(maxY, MAX_Y);
        if (hi < lo) {
            return null;
        }
        return new OrePlacement(ore.getDefaultState(), veinSize, veinsPerChunk(veinCount, minY, maxY), lo, hi, triangle);
    }

    /** 截掉世界外的高度后每区块的脉数：按留下的层数占配置层数的比例折算 */
    static double veinsPerChunk(int veinCount, int minY, int maxY) {
        int lo = Math.max(minY, MIN_Y);
        int hi = Math.min(maxY, MAX_Y);
        if (hi < lo) {
            return 0.0;
        }
        if (maxY <= minY) {
            return veinCount;
        }
        return veinCount * (double) (hi - lo + 1) / (maxY - minY + 1);
    }

    /** 一种矿的放法：每区块脉数（带小数）、高度区间、高度分布 */
    public static final class OrePlacement {
        public final IBlockState state;
        public final int veinSize;
        public final double veinsPerChunk;
        public final int minY;
        public final int maxY;
        public final boolean triangle;

        OrePlacement(IBlockState state, int veinSize, double veinsPerChunk, int minY, int maxY, boolean triangle) {
            this.state = state;
            this.veinSize = veinSize;
            this.veinsPerChunk = veinsPerChunk;
            this.minY = minY;
            this.maxY = maxY;
            this.triangle = triangle;
        }

        /** 这个区块放几脉：整数部分照放，小数部分按概率多放一脉 */
        public int rollCount(Random random) {
            int n = (int) veinsPerChunk;
            if (random.nextDouble() < veinsPerChunk - n) {
                n++;
            }
            return n;
        }

        /**
         * 抽一个高度。三角分布照 1.20.1 的梯形高度（平台宽 0）：下限加两个均匀随机数，
         * 一个取 [0, 跨度 - 跨度/2]，一个取 [0, 跨度/2]
         */
        public int rollY(Random random) {
            int range = maxY - minY;
            if (!triangle) {
                return minY + random.nextInt(range + 1);
            }
            int k = range / 2;
            int l = range - k;
            return minY + random.nextInt(l + 1) + random.nextInt(k + 1);
        }
    }
}
