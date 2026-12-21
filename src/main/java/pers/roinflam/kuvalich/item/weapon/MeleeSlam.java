package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.mercy.MercyRules;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;
import static pers.roinflam.kuvalich.mc112.entity.Entities.isRemoved;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import com.github.bsideup.jabel.Desugar;

/** 客户端只请求起手。落点、俯冲速度、持有物、位移和触地均由服务端计算和核对。 */
public final class MeleeSlam {
    private static final int RECOVERY_TICKS = 10;
    // 原地起跳最高约 1.25 格，低于这个落差不让发动，免得小跳连刷范围伤害。
    public static final double MIN_DROP = 1.4;
    public static final double MAX_REACH = 16;
    private static final double AIM_RANGE = 24;
    public static final double SPEED = 2.2;
    private static final int DROP_TICKS = 40;
    private static final double LINE_SLACK = 2.5;
    private static final Map<EntityPlayerMP, Dive> DIVES = new ConcurrentHashMap<>();

    private MeleeSlam() {
    }

    private enum Weight {
        LIGHT(2.85, 1.15, .26),
        MEDIUM(3.45, 1.25, .38),
        HEAVY(4.10, 1.38, .52);

        final double radius;
        final double power;
        final double impulse;

        Weight(double radius, double power, double impulse) {
            this.radius = radius;
            this.power = power;
            this.impulse = impulse;
        }

        static Weight of(WeaponTrait trait) {
            return switch (trait) {
                case DESTREZA_PRIME, MACHETE -> LIGHT;
                case GUANDAO_PRIME, CAUSTACYST, REAPER_PRIME, PENNANT -> MEDIUM;
                case ARCA_TITRON, GRAM_PRIME, KUVA_SHILDEG, PARACESIS, PRISMA_VERITUX, SANCTI_MAGISTAR, VITRICA -> HEAVY;
            };
        }
    }

    /** 准星落点。{@code ground} 为假时先飞到 target，再垂直落下。 */
    public @Desugar record Plan(Vec3d target, boolean ground, double landY) {
        public double drop(Vec3d feet) {
            return feet.y - landY;
        }
    }

    // 两端各算一遍：客户端只用来决定是否吞掉这次左键，真正的轨迹以服务端为准。
    public static Plan plan(EntityPlayer player) {
        World level = player.world;
        Vec3d eye = player.getPositionEyes(1.0F);
        Vec3d feet = player.getPositionVector();
        Vec3d look = player.getLookVec();
        double half = player.width / 2 + .05;
        RayTraceResult sight = clip(level, eye, eye.add(look.scale(AIM_RANGE)));
        boolean hit = sight != null;
        boolean ground = hit && sight.sideHit == EnumFacing.UP;
        Vec3d aim = hit ? sight.hitVec : eye.add(look.scale(AIM_RANGE));
        if (hit && !ground) aim = aim.add(new Vec3d(sight.sideHit.getDirectionVec()).scale(half));
        if (aim.y > feet.y) {
            aim = new Vec3d(aim.x, feet.y, aim.z);
            ground = false;
        }
        Vec3d path = aim.subtract(feet);
        if (path.lengthSquared() > MAX_REACH * MAX_REACH) {
            aim = feet.add(path.normalize().scale(MAX_REACH));
            ground = false;
        }
        // 视线越过矮墙时，脚下那条线会先撞墙：停在墙前再落下。
        Vec3d lift = new Vec3d(0, .1, 0);
        RayTraceResult body = clip(level, feet.add(lift), aim.add(lift));
        if (body != null && body.hitVec.squareDistanceTo(aim.add(lift)) > .09) {
            if (body.sideHit == EnumFacing.UP) {
                aim = body.hitVec.subtract(lift);
                ground = true;
            } else {
                aim = body.hitVec.subtract(lift)
                        .add(new Vec3d(body.sideHit.getDirectionVec()).scale(half));
                ground = false;
            }
        }
        double landY = aim.y;
        if (!ground) {
            RayTraceResult below = clip(level, aim, aim.subtract(0, 64, 0));
            landY = below == null ? aim.y - 64 : below.hitVec.y;
        }
        return new Plan(aim, ground, landY);
    }

    // 只认有碰撞箱的方块，不停在液体上，对应 1.20.1 的 ClipContext.Block.COLLIDER + Fluid.NONE。
    private static @Nullable RayTraceResult clip(World level, Vec3d from, Vec3d to) {
        RayTraceResult hit = level.rayTraceBlocks(from, to, false, true, false);
        return hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK ? hit : null;
    }

    private static final class Dive {
        final int dimension;
        final WeaponTrait trait;
        final Weight weight;
        final ItemStack stack;
        final int slot;
        final int started;
        final double attack;
        final Vec3d origin;
        final Vec3d target;
        final int lineTicks;
        Vec3d dropAt;
        Vec3d previous;
        boolean falling;
        double closest;
        int progressed;
        int ended = -1;

        Dive(EntityPlayerMP player, WeaponTrait trait, Plan plan) {
            this.dimension = player.dimension;
            this.trait = trait;
            this.weight = Weight.of(trait);
            this.stack = player.getHeldItemMainhand();
            this.slot = player.inventory.currentItem;
            this.started = player.ticksExisted;
            this.attack = player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
            this.origin = this.previous = player.getPositionVector();
            this.target = this.dropAt = plan.target();
            this.closest = origin.distanceTo(target);
            this.progressed = started;
            this.lineTicks = (int) Math.ceil(closest / SPEED) + 6;
        }

        boolean valid(EntityPlayerMP player) {
            int age = player.ticksExisted - started;
            if (ended >= 0 || age < 0 || age > lineTicks + DROP_TICKS || dimension != player.dimension
                    || player.inventory.currentItem != slot || player.getHeldItemMainhand() != stack
                    || stack.isEmpty() || WeaponTrait.of(stack.getItem()) != trait || !available(player)) return false;
            Vec3d at = player.getPositionVector();
            Vec3d step = at.subtract(previous);
            if (step.lengthSquared() > (SPEED * 1.8 + .5) * (SPEED * 1.8 + .5) || at.y > origin.y + 1.35) return false;
            // 只认沿着服务端算好的线段和落点竖线移动；客户端偏离太多就视为中断，不结算。
            Vec3d column = new Vec3d(dropAt.x, at.y, dropAt.z);
            boolean onColumn = at.squareDistanceTo(column) <= 4 && at.y <= dropAt.y + 1.35;
            return onColumn || !falling && offLine(at) <= LINE_SLACK;
        }

        double offLine(Vec3d at) {
            Vec3d line = target.subtract(origin);
            double length = line.lengthSquared();
            if (length < 1e-6) return at.distanceTo(origin);
            double t = Math.max(0, Math.min(1, at.subtract(origin).dotProduct(line) / length));
            return at.distanceTo(origin.add(line.scale(t)));
        }

        Vec3d steer(EntityPlayerMP player) {
            Vec3d at = player.getPositionVector();
            double left = at.distanceTo(target);
            if (left < closest - .2) {
                closest = left;
                progressed = player.ticksExisted;
            }
            // 起手头几刻客户端还没收到速度，之后连续几刻没靠近落点就是被挡住了，原地落下。
            if (!falling && (left <= SPEED || player.ticksExisted - started > 3 && player.ticksExisted - progressed > 4)) {
                falling = true;
                if (left > SPEED) {
                    dropAt = at;
                    return new Vec3d(0, -SPEED, 0);
                }
                Vec3d rest = target.subtract(at);
                return new Vec3d(rest.x, Math.min(rest.y, 0) - .4, rest.z);
            }
            if (falling) return new Vec3d(0, -SPEED, 0);
            return target.subtract(at).scale(SPEED / Math.max(left, 1e-6));
        }

        boolean landed(EntityPlayerMP player) {
            return player.onGround && origin.y - player.posY > .005 && supported(player, .0625);
        }

        void effect(EntityPlayerMP player, int phase, double radius) {
            KuvaFx.near((WorldServer) player.world, player.getPositionVector(), 48, FxId.WEAPON_SLAM,
                    player, trait.id | (phase << 8), (int) Math.round(radius * 100));
        }
    }

    private static boolean available(EntityPlayer player) {
        // 1.12.2 没有游泳姿态、细雪和激流
        return MercyRules.canAct(player) && !isRemoved(player) && !player.isHandActive() && !player.noClip
                && !player.capabilities.isFlying && !player.isElytraFlying() && !player.hasNoGravity()
                && !player.isInWater() && !player.isInLava() && !player.isOnLadder()
                && (!(player instanceof EntityPlayerMP server) || !MercyServer.isBusy(server));
    }

    // 脚底薄片检测碰撞面的实际高度，允许半砖和台阶，不把贴身的墙或生物当作地面。
    private static boolean supported(EntityPlayer player, double depth) {
        AxisAlignedBB box = player.getEntityBoundingBox();
        AxisAlignedBB feet = new AxisAlignedBB(box.minX + .0001, box.minY - depth, box.minZ + .0001,
                box.maxX - .0001, box.minY + .001, box.maxZ - .0001);
        List<AxisAlignedBB> shapes = new ArrayList<>();
        World level = player.world;
        for (BlockPos pos : BlockPos.getAllInBoxMutable(
                new BlockPos(MathHelper.floor(feet.minX), MathHelper.floor(feet.minY) - 1, MathHelper.floor(feet.minZ)),
                new BlockPos(MathHelper.floor(feet.maxX), MathHelper.floor(feet.maxY), MathHelper.floor(feet.maxZ)))) {
            if (!level.isBlockLoaded(pos)) continue;
            IBlockState state = level.getBlockState(pos);
            state.addCollisionBoxToList(level, pos, feet, shapes, player, false);
        }
        for (AxisAlignedBB shape : shapes) {
            double top = shape.maxY;
            if (top <= box.minY + .001 && top >= box.minY - depth) return true;
        }
        return false;
    }

    public static boolean canStart(EntityPlayer player) {
        if (player.onGround || !(player.rotationPitch >= 25 && player.rotationPitch <= 90)
                || !Float.isFinite(player.rotationYaw) || WeaponTrait.of(player.getHeldItemMainhand().getItem()) == null
                || !available(player) || supported(player, .005)) return false;
        if (player instanceof EntityPlayerMP server) {
            Dive dive = DIVES.get(server);
            if (dive != null && (dive.ended < 0 || server.ticksExisted - dive.ended < RECOVERY_TICKS)) return false;
        }
        return plan(player).drop(player.getPositionVector()) >= MIN_DROP;
    }

    public static boolean start(EntityPlayerMP player) {
        if (!canStart(player)) return false;
        WeaponTrait trait = WeaponTrait.of(player.getHeldItemMainhand().getItem());
        if (trait == null) return false;
        Dive dive = new Dive(player, trait, plan(player));
        DIVES.put(player, dive);
        push(player, dive.steer(player));
        player.resetCooldown();
        dive.effect(player, 0, dive.weight.radius);
        return true;
    }

    private static void push(EntityPlayerMP player, Vec3d motion) {
        player.motionX = motion.x;
        player.motionY = motion.y;
        player.motionZ = motion.z;
        player.velocityChanged = true;
    }

    public static boolean active(EntityPlayerMP player) {
        Dive dive = DIVES.get(player);
        return dive != null && dive.ended < 0;
    }

    public static boolean protects(EntityPlayerMP player) {
        Dive dive = DIVES.get(player);
        return dive != null && dive.valid(player) && (!player.onGround || dive.landed(player));
    }

    public static void tick(EntityPlayerMP player) {
        Dive dive = DIVES.get(player);
        if (dive == null) return;
        if (dive.ended >= 0) {
            if (player.ticksExisted - dive.ended >= RECOVERY_TICKS) DIVES.remove(player, dive);
            return;
        }
        if (!dive.valid(player) || player.onGround && !dive.landed(player)) {
            dive.ended = player.ticksExisted;
            if (!isRemoved(player) && player.dimension == dive.dimension) {
                dive.effect(player, 2, dive.weight.radius);
            }
            return;
        }
        if (!player.onGround) {
            dive.previous = player.getPositionVector();
            // 原版只在受击时同步一次速度，客户端随后按重力和空气阻力走抛物线；逐刻下发才能走成直线。
            push(player, dive.steer(player));
            return;
        }
        // 伤害事件可能重入。先消费落点，恢复期独立于右键技能冷却。
        dive.ended = player.ticksExisted;
        player.fallDistance = 0;
        impact(player, dive);
    }

    private static void impact(EntityPlayerMP player, Dive dive) {
        double drop = Math.min(8, dive.origin.y - player.posY);
        double radius = dive.weight.radius + drop * .1;
        dive.effect(player, 1, radius);
        double attack = Math.min(dive.attack, player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
        if (!Double.isFinite(attack) || attack <= 0) return;
        double power = attack * (dive.weight.power + drop * .075);
        for (EntityLivingBase target : MeleeHit.nearby(player, player, radius, 8,
                e -> !(e instanceof KuvaLarvlingEntity) && Math.abs(e.posY - player.posY) <= 2.25
                        && MeleeHit.enemy(player, e))) {
            double strength = 1 - .30 * target.getDistance(player) / radius;
            if (WeaponCombatHandler.secondaryHit(player, target, (float) (strength * power))
                    && target.isEntityAlive()) {
                target.knockBack(player, (float) (dive.weight.impulse * strength), player.posX - target.posX,
                        player.posZ - target.posZ);
            }
        }
    }

    public static void clear(EntityPlayerMP player) {
        Dive dive = DIVES.remove(player);
        if (dive != null && dive.ended < 0 && !isRemoved(player) && player.dimension == dive.dimension) {
            dive.effect(player, 2, dive.weight.radius);
        }
    }
}
