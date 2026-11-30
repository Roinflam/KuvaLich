package pers.roinflam.kuvalich.comm;

import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.IntegerArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.arguments.StringArgumentType;
import pers.roinflam.kuvalich.mc112.command.brigadier.builder.LiteralArgumentBuilder;
import pers.roinflam.kuvalich.mc112.command.brigadier.context.CommandContext;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.EntitySelectors;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.bus.event.ServerTickEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppingEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.platform.Services;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import com.github.bsideup.jabel.Desugar;

/**
 * 通讯窗的调试命令，只在开发环境注册（不是开发环境时不注册），挂在 {@code /kuvafx} 下面
 *
 * <ul>
 *   <li>{@code /kuvafx comm <lotus|ordis|lich> <语言键> [标志位]}：给自己发一句。语言值里的 %1$s 填玄骸名、%2$s 填自己的名字；
 *       玄骸那一句用准星指着的玄骸（有的话）的名字和外观；</li>
 *   <li>{@code /kuvafx comm <lotus|ordis|lich> text <整句>}：直接给文字（调排版、测超长句），{@code textf <标志位> <整句>} 带标志位；</li>
 *   <li>{@code /kuvafx comm demo}：依次 Lotus → 玄骸（到场）→ 玄骸接着说 → Ordis（带一段故障），看换人间隔和连说。</li>
 * </ul>
 * <p>标志位是 {@link KuvaComm} 里那几个数加起来：1 插队、2 到场、4 随机嘲讽、8 同时进聊天栏、16 不嘟囔。</p>
 *
 * <p>通用代码：命令在服务端执行，只经 {@link KuvaComm} 发包，不碰客户端类。</p>
 */
@EventBusSubscriber
public final class CommDevCommand {

    /** 找准星指着的玄骸的距离 */
    private static final double PICK_RANGE = 64.0D;

    /** 演示的几句，按服务端 tick 排着发 */
    private static final List<Pending> PENDING = new ArrayList<>();

    private @Desugar record Pending(long dueTick, UUID player, Runnable send) {
    }

    private CommDevCommand() {
    }

    @SubscribeEvent(order = 5)
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        if (!Services.platform().isDevEnv()) {
            return;
        }
        LiteralArgumentBuilder<CommandSourceStack> comm = Commands.literal("comm")
                .then(Commands.literal("demo").executes(CommDevCommand::demo));
        for (CommSpeaker who : CommSpeaker.values()) {
            String name = who.name().toLowerCase(Locale.ROOT);
            comm.then(Commands.literal(name)
                    .then(Commands.literal("text")
                            .then(Commands.argument("line", StringArgumentType.greedyString())
                                    .executes(ctx -> sendText(ctx, who, 0))))
                    .then(Commands.literal("textf")
                            .then(Commands.argument("flags", IntegerArgumentType.integer(0, 31))
                                    .then(Commands.argument("line", StringArgumentType.greedyString())
                                            .executes(ctx -> sendText(ctx, who, IntegerArgumentType.getInteger(ctx, "flags"))))))
                    .then(Commands.argument("key", StringArgumentType.word())
                            .executes(ctx -> sendKey(ctx, who, 0))
                            .then(Commands.argument("flags", IntegerArgumentType.integer(0, 31))
                                    .executes(ctx -> sendKey(ctx, who, IntegerArgumentType.getInteger(ctx, "flags"))))));
        }
        // 和现有的 /kuvafx 根节点合并（同名字面量节点 Brigadier 会并到一起）
        event.getDispatcher().register(Commands.literal("kuvafx")
                .requires(s -> s.hasPermission(2))
                .then(comm));
    }

    private static int sendKey(CommandContext<CommandSourceStack> ctx, CommSpeaker who, int flags)
            throws CommandSyntaxException {
        EntityPlayerMP sp = ctx.getSource().getPlayerOrException();
        String key = StringArgumentType.getString(ctx, "key");
        EntityLivingBase lich = who == CommSpeaker.LICH ? pickLich(sp) : null;
        Component lichName = lich != null ? Component.fromVanilla(lich.getDisplayName()) : Component.translatable(CommSpeaker.LICH.nameKey());
        send(sp, who, lich, Component.translatable(key, lichName, Component.fromVanilla(sp.getDisplayName())), flags);
        return 1;
    }

    private static int sendText(CommandContext<CommandSourceStack> ctx, CommSpeaker who, int flags)
            throws CommandSyntaxException {
        EntityPlayerMP sp = ctx.getSource().getPlayerOrException();
        String line = StringArgumentType.getString(ctx, "line");
        EntityLivingBase lich = who == CommSpeaker.LICH ? pickLich(sp) : null;
        send(sp, who, lich, Component.literal(line), flags);
        return 1;
    }

    private static void send(EntityPlayerMP sp, CommSpeaker who, @Nullable EntityLivingBase lich, Component line, int flags) {
        if (who == CommSpeaker.LICH) {
            KuvaComm.sayLich(sp, lich, line, flags, 0);
        } else {
            KuvaComm.say(sp, who, null, line, flags, null, 0);
        }
    }

    /**
     * 演示：四句的发送时刻错开，免得在客户端队列里等过 8 s 被丢。Lotus 这句约 3.6 s 说完，玄骸在它之后 1.8 s 开窗；
     * 玄骸第二句在第一句说完之前到，接着说；Ordis 在玄骸说完之前到，换人再开窗
     */
    private static int demo(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        EntityPlayerMP sp = ctx.getSource().getPlayerOrException();
        MinecraftServer server = sp.getServer();
        if (server == null) {
            return 0;
        }
        long now = server.getTickCounter();
        UUID id = sp.getUniqueID();
        PENDING.removeIf(p -> p.player().equals(id));
        PENDING.add(new Pending(now, id, () -> withPlayer(server, id, p ->
                KuvaComm.say(p, CommSpeaker.LOTUS, null, Component.literal("Tenno，通讯测试：这是第一句。"), 0, null, 0))));
        PENDING.add(new Pending(now + 4, id, () -> withPlayer(server, id, p ->
                KuvaComm.sayLich(p, pickLich(p), Component.literal("闻到了！这是到场的那一句。"), KuvaComm.ARRIVAL, 0))));
        PENDING.add(new Pending(now + 100, id, () -> withPlayer(server, id, p ->
                KuvaComm.sayLich(p, pickLich(p), Component.literal("同一个人接着说，窗不收。"), 0, 0))));
        PENDING.add(new Pending(now + 180, id, () -> withPlayer(server, id, p ->
                KuvaComm.say(p, CommSpeaker.ORDIS, null, Component.literal("Ordis 收到，<x>测--出错--</x>测试完毕。"), 0, null, 0))));
        ctx.getSource().sendSuccess(() -> Component.literal("comm demo: 4 lines over 9 s"), false);
        return 1;
    }

    private static void withPlayer(MinecraftServer server, UUID id, java.util.function.Consumer<EntityPlayerMP> action) {
        EntityPlayerMP p = server.getPlayerList().getPlayerByUUID(id);
        if (p != null) {
            action.accept(p);
        }
    }

    @SubscribeEvent(order = 14)
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        long now = event.getServer().getTickCounter();
        Iterator<Pending> it = PENDING.iterator();
        List<Runnable> due = new ArrayList<>(2);
        while (it.hasNext()) {
            Pending p = it.next();
            if (now >= p.dueTick()) {
                it.remove();
                due.add(p.send());
            }
        }
        due.forEach(Runnable::run);
    }

    @SubscribeEvent(order = 3)
    public static void onServerStopping(ServerStoppingEvent event) {
        PENDING.clear();
    }

    /** 准星指着的玄骸（中间没被方块挡住）；没有返回 null */
    @Nullable
    private static EntityLivingBase pickLich(EntityPlayerMP sp) {
        Vec3d eye = sp.getPositionEyes(1.0F);
        Vec3d look = sp.getLook(1.0F);
        Vec3d end = eye.add(look.scale(PICK_RANGE));
        RayTraceResult blockHit = sp.world.rayTraceBlocks(eye, end, false, true, false);
        double blockDist = blockHit == null || blockHit.typeOfHit == RayTraceResult.Type.MISS ? Double.MAX_VALUE : eye.distanceTo(blockHit.hitVec);
        AxisAlignedBB box = sp.getEntityBoundingBox().expand(look.x * PICK_RANGE, look.y * PICK_RANGE, look.z * PICK_RANGE).grow(1.0D);
        RayTraceResult eh = pickEntity(sp, eye, end, box);
        if (eh == null || eye.distanceTo(eh.hitVec) > blockDist) {
            return null;
        }
        Entity e = eh.entityHit;
        return e instanceof EntityLivingBase le ? le : null;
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
