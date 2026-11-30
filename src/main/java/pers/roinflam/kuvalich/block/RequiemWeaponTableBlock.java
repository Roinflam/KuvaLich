package pers.roinflam.kuvalich.block;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumActionResult;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.init.KuvaLichBlocks;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.world.inventory.RequiemWeaponTableMenu;

import java.util.Collections;
import java.util.List;

/**
 * 武器军械库方块（1.20.1版本，支持朝向旋转）
 * Weapon Table Block (1.20.1 version, supports directional rotation)
 *
 * 属性：
 * - 碰撞箱: 宽度满格，高度1.15格
 * - 朝向: 根据放置时玩家方向，默认北（兼容旧存档）
 */
public class RequiemWeaponTableBlock extends BlockHorizontal {

    /** 碰撞箱形状：高度1.15格（与原逻辑一致） */
    private static final VoxelShape SHAPE = Shapes.box(0.0D, 0.0D, 0.0D, 1.0D, 1.15D, 1.0D);

    /**
     * 构造函数，默认朝向为北（兼容旧存档中无facing属性的方块）
     *
     * @param properties 方块属性
     */
    public RequiemWeaponTableBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, EnumFacing.NORTH));
    }

    /** 注册FACING属性 */
    @Override
    protected void createBlockStateDefinition(BlockStateContainer.@Nonnull Builder<Block, IBlockState> builder) {
        builder.add(FACING);
    }

    /**
     * 放置时根据玩家朝向设置方块朝向（面向玩家的反方向）
     *
     * @param context 放置上下文
     * @return 带有朝向属性的方块状态
     */
    @Nullable
    @Override
    public IBlockState getStateForPlacement(@Nonnull BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** 碰撞箱 */
    @Override
    public @Nonnull VoxelShape getShape(@Nonnull IBlockState state, @Nonnull IBlockAccess level,
                                        @Nonnull BlockPos pos, @Nonnull CollisionContext context) {
        return SHAPE;
    }

    /** 方块被破坏时掉落自己 */
    @Override
    public @Nonnull List<ItemStack> getDrops(@Nonnull IBlockState state, LootParams.@Nonnull Builder builder) {
        return Collections.singletonList(new ItemStack(KuvaLichBlocks.REQUIEM_WEAPON_TABLE_ITEM.get()));
    }

    /** 方块被右键点击（打开GUI） */
    @Override
    public @Nonnull EnumActionResult use(@Nonnull IBlockState state, @Nonnull World level,
                                          @Nonnull BlockPos pos, @Nonnull EntityPlayer player,
                                          @Nonnull EnumHand hand, @Nonnull BlockHitResult hit) {
        if (!level.isRemote && player instanceof EntityPlayerMP serverPlayer) {
            Services.menus().open(serverPlayer,
                    new net.minecraft.world.SimpleMenuProvider(
                            (windowId, playerInventory, p) ->
                                    new RequiemWeaponTableMenu(windowId, playerInventory, level, pos),
                            pers.roinflam.kuvalich.mc112.text.Component.translatable("container.kuvalich.requiem_weapon_table")
                    ),
                    pos);
        }
        return EnumActionResult.sidedSuccess(level.isRemote);
    }
}