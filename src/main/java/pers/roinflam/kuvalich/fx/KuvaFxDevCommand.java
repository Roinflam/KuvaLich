package pers.roinflam.kuvalich.fx;

import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.IntegerArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.StringArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.builder.ArgumentBuilder;
import pers.roinflam.kuvalich.mc112.command.brigadier.context.CommandContext;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.mc112.command.SharedSuggestionProvider;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import javax.annotation.Nullable;
import net.minecraft.util.EntitySelectors;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.bus.event.ServerTickEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.platform.Services;

import java.util.Arrays;
import com.github.bsideup.jabel.Desugar;

/**
 * 开发环境里的调试命令，正式版里没有（不是开发环境时不注册）
 *
 * <ul>
 *   <li>{@code /kuvafx <效果名或编号> [a] [b]}：以准星指着的实体（16 格内）或方块为原点，
 *       走这个效果正式的发送方式发一个效果包；什么都没指着就以自己为原点。</li>
 *   <li>{@code /kuvafx lag <毫秒>}：服务端每个 tick 末尾多睡这么久，用来模拟服务器掉 TPS，0 关闭。</li>
 * </ul>
 */
@EventBusSubscriber
public final class KuvaFxDevCommand {

    /** 服务端每 tick 额外睡眠的毫秒数（只有调试命令能设，正式版里恒为 0） */
    private static volatile int lagMs = 0;

    private KuvaFxDevCommand() {
    }

    /** 发送方式：附近范围 / 追踪实体 / 只给一个玩家 */
    private enum Mode {
        NEAR, TRACKING, PLAYER
    }

    private @Desugar record Route(Mode mode, double radius, boolean entity) {
        static Route near(double radius, boolean entity) {
            return new Route(Mode.NEAR, radius, entity);
        }

        static Route tracking() {
            return new Route(Mode.TRACKING, 0.0D, true);
        }

        static Route player() {
            return new Route(Mode.PLAYER, 0.0D, false);
        }
    }

    /** 每个效果正式的发送方式（范围按声音的衰减距离定） */
    private static Route routeOf(FxId id) {
        return switch (id) {
            case LICH_SUMMON, REQUIEM_SUCCESS, REQUIEM_FAIL -> Route.near(64.0D, true);
            case LICH_DEATH, LICH_DOWNED, MERCY_BEGIN, MERCY_STAB, LICH_EXPIRE, LICH_ARRIVE, LICH_DEPART -> Route.near(48.0D, true);
            case KUVA_STATE -> Route.near(32.0D, true);
            case CONFISCATE -> Route.near(16.0D, false);
            case GAS_CLOUD -> Route.near(32.0D, false);
            case MODULE_REVEAL -> Route.near(16.0D, true);
            case LICH_COMM, RIDDLE_SOLVED, RANK_UP -> Route.player();
            case DEV_SHOWCASE -> Route.near(64.0D, false);
            default -> Route.tracking();
        };
    }

    @SubscribeEvent(order = 4)
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        if (!Services.platform().isDevEnv()) {
            return;
        }
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        ArgumentBuilder<CommandSourceStack, ?> lag = Commands.literal("lag")
                .then(Commands.argument("ms", IntegerArgumentType.integer(0, 2000)).executes(ctx -> {
                    lagMs = IntegerArgumentType.getInteger(ctx, "ms");
                    ctx.getSource().sendSuccess(() -> Component.literal("server tick lag = " + lagMs + " ms"), false);
                    return lagMs;
                }));
        d.register(Commands.literal("kuvafx")
                .requires(s -> s.hasPermission(2))
                .then(lag)
                .then(Commands.argument("fx", StringArgumentType.word())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                Arrays.stream(FxId.values()).map(Enum::name), b))
                        .executes(ctx -> send(ctx, 0, 0))
                        .then(Commands.argument("a", IntegerArgumentType.integer())
                                .executes(ctx -> send(ctx, IntegerArgumentType.getInteger(ctx, "a"), 0))
                                .then(Commands.argument("b", IntegerArgumentType.integer())
                                        .executes(ctx -> send(ctx, IntegerArgumentType.getInteger(ctx, "a"),
                                                IntegerArgumentType.getInteger(ctx, "b")))))));
    }

    private static FxId parse(String s) {
        for (FxId f : FxId.values()) {
            if (f.name().equalsIgnoreCase(s)) {
                return f;
            }
        }
        try {
            return FxId.byId(Integer.parseInt(s));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int send(CommandContext<CommandSourceStack> ctx, int a, int b) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        EntityPlayerMP sp = src.getPlayerOrException();
        String name = StringArgumentType.getString(ctx, "fx");
        FxId id = parse(name);
        if (id == null) {
            src.sendFailure(Component.literal("unknown fx: " + name));
            return 0;
        }
        // 找准星指着的东西：16 格内的实体优先，其次方块，都没有就以自己为原点
        Vec3d eye = sp.getPositionEyes(1.0F);
        Vec3d look = sp.getLook(1.0F);
        Vec3d end = eye.add(look.scale(16.0D));
        WorldServer level = sp.getServerWorld();
        RayTraceResult blockHit = level.rayTraceBlocks(eye, end, false, false, false);
        double blockDist = blockHit == null || blockHit.typeOfHit == RayTraceResult.Type.MISS ? Double.MAX_VALUE : eye.distanceTo(blockHit.hitVec);
        AxisAlignedBB box = sp.getEntityBoundingBox().expand(look.x * 16.0D, look.y * 16.0D, look.z * 16.0D).grow(1.0D);
        RayTraceResult eh = pickEntity(sp, eye, end, box);
        Entity target = null;
        Vec3d origin = sp.getPositionVector().addVector(0.0D, sp.height * 0.5D, 0.0D);
        if (eh != null && eye.distanceTo(eh.hitVec) <= blockDist) {
            target = eh.entityHit;
            origin = target.getPositionVector().addVector(0.0D, target.height * 0.5D, 0.0D);
        } else if (blockDist != Double.MAX_VALUE) {
            origin = blockHit.hitVec;
        }

        Route route = routeOf(id);
        switch (route.mode()) {
            case TRACKING -> KuvaFx.tracking(target != null ? target : sp, id, a, b);
            case NEAR -> KuvaFx.near(level, origin, route.radius(), id,
                    route.entity() && target != null ? target.getEntityId() : -1, a, b);
            case PLAYER -> KuvaFx.player(sp, id, origin, -1, a, b);
        }
        src.sendSuccess(() -> Component.literal("fx " + id + " (" + route.mode() + ") a=" + a + " b=" + b), false);
        return 1;
    }

    /** 模拟掉 TPS：每个 tick 末尾多睡一会儿 */
    @SubscribeEvent(order = 12)
    public static void onServerTick(ServerTickEvent.Post event) {
        int ms = lagMs;
        if (ms > 0) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // 1.12.2 没有 ClipContext / ProjectileUtil：方块用 rayTraceBlocks（没打中给 null），实体照 1.20.1 的
    // getEntityHitResult 逐个拿碰撞箱加拾取半径和视线求交，取最近的
    @Nullable
    private static RayTraceResult pickEntity(EntityPlayerMP sp, Vec3d eye, Vec3d end, AxisAlignedBB box) {
        Entity best = null;
        Vec3d bestHit = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : sp.world.getEntitiesInAABBexcluding(sp, box,
                c -> c != null && EntitySelectors.NOT_SPECTATING.apply(c) && c.canBeCollidedWith())) {
            RayTraceResult hit = e.getEntityBoundingBox().grow(e.getCollisionBorderSize()).calculateIntercept(eye, end);
            if (hit != null) {
                double d = eye.squareDistanceTo(hit.hitVec);
                if (d < bestDist) {
                    best = e;
                    bestHit = hit.hitVec;
                    bestDist = d;
                }
            }
        }
        return best == null ? null : new RayTraceResult(best, bestHit);
    }
}
