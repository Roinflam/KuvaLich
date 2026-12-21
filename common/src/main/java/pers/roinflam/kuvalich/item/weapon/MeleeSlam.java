package pers.roinflam.kuvalich.item.weapon;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.mercy.MercyRules;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.module.weapon.WeaponCombatHandler;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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
    private static final Map<ServerPlayer, Dive> DIVES = new ConcurrentHashMap<>();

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
    public record Plan(Vec3 target, boolean ground, double landY) {
        public double drop(Vec3 feet) {
            return feet.y - landY;
        }
    }

    // 两端各算一遍：客户端只用来决定是否吞掉这次左键，真正的轨迹以服务端为准。
    public static Plan plan(Player player) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 feet = player.position();
        Vec3 look = player.getLookAngle();
        double half = player.getBbWidth() / 2 + .05;
        BlockHitResult sight = level.clip(new ClipContext(eye, eye.add(look.scale(AIM_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean hit = sight.getType() != HitResult.Type.MISS;
        boolean ground = hit && sight.getDirection() == Direction.UP;
        Vec3 aim = hit ? sight.getLocation() : eye.add(look.scale(AIM_RANGE));
        if (hit && !ground) aim = aim.add(Vec3.atLowerCornerOf(sight.getDirection().getNormal()).scale(half));
        if (aim.y > feet.y) {
            aim = new Vec3(aim.x, feet.y, aim.z);
            ground = false;
        }
        Vec3 path = aim.subtract(feet);
        if (path.lengthSqr() > MAX_REACH * MAX_REACH) {
            aim = feet.add(path.normalize().scale(MAX_REACH));
            ground = false;
        }
        // 视线越过矮墙时，脚下那条线会先撞墙：停在墙前再落下。
        Vec3 lift = new Vec3(0, .1, 0);
        BlockHitResult body = level.clip(new ClipContext(feet.add(lift), aim.add(lift),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (body.getType() != HitResult.Type.MISS && body.getLocation().distanceToSqr(aim.add(lift)) > .09) {
            if (body.getDirection() == Direction.UP) {
                aim = body.getLocation().subtract(lift);
                ground = true;
            } else {
                aim = body.getLocation().subtract(lift)
                        .add(Vec3.atLowerCornerOf(body.getDirection().getNormal()).scale(half));
                ground = false;
            }
        }
        double landY = aim.y;
        if (!ground) {
            BlockHitResult below = level.clip(new ClipContext(aim, aim.subtract(0, 64, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            landY = below.getType() == HitResult.Type.MISS ? aim.y - 64 : below.getLocation().y;
        }
        return new Plan(aim, ground, landY);
    }

    private static final class Dive {
        final ResourceKey<Level> dimension;
        final WeaponTrait trait;
        final Weight weight;
        final ItemStack stack;
        final int slot;
        final int started;
        final double attack;
        final Vec3 origin;
        final Vec3 target;
        final int lineTicks;
        Vec3 dropAt;
        Vec3 previous;
        boolean falling;
        double closest;
        int progressed;
        int ended = -1;

        Dive(ServerPlayer player, WeaponTrait trait, Plan plan) {
            this.dimension = player.level().dimension();
            this.trait = trait;
            this.weight = Weight.of(trait);
            this.stack = player.getMainHandItem();
            this.slot = player.getInventory().selected;
            this.started = player.tickCount;
            this.attack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            this.origin = this.previous = player.position();
            this.target = this.dropAt = plan.target();
            this.closest = origin.distanceTo(target);
            this.progressed = started;
            this.lineTicks = (int) Math.ceil(closest / SPEED) + 6;
        }

        boolean valid(ServerPlayer player) {
            int age = player.tickCount - started;
            if (ended >= 0 || age < 0 || age > lineTicks + DROP_TICKS || dimension != player.level().dimension()
                    || player.getInventory().selected != slot || player.getMainHandItem() != stack
                    || stack.isEmpty() || WeaponTrait.of(stack.getItem()) != trait || !available(player)) return false;
            Vec3 at = player.position();
            Vec3 step = at.subtract(previous);
            if (step.lengthSqr() > (SPEED * 1.8 + .5) * (SPEED * 1.8 + .5) || at.y > origin.y + 1.35) return false;
            // 只认沿着服务端算好的线段和落点竖线移动；客户端偏离太多就视为中断，不结算。
            Vec3 column = new Vec3(dropAt.x, at.y, dropAt.z);
            boolean onColumn = at.distanceToSqr(column) <= 4 && at.y <= dropAt.y + 1.35;
            return onColumn || !falling && offLine(at) <= LINE_SLACK;
        }

        double offLine(Vec3 at) {
            Vec3 line = target.subtract(origin);
            double length = line.lengthSqr();
            if (length < 1e-6) return at.distanceTo(origin);
            double t = Math.max(0, Math.min(1, at.subtract(origin).dot(line) / length));
            return at.distanceTo(origin.add(line.scale(t)));
        }

        Vec3 steer(ServerPlayer player) {
            Vec3 at = player.position();
            double left = at.distanceTo(target);
            if (left < closest - .2) {
                closest = left;
                progressed = player.tickCount;
            }
            // 起手头几刻客户端还没收到速度，之后连续几刻没靠近落点就是被挡住了，原地落下。
            if (!falling && (left <= SPEED || player.tickCount - started > 3 && player.tickCount - progressed > 4)) {
                falling = true;
                if (left > SPEED) {
                    dropAt = at;
                    return new Vec3(0, -SPEED, 0);
                }
                Vec3 rest = target.subtract(at);
                return new Vec3(rest.x, Math.min(rest.y, 0) - .4, rest.z);
            }
            if (falling) return new Vec3(0, -SPEED, 0);
            return target.subtract(at).scale(SPEED / Math.max(left, 1e-6));
        }

        boolean landed(ServerPlayer player) {
            return player.onGround() && origin.y - player.getY() > .005 && supported(player, .0625);
        }

        void effect(ServerPlayer player, int phase, double radius) {
            KuvaFx.near(player.serverLevel(), player.position(), 48, FxId.WEAPON_SLAM,
                    player, trait.id | (phase << 8), (int) Math.round(radius * 100));
        }
    }

    private static boolean available(Player player) {
        return MercyRules.canAct(player) && !player.isRemoved() && !player.isUsingItem() && !player.noPhysics
                && !player.getAbilities().flying && !player.isFallFlying() && !player.isNoGravity()
                && !player.isSwimming() && !player.isInWaterOrBubble() && !player.isInLava()
                && !player.onClimbable() && !player.isInPowderSnow && !player.isAutoSpinAttack()
                && (!(player instanceof ServerPlayer server) || !MercyServer.isBusy(server));
    }

    // 脚底薄片检测碰撞面的实际高度，允许半砖和台阶，不把贴身的墙或生物当作地面。
    private static boolean supported(Player player, double depth) {
        AABB box = player.getBoundingBox();
        AABB feet = new AABB(box.minX + .0001, box.minY - depth, box.minZ + .0001,
                box.maxX - .0001, box.minY + .001, box.maxZ - .0001);
        for (VoxelShape shape : player.level().getBlockCollisions(player, feet)) {
            double top = shape.max(Direction.Axis.Y);
            if (top <= box.minY + .001 && top >= box.minY - depth) return true;
        }
        return false;
    }

    public static boolean canStart(Player player) {
        if (player.onGround() || !(player.getXRot() >= 25 && player.getXRot() <= 90)
                || !Float.isFinite(player.getYRot()) || WeaponTrait.of(player.getMainHandItem().getItem()) == null
                || !available(player) || supported(player, .005)) return false;
        if (player instanceof ServerPlayer server) {
            Dive dive = DIVES.get(server);
            if (dive != null && (dive.ended < 0 || server.tickCount - dive.ended < RECOVERY_TICKS)) return false;
        }
        return plan(player).drop(player.position()) >= MIN_DROP;
    }

    public static boolean start(ServerPlayer player) {
        if (!canStart(player)) return false;
        WeaponTrait trait = WeaponTrait.of(player.getMainHandItem().getItem());
        if (trait == null) return false;
        Dive dive = new Dive(player, trait, plan(player));
        DIVES.put(player, dive);
        player.setDeltaMovement(dive.steer(player));
        player.hurtMarked = true;
        player.resetAttackStrengthTicker();
        dive.effect(player, 0, dive.weight.radius);
        return true;
    }

    public static boolean active(ServerPlayer player) {
        Dive dive = DIVES.get(player);
        return dive != null && dive.ended < 0;
    }

    public static boolean protects(ServerPlayer player) {
        Dive dive = DIVES.get(player);
        return dive != null && dive.valid(player) && (!player.onGround() || dive.landed(player));
    }

    public static void tick(ServerPlayer player) {
        Dive dive = DIVES.get(player);
        if (dive == null) return;
        if (dive.ended >= 0) {
            if (player.tickCount - dive.ended >= RECOVERY_TICKS) DIVES.remove(player, dive);
            return;
        }
        if (!dive.valid(player) || player.onGround() && !dive.landed(player)) {
            dive.ended = player.tickCount;
            if (!player.isRemoved() && player.level().dimension() == dive.dimension) {
                dive.effect(player, 2, dive.weight.radius);
            }
            return;
        }
        if (!player.onGround()) {
            dive.previous = player.position();
            // 原版只在受击时同步一次速度，客户端随后按重力和空气阻力走抛物线；逐刻下发才能走成直线。
            player.setDeltaMovement(dive.steer(player));
            player.hurtMarked = true;
            return;
        }
        // 伤害事件可能重入。先消费落点，恢复期独立于右键技能冷却。
        dive.ended = player.tickCount;
        player.fallDistance = 0;
        impact(player, dive);
    }

    private static void impact(ServerPlayer player, Dive dive) {
        double drop = Math.min(8, dive.origin.y - player.getY());
        double radius = dive.weight.radius + drop * .1;
        dive.effect(player, 1, radius);
        double attack = Math.min(dive.attack, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (!Double.isFinite(attack) || attack <= 0) return;
        double power = attack * (dive.weight.power + drop * .075);
        for (LivingEntity target : MeleeHit.nearby(player, player, radius, 8,
                e -> !(e instanceof KuvaLarvlingEntity) && Math.abs(e.getY() - player.getY()) <= 2.25
                        && MeleeHit.enemy(player, e))) {
            double strength = 1 - .30 * target.distanceTo(player) / radius;
            if (WeaponCombatHandler.secondaryHit(player, target, (float) (strength * power))
                    && target.isAlive()) {
                target.knockback(dive.weight.impulse * strength, player.getX() - target.getX(),
                        player.getZ() - target.getZ());
            }
        }
    }

    public static void clear(ServerPlayer player) {
        Dive dive = DIVES.remove(player);
        if (dive != null && dive.ended < 0 && !player.isRemoved() && player.level().dimension() == dive.dimension) {
            dive.effect(player, 2, dive.weight.radius);
        }
    }
}
