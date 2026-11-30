package pers.roinflam.kuvalich.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import pers.roinflam.kuvalich.mc112.text.TextLanguage;

import javax.annotation.Nonnull;

/**
 * 五个安魂工作台共用的朝向方块：1.20.1 的 HorizontalDirectionalBlock 在 1.12.2 上要自己补元数据、旋转和镜像。
 */
public abstract class RequiemFacingBlock extends BlockHorizontal {

    private final AxisAlignedBB shape;

    protected RequiemFacingBlock(@Nonnull SoundType sound, @Nonnull AxisAlignedBB shape) {
        super(Material.ROCK);
        this.shape = shape;
        setSoundType(sound);
        setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    // 2.0.0 的这几个方块没有任何属性，存档里元数据恒为 0，老方块必须读成朝北；
    // 原版 getHorizontal(0) 是南，所以整体错开两格
    public static EnumFacing facingFromMeta(int meta) {
        return EnumFacing.getHorizontal((meta + 2) & 3);
    }

    public static int metaFromFacing(@Nonnull EnumFacing facing) {
        return (facing.getHorizontalIndex() + 2) & 3;
    }

    @Nonnull
    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING);
    }

    @Nonnull
    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, facingFromMeta(meta));
    }

    @Override
    public int getMetaFromState(@Nonnull IBlockState state) {
        return metaFromFacing(state.getValue(FACING));
    }

    /** 放置时面向玩家 */
    @Nonnull
    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateForPlacement(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull EnumFacing facing,
                                            float hitX, float hitY, float hitZ, int meta,
                                            @Nonnull EntityLivingBase placer) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Nonnull
    @Override
    @SuppressWarnings("deprecation")
    public IBlockState withRotation(@Nonnull IBlockState state, @Nonnull Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Nonnull
    @Override
    @SuppressWarnings("deprecation")
    public IBlockState withMirror(@Nonnull IBlockState state, @Nonnull Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }

    @Nonnull
    @Override
    @SuppressWarnings("deprecation")
    public AxisAlignedBB getBoundingBox(@Nonnull IBlockState state, @Nonnull IBlockAccess source, @Nonnull BlockPos pos) {
        return shape;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isFullCube(@Nonnull IBlockState state) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isOpaqueCube(@Nonnull IBlockState state) {
        return false;
    }

    // 1.20.1 按碰撞形状在方块边界上的截面判断哪一面是实心的
    @Nonnull
    @Override
    @SuppressWarnings("deprecation")
    public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
                                            @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
        if (face == EnumFacing.DOWN || shape.maxY >= 1.0D) {
            return BlockFaceShape.SOLID;
        }
        return BlockFaceShape.UNDEFINED;
    }

    // 显示名直接取 block.kuvalich.<名>，和 1.20.1 的语言键一致
    @Nonnull
    @Override
    public String getUnlocalizedName() {
        return descriptionId(this);
    }

    @Nonnull
    @Override
    public String getLocalizedName() {
        return TextLanguage.getOrDefault(getUnlocalizedName());
    }

    @Nonnull
    static String descriptionId(@Nonnull Block block) {
        ResourceLocation id = block.getRegistryName();
        return id == null ? "block.null" : "block." + id.getResourceDomain() + "." + id.getResourcePath();
    }
}
