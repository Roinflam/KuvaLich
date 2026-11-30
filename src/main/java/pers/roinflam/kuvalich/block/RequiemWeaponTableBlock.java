package pers.roinflam.kuvalich.block;

import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import pers.roinflam.kuvalich.init.KuvaLichBlocks;
import pers.roinflam.kuvalich.init.KuvaLichMenuTypes;
import pers.roinflam.kuvalich.platform.Services;

import javax.annotation.Nonnull;

/**
 * 武器军械库方块（1.20.1版本，支持朝向旋转）
 * Weapon Table Block (1.20.1 version, supports directional rotation)
 *
 * 属性：
 * - 碰撞箱: 宽度满格，高度1.15格
 * - 朝向: 根据放置时玩家方向，默认北（兼容旧存档）
 */
public class RequiemWeaponTableBlock extends RequiemFacingBlock {

    /** 碰撞箱形状：高度1.15格（与原逻辑一致） */
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 1.15D, 1.0D);

    /**
     * 构造函数，默认朝向为北（兼容旧存档中无facing属性的方块）
     *
     * @param sound 方块声音
     */
    public RequiemWeaponTableBlock(@Nonnull SoundType sound) {
        super(sound, SHAPE);
    }

    /** 方块被破坏时掉落自己 */
    @Override
    public void getDrops(@Nonnull NonNullList<ItemStack> drops, @Nonnull IBlockAccess world, @Nonnull BlockPos pos,
                         @Nonnull IBlockState state, int fortune) {
        drops.add(new ItemStack(KuvaLichBlocks.REQUIEM_WEAPON_TABLE_ITEM.get()));
    }

    /** 方块被右键点击（打开GUI） */
    @Override
    public boolean onBlockActivated(@Nonnull World level, @Nonnull BlockPos pos, @Nonnull IBlockState state,
                                    @Nonnull EntityPlayer player, @Nonnull EnumHand hand, @Nonnull EnumFacing facing,
                                    float hitX, float hitY, float hitZ) {
        if (!level.isRemote && player instanceof EntityPlayerMP serverPlayer) {
            Services.menus().open(serverPlayer, KuvaLichMenuTypes.REQUIEM_WEAPON_TABLE.get(), pos);
        }
        return true;
    }
}
