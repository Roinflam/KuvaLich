package pers.roinflam.kuvalich.forge.platform;

import net.minecraft.block.BlockDispenser;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.dispenser.BehaviorDefaultDispenseItem;
import net.minecraft.dispenser.IBlockSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.EntityEntry;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

// 1.12.2 的刷怪蛋是一个原版物品按 NBT 分实体，本模组的三个蛋要各自是独立物品，这里照原版蛋的用法另写一份
public final class KuvaSpawnEggItem extends Item {

    private final Supplier<? extends EntityEntry> type;
    private final int backgroundColor;
    private final int highlightColor;

    KuvaSpawnEggItem(Supplier<? extends EntityEntry> type, int backgroundColor, int highlightColor) {
        this.type = type;
        this.backgroundColor = backgroundColor;
        this.highlightColor = highlightColor;
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(this, new BehaviorDefaultDispenseItem() {
            @Nonnull
            @Override
            protected ItemStack dispenseStack(@Nonnull IBlockSource source, @Nonnull ItemStack stack) {
                EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                double x = source.getX() + facing.getFrontOffsetX();
                double y = source.getBlockPos().getY() + facing.getFrontOffsetY() + 0.2F;
                double z = source.getZ() + facing.getFrontOffsetZ();
                if (spawn(source.getWorld(), stack, null, x, y, z) != null) {
                    stack.shrink(1);
                }
                return stack;
            }
        });
    }

    public int getColor(int tintIndex) {
        return tintIndex == 0 ? backgroundColor : highlightColor;
    }

    public ResourceLocation entityId() {
        return type.get().getRegistryName();
    }

    @Nonnull
    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            return EnumActionResult.SUCCESS;
        }
        if (!player.canPlayerEdit(pos.offset(facing), facing, stack)) {
            return EnumActionResult.FAIL;
        }
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() == Blocks.MOB_SPAWNER) {
            TileEntity te = world.getTileEntity(pos);
            if (te instanceof TileEntityMobSpawner) {
                ((TileEntityMobSpawner) te).getSpawnerBaseLogic().setEntityId(entityId());
                te.markDirty();
                world.notifyBlockUpdate(pos, state, state, 3);
                if (!player.capabilities.isCreativeMode) {
                    stack.shrink(1);
                }
                return EnumActionResult.SUCCESS;
            }
        }
        BlockPos at = pos.offset(facing);
        Entity entity = spawn(world, stack, player, at.getX() + 0.5D, at.getY() + yOffset(world, at), at.getZ() + 0.5D);
        if (entity != null && !player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }

    @Nonnull
    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, @Nonnull EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        RayTraceResult hit = rayTrace(world, player, true);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        BlockPos pos = hit.getBlockPos();
        if (!(world.getBlockState(pos).getBlock() instanceof BlockLiquid)) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        if (!world.isBlockModifiable(player, pos) || !player.canPlayerEdit(pos, hit.sideHit, stack)) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        if (spawn(world, stack, player, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) == null) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        player.addStat(StatList.getObjectUseStats(this));
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Nullable
    private Entity spawn(World world, ItemStack stack, @Nullable EntityPlayer player, double x, double y, double z) {
        Entity entity = ItemMonsterPlacer.spawnCreature(world, entityId(), x, y, z);
        if (entity == null) {
            return null;
        }
        if (entity instanceof EntityLivingBase && stack.hasDisplayName()) {
            entity.setCustomNameTag(stack.getDisplayName());
        }
        ItemMonsterPlacer.applyItemEntityDataToEntity(world, player, stack, entity);
        return entity;
    }

    // 同原版蛋：落在半砖、栅栏这类不满格的方块上时往上抬到碰撞箱顶
    private static double yOffset(World world, BlockPos pos) {
        AxisAlignedBB box = new AxisAlignedBB(pos).expand(0.0D, -1.0D, 0.0D);
        List<AxisAlignedBB> boxes = world.getCollisionBoxes(null, box);
        if (boxes.isEmpty()) {
            return 0.0D;
        }
        double top = box.minY;
        for (AxisAlignedBB b : boxes) {
            top = Math.max(b.maxY, top);
        }
        return top - pos.getY();
    }
}
