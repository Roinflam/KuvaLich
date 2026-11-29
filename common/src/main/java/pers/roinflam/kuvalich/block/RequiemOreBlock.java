package pers.roinflam.kuvalich.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.utils.KuvaEnchants;
import pers.roinflam.kuvalich.utils.LogUtil;

import java.util.Collections;
import java.util.List;

/**
 * 安魂矿石
 * Requiem Ore
 *
 * 属性保持不变：
 * Properties unchanged:
 * - 硬度: 100.0F (原 HARDNESS)
 * - 抗性: 2000.0F (原 RESISTANCE)
 * - 需要工具: 钻石镐 (原 HARVEST_LEVEL = 3)
 * - 经验: 50-100 (原 MIN_EXP - MAX_EXP)
 * - 掉落: 无物品，仅经验
 */
public class RequiemOreBlock extends Block {

    // 常量定义 / Constants
    private static final int MIN_EXP = 50;
    private static final int MAX_EXP = 100;

    /** 经验范围（getExpDrop 按它抽） */
    private static final UniformInt EXP_RANGE = UniformInt.of(MIN_EXP, MAX_EXP);

    public static final MapCodec<RequiemOreBlock> CODEC = simpleCodec(RequiemOreBlock::new);

    /**
     * 构造函数（1.20.1只接收Properties）
     * Constructor (1.20.1 only accepts Properties)
     *
     * 注意：方块注册已在KuvaLichBlocks中完成
     * Note: Block registration is done in KuvaLichBlocks
     */
    public RequiemOreBlock(Properties properties) {
        super(properties);

        LogUtil.debug(String.format(
                "安魂矿石注册完成 - 硬度:%.1f, 抗性:%.1f, 需要:钻石镐",
                100.0f, 2000.0f
        ));
    }

    @Override
    protected @NotNull MapCodec<? extends Block> codec() {
        return CODEC;
    }

    /**
     * 获取掉落物（不掉落任何物品）
     * Get drops (no item drops)
     */
    @Override
    public @NotNull List<ItemStack> getDrops(@NotNull BlockState state, LootParams.@NotNull Builder builder) {
        // 不掉落任何物品，仅掉落经验
        // No item drops, only experience
        LogUtil.debug("安魂矿石被破坏 - 仅掉落经验");
        return Collections.emptyList();
    }

    /**
     * 挖掘经验：50-100，工具带精准采集为 0。NeoForge 在方块拆掉、能收获时按它取经验初值，灭骸附魔的倍率在那之后乘；
     * 物品不走战利品表（见 getDrops），只有这一处掉经验。
     */
    // 不写 @Override：这是 NeoForge 补在 Block 上的方法，NeoForge 上照样覆写；Fabric 没有这个口子，由那边另接
    public int getExpDrop(@NotNull BlockState state, @NotNull LevelAccessor level, @NotNull BlockPos pos,
                          @Nullable BlockEntity blockEntity, @Nullable Entity breaker, @NotNull ItemStack tool) {
        if (KuvaEnchants.level(tool, Enchantments.SILK_TOUCH, level.registryAccess()) > 0) {
            return 0;
        }
        return EXP_RANGE.sample(level.getRandom());
    }
}