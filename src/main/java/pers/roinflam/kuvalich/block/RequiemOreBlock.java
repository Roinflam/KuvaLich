package pers.roinflam.kuvalich.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;
import pers.roinflam.kuvalich.utils.LogUtil;

import javax.annotation.Nonnull;
import java.util.Random;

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

    /**
     * 构造函数
     * Constructor
     *
     * 注意：方块注册已在KuvaLichBlocks中完成
     * Note: Block registration is done in KuvaLichBlocks
     */
    public RequiemOreBlock(@Nonnull SoundType sound) {
        super(Material.ROCK);
        setSoundType(sound);

        LogUtil.debug(String.format(
                "安魂矿石注册完成 - 硬度:%.1f, 抗性:%.1f, 需要:钻石镐",
                100.0f, 2000.0f
        ));
    }

    /**
     * 获取掉落物（不掉落任何物品）
     * Get drops (no item drops)
     */
    @Override
    public void getDrops(@Nonnull NonNullList<ItemStack> drops, @Nonnull IBlockAccess world, @Nonnull BlockPos pos,
                         @Nonnull IBlockState state, int fortune) {
        // 不掉落任何物品，仅掉落经验
        // No item drops, only experience
        LogUtil.debug("安魂矿石被破坏 - 仅掉落经验");
    }

    // 1.12.2 的精准采集不走 getDrops，而是直接掉方块本身；1.20.1 的战利品表在精准采集时也是空的
    @Nonnull
    @Override
    protected ItemStack getSilkTouchDrop(@Nonnull IBlockState state) {
        return ItemStack.EMPTY;
    }

    /**
     * 挖掘经验：50-100，精准采集为 0
     *
     * <p>2026-09-25 修复：原先在 {@code spawnAfterBreak} 里判 {@code dropExperience} 再自己 popExperience。
     * 但 Forge 1.20.1 玩家挖方块走的是 {@code playerDestroy → dropResources(..., false)}，这个参数恒为 false，
     * 经验改由 {@code ServerPlayerGameMode.destroyBlock} 按 {@code BreakEvent} 里的数值掉 ——
     * 而事件的初值来自本方法，没覆写就是 0。结果玩家挖安魂矿石一点经验都没有，
     * 灭骸附魔的「经验 × expMultiplier」乘的也是 0（Mohist 系混合端走的也是同一条路径，已核对源码）。</p>
     *
     * <p>改成覆写本方法后：玩家挖掘走 BreakEvent（灭骸附魔在那里乘倍率）；
     * 其它需要掉经验的破坏走 Forge 基类的 {@code spawnAfterBreak → dropXpForBlock}，同样读这里。
     * 所以旧的 {@code spawnAfterBreak} 覆写删掉了，留着会在后一种路径里掉两份。</p>
     *
     * <p>1.12.2：BreakEvent 构造时遇到精准采集就把经验记 0，不会调到这里；也没有非玩家破坏掉经验的那条路。</p>
     */
    @Override
    public int getExpDrop(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos, int fortune) {
        Random random = world instanceof World ? ((World) world).rand : RANDOM;
        return MIN_EXP + random.nextInt(MAX_EXP - MIN_EXP + 1);
    }

    // 显示名直接取 block.kuvalich.<名>，和 1.20.1 的语言键一致
    @Nonnull
    @Override
    public String getUnlocalizedName() {
        return RequiemFacingBlock.descriptionId(this);
    }

    @Nonnull
    @Override
    public String getLocalizedName() {
        return TextLanguage.getOrDefault(getUnlocalizedName());
    }
}
