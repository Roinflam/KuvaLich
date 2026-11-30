package pers.roinflam.kuvalich.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import pers.roinflam.kuvalich.init.KuvaLichItems;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;
import pers.roinflam.kuvalich.utils.LogUtil;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * 经验矿石
 * Experience Ore
 *
 * 属性保持不变：
 * Properties unchanged:
 * - 硬度: 3.0F (原 HARDNESS)
 * - 抗性: 3.0F (原 RESISTANCE)
 * - 需要工具: 石镐 / Stone Pickaxe (level 1)
 * - 基础经验: 5-20 (原 MIN_EXP - MAX_EXP)
 * - 时运加成: +fortune
 * - 掉落: 无物品，仅经验
 *
 * 新增：50%概率额外掉落1-2个内融核心（不受时运影响）
 * NEW: 50% chance to drop 1-2 Endo (not affected by Fortune)
 *
 * 修复：将掉落逻辑从 spawnAfterBreak/tryDropExperience 移至 playerDestroy，
 *    解决 Mohist（Forge+Bukkit 混合端）环境下 spawnAfterBreak 不被调用导致什么都不掉的问题。
 *    playerDestroy 在所有环境下均可靠调用。
 * FIX: Moved drop logic from spawnAfterBreak/tryDropExperience to playerDestroy,
 *    fixing issue where spawnAfterBreak is not called on Mohist (Forge+Bukkit hybrid),
 *    causing no drops at all. playerDestroy is reliably called in all environments.
 */
public class ExperienceOreBlock extends Block {

    // 常量定义 / Constants
    private static final int MIN_EXP = 5;
    private static final int MAX_EXP = 20;

    /** 内融核心掉落概率（50%）/ Endo drop chance (50%) */
    private static final double ENDO_DROP_CHANCE = 0.5;

    /** 内融核心最小掉落数量 / Endo min drop amount */
    private static final int ENDO_MIN_AMOUNT = 1;

    /** 内融核心最大掉落数量 / Endo max drop amount */
    private static final int ENDO_MAX_AMOUNT = 2;

    public ExperienceOreBlock(@Nonnull SoundType sound) {
        super(Material.ROCK);
        setSoundType(sound);

        LogUtil.debug(String.format(
                "经验矿石注册完成 - 硬度:%.1f, 抗性:%.1f, 需要:石镐",
                3.0f, 3.0f
        ));
    }

    /**
     * 获取掉落物（不掉落任何物品）
     * Get drops (no item drops)
     *
     * 注意：物品掉落（内融核心）在 playerDestroy 中硬编码处理，不走 loot table。
     * Note: Item drops (Endo) are hardcoded in playerDestroy, not through loot table.
     */
    @Override
    public void getDrops(@Nonnull NonNullList<ItemStack> drops, @Nonnull IBlockAccess world, @Nonnull BlockPos pos,
                         @Nonnull IBlockState state, int fortune) {
        // 不通过 loot table 掉落任何物品，经验和内融核心在 playerDestroy 中处理
        // No loot table drops; XP and Endo are handled in playerDestroy
    }

    // 1.12.2 的精准采集不走 getDrops，而是直接掉方块本身；1.20.1 的战利品表在精准采集时也是空的
    @Nonnull
    @Override
    protected ItemStack getSilkTouchDrop(@Nonnull IBlockState state) {
        return ItemStack.EMPTY;
    }

    /**
     * 修复核心：玩家破坏方块时直接处理所有掉落
     * Core fix: Handle all drops directly when player destroys the block
     *
     * 替代原 spawnAfterBreak → tryDropExperience 调用链。
     * playerDestroy 在原版、Forge、Mohist 环境下都会被可靠调用。
     *
     * 掉落规则：
     * - 精准采集：不掉落经验和内融核心
     * - 正常挖掘：掉落经验（基础5-20 + 时运等级），50%概率掉落1-2个内融核心
     *
     * Replaces the spawnAfterBreak → tryDropExperience call chain.
     * playerDestroy is reliably called in vanilla, Forge, and Mohist environments.
     *
     * Drop rules:
     * - Silk Touch: no XP or Endo drops
     * - Normal mining: XP (base 5-20 + fortune level), 50% chance for 1-2 Endo
     */
    // 1.12.2：对应 1.20.1 playerDestroy 的是 harvestBlock，同样只在拿对工具挖掉时调
    @Override
    public void harvestBlock(@Nonnull World level, @Nonnull EntityPlayer player, @Nonnull BlockPos pos,
                             @Nonnull IBlockState state, @Nullable TileEntity blockEntity,
                             @Nonnull ItemStack tool) {
        super.harvestBlock(level, player, pos, state, blockEntity, tool);

        if (!(level instanceof WorldServer serverLevel)) {
            return;
        }

        // 精准采集时不掉落经验和内融核心 / Silk Touch: no drops
        int silkTouch = EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, tool);
        if (silkTouch > 0) {
            return;
        }

        // ========== 经验掉落 / XP drop ==========

        // 获取时运等级 / Get fortune level
        int fortune = EnchantmentHelper.getEnchantmentLevel(Enchantments.FORTUNE, tool);

        // 计算总经验：基础经验 + 时运等级 / Total XP: base + fortune
        int baseExp = MIN_EXP + serverLevel.rand.nextInt(MAX_EXP - MIN_EXP + 1);
        int totalExp = baseExp + fortune;

        // 掉落经验 / Drop experience
        this.dropXpOnBlockBreak(serverLevel, pos, totalExp);

        // ========== 内融核心掉落（不受时运影响）/ Endo drop (not affected by Fortune) ==========

        if (serverLevel.rand.nextDouble() < ENDO_DROP_CHANCE) {
            int endoAmount = ENDO_MIN_AMOUNT + serverLevel.rand.nextInt(ENDO_MAX_AMOUNT - ENDO_MIN_AMOUNT + 1);
            ItemStack endoStack = new ItemStack(KuvaLichItems.ENDO.get(), endoAmount);

            // 使用 spawnAsEntity 在方块位置生成掉落物（与原版矿石掉落物逻辑一致）
            // Use spawnAsEntity to spawn drops at block position (consistent with vanilla ore drops)
            spawnAsEntity(serverLevel, pos, endoStack);

            LogUtil.debugEvent("经验矿石内融核心掉落", "位置: " + pos, "数量: " + endoAmount);
        }

        String details = String.format(
                "基础经验: %d (范围: %d-%d), 时运等级: %d, 总经验: %d",
                baseExp, MIN_EXP, MAX_EXP, fortune, totalExp
        );
        LogUtil.debugEvent("经验矿石经验掉落", "位置: " + pos, details);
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
