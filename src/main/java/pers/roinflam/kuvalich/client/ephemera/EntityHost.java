package pers.roinflam.kuvalich.client.ephemera;

import pers.roinflam.kuvalich.mc112.math.Mth;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** 把一个活物包成宿主；渲染器每帧复用同一个，绑到哪只就读哪只 */
public final class EntityHost implements EphemeraHost {

    /** 腾空时往下找地面的深度（格）。更深的坑由 FxMotion 当悬空处理，贴地层跟着脚走 */
    private static final double GROUND_PROBE = 4.0D;

    private EntityLivingBase e;
    private float pt;
    private boolean self;
    private double x, y, z;
    private boolean humanoid;

    public EntityHost bind(EntityLivingBase entity, float partialTick, boolean isSelf) {
        this.e = entity;
        this.pt = partialTick;
        this.self = isSelf;
        this.x = Mth.lerp(partialTick, entity.lastTickPosX, entity.posX);
        this.y = Mth.lerp(partialTick, entity.lastTickPosY, entity.posY);
        this.z = Mth.lerp(partialTick, entity.lastTickPosZ, entity.posZ);
        this.humanoid = false;
        return this;
    }

    /** 渲染器判断过这只画的是原版人形模型时再调；手腕挂点才按原版摆臂公式算 */
    public EntityHost humanoid(boolean v) {
        this.humanoid = v;
        return this;
    }

    @Override
    public int id() {
        return e.getEntityId();
    }

    @Override
    public double x() {
        return x;
    }

    @Override
    public double y() {
        return y;
    }

    @Override
    public double z() {
        return z;
    }

    @Override
    public float bodyYaw() {
        return Mth.rotLerp(pt, e.prevRenderYawOffset, e.renderYawOffset);
    }

    @Override
    public float width() {
        return e.width;
    }

    @Override
    public float height() {
        return e.height;
    }

    @Override
    public double vx() {
        return e.posX - e.lastTickPosX;
    }

    @Override
    public double vy() {
        return e.posY - e.lastTickPosY;
    }

    @Override
    public double vz() {
        return e.posZ - e.lastTickPosZ;
    }

    @Override
    public Pose pose() {
        return poseOf(e);
    }

    /** 1.12.2 没有姿态字段，照 1.20.1 Player.updatePlayerPose 的先后拼；没有游泳、爬行、激流 */
    static Pose poseOf(EntityLivingBase e) {
        if (e.isElytraFlying()) {
            return Pose.FLY;
        }
        if (e instanceof EntityPlayer p && p.isPlayerSleeping()) {
            return Pose.SLEEP;
        }
        if (e.isSneaking() && !(e instanceof EntityPlayer p && p.capabilities.isFlying)) {
            return Pose.CROUCH;
        }
        return Pose.STAND;
    }

    /** 骑乘时看坐骑着没着地：人坐在鞍上永远是腾空的 */
    @Override
    public boolean onGround() {
        return e.isRiding() ? e.getLowestRidingEntity().onGround : e.onGround;
    }

    @Override
    public double groundY() {
        if (e.onGround) {
            return e.posY;
        }
        // 按脚底整块包围盒往下找：站在两格之间、半砖、栅栏、地毯上，或者脚底这一列刚好是坑时，只看中心一列会判错
        double hw = Math.max(0.05D, e.width * 0.5D - 1.0E-3D);
        AxisAlignedBB probe = new AxisAlignedBB(x - hw, y - GROUND_PROBE, z - hw, x + hw, y + 0.01D, z + hw);
        double best = Double.NaN;
        World w = e.world;
        int x1 = (int) Math.floor(probe.maxX) + 1, y1 = (int) Math.floor(probe.maxY) + 1, z1 = (int) Math.floor(probe.maxZ) + 1;
        for (BlockPos.MutableBlockPos pos : BlockPos.getAllInBoxMutable((int) Math.floor(probe.minX) - 1,
                (int) Math.floor(probe.minY) - 1, (int) Math.floor(probe.minZ) - 1, x1, y1, z1)) {
            double top = shapeTop(w, pos, probe);
            if (top <= y + 1.0E-3D && (Double.isNaN(best) || top > best)) {
                best = top;
            }
        }
        return best;
    }

    @Override
    public boolean riding() {
        return e.isRiding();
    }

    @Override
    public boolean flying() {
        return e instanceof EntityPlayer p && p.capabilities.isFlying;
    }

    @Override
    public boolean inFluid() {
        return e.isInWater() || e.isInLava();
    }

    @Override
    public boolean climbing() {
        return e.isOnLadder();
    }

    @Override
    public double vehicleY() {
        if (!e.isRiding()) {
            return Double.NaN;
        }
        Entity v = e.getLowestRidingEntity();
        return Mth.lerp(pt, v.lastTickPosY, v.posY);
    }

    @Override
    public float limbSwing() {
        return e.limbSwing - e.limbSwingAmount * (1.0F - pt);
    }

    @Override
    public float limbSwingAmount() {
        return Math.min(1.0F, Mth.lerp(pt, e.prevLimbSwingAmount, e.limbSwingAmount));
    }

    @Override
    public boolean humanoidArms() {
        return humanoid;
    }

    @Override
    public float swing() {
        return e.getSwingProgress(pt);
    }

    @Override
    public float hurt() {
        return e.maxHurtTime > 0 ? (float) e.hurtTime / e.maxHurtTime : 0.0F;
    }

    @Override
    public boolean self() {
        return self;
    }

    private static final List<AxisAlignedBB> BOXES = new ArrayList<>();

    /**
     * 这一格的碰撞形状和探测盒相交时返回整个形状的顶，否则 NaN。
     * 1.20.1 的 getBlockCollisions 按整块形状给，台阶这类一部分高于脚底的整块不算，所以不能逐个小盒子取顶。
     */
    private double shapeTop(World w, BlockPos pos, AxisAlignedBB probe) {
        IBlockState state = w.getBlockState(pos);
        if (state.getMaterial() == Material.AIR) {
            return Double.NaN;
        }
        BOXES.clear();
        state.addCollisionBoxToList(w, pos, probe, BOXES, e, false);
        if (BOXES.isEmpty()) {
            return Double.NaN;
        }
        BOXES.clear();
        state.addCollisionBoxToList(w, pos, new AxisAlignedBB(pos).grow(1.0D), BOXES, e, false);
        double top = Double.NaN;
        for (AxisAlignedBB box : BOXES) {
            if (Double.isNaN(top) || box.maxY > top) {
                top = box.maxY;
            }
        }
        return top;
    }
}
