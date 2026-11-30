package pers.roinflam.kuvalich.nemesis;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import pers.roinflam.kuvalich.mc112.math.Mth;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.init.Blocks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import javax.annotation.Nullable;

import java.util.function.Predicate;

/**
 * 专属玄骸的落点（纯服务端）
 *
 * <p>两种落点：</p>
 * <ul>
 *   <li><b>看不见的</b>（狩猎到场、卡住换位）：随机方向、一定距离，要么三条视线都被方块挡住，要么在玩家背后；</li>
 *   <li><b>面前的</b>（安魂通牒、管理命令）：视线方向左右 30° 的扇形、5~9 格，不要求看不见。</li>
 * </ul>
 * <p>站立判定两种一样：脚下方块上表面结实，玄骸的整个包围盒放得下、不碰液体、岩浆、火和细雪。
 * 不看亮度、不看时间，也不受怪物数量上限影响。</p>
 *
 * <p>幼体、奴仆小队也用这里找落点，传自己的碰撞箱尺寸（带 {@code halfWidth} / {@code height} 的那几个重载）。</p>
 */
public final class LichSpawner {

    /** 玄骸包围盒的宽、高（和实体注册的尺寸一致） */
    private static final double HALF_WIDTH = 1.75D / 2.0D;
    private static final double HEIGHT = 3.4D;
    /** 纵向找站立点：从玩家脚下往上几格、往下几格 */
    private static final int SCAN_UP = 6;
    private static final int SCAN_DOWN = 10;
    /** 「在背后」的夹角下限（度） */
    private static final double BEHIND_ANGLE = 75.0D;
    /** 面前落点的扇形半角（度）和距离 */
    private static final double FRONT_HALF_ANGLE = 30.0D;
    private static final int FRONT_MIN = 5;
    private static final int FRONT_MAX = 9;

    private LichSpawner() {
    }

    /**
     * 找一个看不见的落点；找不到返回 null。
     *
     * @param tries   这一次最多试几个方向（每 tick 24 次，分几 tick 调）
     * @param relaxed 放宽：不要求看不见，但优先取在背后的；最近距离由调用方降低
     */
    @Nullable
    public static Vec3d findHidden(EntityPlayerMP owner, int minDist, int maxDist, int tries, boolean relaxed) {
        return findHidden(owner, minDist, maxDist, tries, relaxed, HALF_WIDTH, HEIGHT);
    }

    /** 同上，按给定的碰撞箱（半宽、高）判能不能站、挡不挡得住 */
    @Nullable
    public static Vec3d findHidden(EntityPlayerMP owner, int minDist, int maxDist, int tries, boolean relaxed,
                                  double halfWidth, double height) {
        return findHidden(owner, minDist, maxDist, tries, relaxed, halfWidth, height, null);
    }

    /** 同上，{@code accept} 不为空时只要它认可的落点（比如奴仆小队不落在世界出生点附近） */
    @Nullable
    public static Vec3d findHidden(EntityPlayerMP owner, int minDist, int maxDist, int tries, boolean relaxed,
                                  double halfWidth, double height, @Nullable Predicate<Vec3d> accept) {
        WorldServer level = owner.getServerWorld();
        Random random = owner.getRNG();
        Vec3d fallback = null;
        for (int i = 0; i < tries; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double dist = minDist + random.nextDouble() * Math.max(0, maxDist - minDist);
            double x = owner.posX + Math.cos(angle) * dist;
            double z = owner.posZ + Math.sin(angle) * dist;
            Vec3d feet = findStanding(level, x, z, Mth.floor(owner.posY), halfWidth, height);
            if (feet == null || accept != null && !accept.test(feet)) {
                continue;
            }
            boolean behind = isBehind(owner, feet);
            if (relaxed) {
                if (behind) {
                    return feet;
                }
                if (fallback == null) {
                    fallback = feet;
                }
                continue;
            }
            if (behind || isOccluded(level, owner, feet, height)) {
                return feet;
            }
        }
        return fallback;
    }

    /**
     * 找一个面前的落点（视线方向 ±30°、5~9 格）；{@code preferred} 不为空时先试它（比如通牒点到的那一格外侧）。
     * 找不到返回 null，由调用方退回看不见的落点
     */
    @Nullable
    public static Vec3d findFront(EntityPlayerMP owner, @Nullable BlockPos preferred, int tries) {
        return findFront(owner, preferred, tries, HALF_WIDTH, HEIGHT);
    }

    /** 同上，按给定的碰撞箱 */
    @Nullable
    public static Vec3d findFront(EntityPlayerMP owner, @Nullable BlockPos preferred, int tries, double halfWidth,
                                 double height) {
        WorldServer level = owner.getServerWorld();
        if (preferred != null) {
            Vec3d feet = standingAt(level, preferred, halfWidth, height);
            if (feet != null) {
                return feet;
            }
        }
        Random random = owner.getRNG();
        double yawRad = Math.toRadians(owner.rotationYaw);
        // MC 的朝向：yaw 0 朝 +Z，-sin / +cos
        for (int i = 0; i < tries; i++) {
            double off = Math.toRadians((random.nextDouble() * 2.0D - 1.0D) * FRONT_HALF_ANGLE);
            double dist = FRONT_MIN + random.nextDouble() * (FRONT_MAX - FRONT_MIN);
            double x = owner.posX - Math.sin(yawRad + off) * dist;
            double z = owner.posZ + Math.cos(yawRad + off) * dist;
            Vec3d feet = findStanding(level, x, z, Mth.floor(owner.posY), halfWidth, height);
            if (feet != null) {
                return feet;
            }
        }
        return null;
    }

    /**
     * 在 (x, z) 这一列、玩家脚下 +6 到 -10 格之间从上往下找第一处能站的地方，返回脚底中心；没有返回 null
     */
    @Nullable
    static Vec3d findStanding(WorldServer level, double x, double z, int ownerY) {
        return findStanding(level, x, z, ownerY, HALF_WIDTH, HEIGHT);
    }

    @Nullable
    public static Vec3d findStanding(WorldServer level, double x, double z, int ownerY, double halfWidth, double height) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        BlockPos column = new BlockPos(bx, ownerY, bz);
        if (!level.isBlockLoaded(column) || !level.getWorldBorder().contains(column)) {
            return null;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = ownerY + SCAN_UP; y >= ownerY - SCAN_DOWN; y--) {
            pos.setPos(bx, y, bz);
            Vec3d feet = standingAt(level, pos, halfWidth, height);
            if (feet != null) {
                return feet;
            }
        }
        return null;
    }

    /** 玄骸能不能站在 {@code feet} 这一格（脚底所在方块）上；能就返回脚底中心 */
    @Nullable
    public static Vec3d standingAt(WorldServer level, BlockPos feet) {
        return standingAt(level, feet, HALF_WIDTH, HEIGHT);
    }

    /** 同上，按给定的碰撞箱 */
    @Nullable
    public static Vec3d standingAt(WorldServer level, BlockPos feet, double halfWidth, double height) {
        // 1.12.2 的世界从 y=0 到 256
        if (feet.getY() <= 0 || feet.getY() + Mth.ceil(height) >= level.getHeight()) {
            return null;
        }
        if (!level.isBlockLoaded(feet) || !level.getWorldBorder().contains(feet)) {
            return null;
        }
        BlockPos below = feet.down();
        if (level.getBlockState(below).getBlockFaceShape(level, below, EnumFacing.UP) != BlockFaceShape.SOLID) {
            return null;
        }
        Vec3d center = new Vec3d(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
        AxisAlignedBB box = new AxisAlignedBB(center.x - halfWidth, center.y, center.z - halfWidth,
                center.x + halfWidth, center.y + height, center.z + halfWidth);
        // 1.12.2：只看方块的碰撞箱，不看船、潜影贝这类能撞的实体
        if (!level.getCollisionBoxes(null, box).isEmpty() || level.containsAnyLiquid(box)) {
            return null;
        }
        // 碰不得的方块：岩浆（containsAnyLiquid 已经算了）、火、细雪，以及脚下的岩浆块之类会伤人的
        AxisAlignedBB scan = box.expand(0.0D, -0.5D, 0.0D);
        for (BlockPos p : BlockPos.getAllInBoxMutable(Mth.floor(scan.minX), Mth.floor(scan.minY), Mth.floor(scan.minZ),
                Mth.floor(scan.maxX), Mth.floor(scan.maxY), Mth.floor(scan.maxZ))) {
            if (isHazard(level.getBlockState(p))) {
                return null;
            }
        }
        return center;
    }

    // 1.12.2 没有细雪、营火、甜浆果丛、凋零玫瑰；岩浆分静止和流动两种方块
    private static boolean isHazard(IBlockState state) {
        Block b = state.getBlock();
        return b == Blocks.FIRE || b == Blocks.LAVA || b == Blocks.FLOWING_LAVA || b == Blocks.MAGMA
                || b == Blocks.CACTUS;
    }

    /** 主人水平朝向和「主人 → 落点」的夹角大于 75°（在背后） */
    static boolean isBehind(EntityPlayerMP owner, Vec3d feet) {
        double dx = feet.x - owner.posX;
        double dz = feet.z - owner.posZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4D) {
            return false;
        }
        double yawRad = Math.toRadians(owner.rotationYaw);
        double lookX = -Math.sin(yawRad);
        double lookZ = Math.cos(yawRad);
        double cos = (dx * lookX + dz * lookZ) / len;
        return cos < Math.cos(Math.toRadians(BEHIND_ANGLE));
    }

    /** 主人眼睛到玄骸脚、腰、头三条线都被方块挡住 */
    static boolean isOccluded(WorldServer level, EntityPlayerMP owner, Vec3d feet) {
        return isOccluded(level, owner, feet, HEIGHT);
    }

    /** 主人眼睛到脚、腰、头（按身高 {@code height} 取）三条线都被方块挡住 */
    static boolean isOccluded(WorldServer level, EntityPlayerMP owner, Vec3d feet, double height) {
        Vec3d eye = owner.getPositionEyes(1.0F);
        double[] heights = {0.2D, height * 0.5D, height - 0.2D};
        for (double h : heights) {
            Vec3d to = feet.addVector(0.0D, h, 0.0D);
            // 不停在液体上、跳过没有碰撞箱的方块，对上 1.20.1 的 COLLIDER + Fluid.NONE
            RayTraceResult hit = level.rayTraceBlocks(eye, to, false, true, false);
            if (hit == null || hit.typeOfHit == RayTraceResult.Type.MISS) {
                return false;
            }
        }
        return true;
    }
}
