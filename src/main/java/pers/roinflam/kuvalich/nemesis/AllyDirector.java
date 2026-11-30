package pers.roinflam.kuvalich.nemesis;

import pers.roinflam.kuvalich.mc112.command.brigadier.CommandDispatcher;
import pers.roinflam.kuvalich.mc112.command.brigadier.builder.LiteralArgumentBuilder;
import pers.roinflam.kuvalich.mc112.command.brigadier.context.CommandContext;
import pers.roinflam.kuvalich.mc112.command.brigadier.exceptions.CommandSyntaxException;
import pers.roinflam.kuvalich.mc112.command.CommandSourceStack;
import pers.roinflam.kuvalich.mc112.command.Commands;
import pers.roinflam.kuvalich.mc112.command.EntityArgument;
import net.minecraft.nbt.NBTTagCompound;
import pers.roinflam.kuvalich.mc112.text.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.Vec3d;
import javax.annotation.Nullable;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.EventPriority;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import pers.roinflam.kuvalich.bus.event.LivingChangeTargetEvent;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.bus.event.RegisterCommandsEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppedEvent;
import pers.roinflam.kuvalich.bus.event.ServerTickEvent;
import pers.roinflam.kuvalich.config.ModConfig;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.fx.FxId;
import pers.roinflam.kuvalich.fx.KuvaFx;
import pers.roinflam.kuvalich.mercy.MercyServer;
import pers.roinflam.kuvalich.utils.KuvaPalette;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.utils.PlayerFeedback;
import pers.roinflam.kuvalich.utils.Reference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static pers.roinflam.kuvalich.mc112.entity.Entities.isRemoved;
import pers.roinflam.kuvalich.mc112.util.Dimensions;

/**
 * 感化过的玄骸在主人危急时作为盟友现身（感化稿 §3.3）。
 *
 * <p>触发不放在伤害事件里判：同为最低优先级的抗死附魔、减伤谁先谁后不定，事件里看不准「挨完还活着、真的跌破」。
 * 事件里只记一笔「这一 tick 挨了非玩家活物的打」，tick 末尾再看实际血量。冷却截止写进玩家数据，重登压不掉；
 * 在场、上膛这些临时状态只放内存。在场靠实体引用核：被 /kill、虚空、区块卸载、别的模组 discard 移走时
 * 实体回调 {@link #onAllyRemoved}，每秒巡检再把已移除的清一遍。</p>
 */
@EventBusSubscriber
public final class AllyDirector {

    private static final int PERIOD = 20;
    /** 主人和盟友离开这么远（格）盟友就退去；身边这么远以内已有 2 只别人的盟友就不再来 */
    public static final double RANGE = 48.0D;
    private static final int CROWD_LIMIT = 2;
    public static final int LOGIN_DELAY_TICKS = 60 * 20;
    /** 跌破一次只掷一次：血量回到阈值以上、或过了这么久才重新上膛 */
    private static final int REARM_TICKS = 30 * 20;
    public static final int IDLE_LEAVE_TICKS = 15 * 20;
    public static final int STUCK_LEAVE_SECONDS = 10;
    /** 打死敌人后说一句的概率；台词本身是低优先级，刚有过通讯就被限流丢掉 */
    private static final float KILL_LINE_CHANCE = 0.3F;

    static final String NOTICE_ARRIVE = "message.kuvalich.ally.arrive";
    static final String NOTICE_WITHDRAW = "message.kuvalich.ally.withdraw";
    static final String NOTICE_DOWNED = "message.kuvalich.ally.downed";

    private static final Map<UUID, Present> PRESENT = new HashMap<>();
    private static final Map<UUID, Trigger> TRIGGERS = new HashMap<>();
    private static final Set<UUID> HIT_THIS_TICK = new HashSet<>();
    private static final Map<UUID, Long> LAST_COMBAT = new HashMap<>();
    private static final Map<UUID, Long> LOGIN_AT = new HashMap<>();

    private static final class Present {
        final KuvaMasterEntity entity;
        final int generation;
        final long since;
        Vec3d lastPos;
        int stuckSeconds;

        Present(KuvaMasterEntity entity, int generation, long since) {
            this.entity = entity;
            this.generation = generation;
            this.since = since;
            this.lastPos = entity.getPositionVector();
        }

        boolean gone() {
            return isRemoved(entity) || !entity.isEntityAlive();
        }
    }

    private static final class Trigger {
        boolean armed = true;
        long disarmedAt;
        long retryUntil;
    }

    private AllyDirector() {
    }

    // ==================== 查询 ====================

    /** 这个玩家的盟友此刻在场的实体；不在场返回 null */
    @Nullable
    public static KuvaMasterEntity presentOf(UUID owner) {
        Present pr = PRESENT.get(owner);
        if (pr == null) {
            return null;
        }
        if (pr.gone()) {
            PRESENT.remove(owner);
            return null;
        }
        return pr.entity;
    }

    /** 全服在场的盟友数；正在化雾退去的（最多再留 8 tick）不算 */
    public static int activeCount() {
        PRESENT.values().removeIf(Present::gone);
        int n = 0;
        for (Present pr : PRESENT.values()) {
            if (!pr.entity.isDeparting()) {
                n++;
            }
        }
        return n;
    }

    /** 下一次现身用名册里的哪一条：指定了出战的就是它，否则最新感化的那只 */
    @Nullable
    public static NBTTagCompound entryToSummon(EntityPlayer player) {
        List<NBTTagCompound> allies = PlayerLedger.getAllies(player);
        if (allies.isEmpty()) {
            return null;
        }
        int active = PlayerLedger.getActiveAlly(player);
        for (NBTTagCompound a : allies) {
            if (a.getInteger(AllyRoster.GENERATION) == active) {
                return a;
            }
        }
        return allies.get(allies.size() - 1);
    }

    private static long now(MinecraftServer server) {
        return server.getWorld(0).getTotalWorldTime();
    }

    private static boolean contains(EntityPlayer player, int generation) {
        for (NBTTagCompound a : PlayerLedger.getAllies(player)) {
            if (a.getInteger(AllyRoster.GENERATION) == generation) {
                return true;
            }
        }
        return false;
    }

    // ==================== 现身 ====================

    /**
     * 不能来的原因，空串 = 能来。{@code forced}（管理命令）不看冷却、登录宽限
     */
    public static String blocker(EntityPlayerMP p, long now, boolean forced) {
        if (!ModConfig.KUVA_LICH.allyEnabled.get()) {
            return "disabled";
        }
        if (PlayerLedger.getAllies(p).isEmpty()) {
            return "roster";
        }
        if (p.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            return "peaceful";
        }
        if (p.isCreative() || p.isSpectator()) {
            return "creative";
        }
        if (!p.isEntityAlive() || MercyServer.isBusy(p)) {
            return "busy";
        }
        if (!forced && PlayerLedger.getAllyCooldownUntil(p) > now) {
            return "cooldown";
        }
        String dim = Dimensions.key(p.world);
        if (!ModConfig.KUVA_LICH.lichHuntDimensions.get().contains(dim)) {
            return "dimension";
        }
        if (presentOf(p.getUniqueID()) != null) {
            return "present";
        }
        int cap = ModConfig.KUVA_LICH.allyMaxActive.get();
        if (cap > 0 && activeCount() >= cap) {
            return "server_cap";
        }
        int near = 0;
        for (Present pr : PRESENT.values()) {
            if (!pr.gone() && !pr.entity.isDeparting() && pr.entity.world == p.world
                    && pr.entity.getDistanceSq(p) <= RANGE * RANGE) {
                near++;
            }
        }
        if (near >= CROWD_LIMIT) {
            return "crowded";
        }
        Long login = LOGIN_AT.get(p.getUniqueID());
        if (!forced && login != null && now - login < LOGIN_DELAY_TICKS) {
            return "login";
        }
        return "";
    }

    /**
     * 让盟友现身。成功返回空串，否则是原因（找不到落点、加不进世界也算没来）
     *
     * @param setCooldown 写冷却截止；管理命令召来的不写
     */
    public static String summon(EntityPlayerMP p, boolean forced, boolean setCooldown) {
        long now = now(p.mcServer);
        String why = blocker(p, now, forced);
        if (!why.isEmpty()) {
            return why;
        }
        NBTTagCompound entry = entryToSummon(p);
        if (entry == null) {
            return "roster";
        }
        WorldServer level = p.getServerWorld();
        Vec3d at = LichSpawner.findFront(p, null, 12);
        if (at == null) {
            at = LichSpawner.findHidden(p, 3, 10, 16, true);
        }
        if (at == null) {
            return "no_spot";
        }
        // 1.12.2 的实体都有 (World) 构造，不会像 EntityType.create 那样返回空
        KuvaMasterEntity ally = new KuvaMasterEntity(level);
        float yaw = p.rotationYaw;
        ally.setLocationAndAngles(at.x, at.y, at.z, yaw, 0.0F);
        ally.setRotationYawHead(yaw);
        ally.setRenderYawOffset(yaw);
        ally.setupAlly(p, entry, ModConfig.KUVA_LICH.allyHealthScale.get(), ModConfig.KUVA_LICH.allyDamageScale.get());
        ally.beginAppearGrace(KuvaMasterEntity.APPEAR_GRACE_TICKS);
        if (!level.spawnEntity(ally)) {
            return "rejected";
        }
        PRESENT.put(p.getUniqueID(), new Present(ally, ally.getAllyGeneration(), now));
        LAST_COMBAT.put(p.getUniqueID(), now);
        if (setCooldown) {
            PlayerLedger.setAllyCooldownUntil(p, now + ModConfig.KUVA_LICH.allyCooldownMinutes.get() * 1200L);
        }
        KuvaFx.near(level, at, 64.0D, FxId.LICH_ARRIVE, ally, 0, 0);
        PlayerFeedback.chat(p, KuvaPalette.SUCCESS, NOTICE_ARRIVE, PlayerFeedback.allyName(ally.getLichName()));
        LichComms.say(p, LichLine.ALLY_ARRIVE, ally);
        LogUtil.debug("盟友现身：" + p.getGameProfile().getName() + " 的 " + ally.getLichName() + " @ " + at);
        return "";
    }

    /** 跌破阈值后掷一次。没被挡住才算掷过（会消耗这次上膛） */
    public static void roll(EntityPlayerMP p, long now) {
        Trigger t = TRIGGERS.computeIfAbsent(p.getUniqueID(), k -> new Trigger());
        if (!t.armed || now < t.retryUntil) {
            return;
        }
        if (!blocker(p, now, false).isEmpty()) {
            return;
        }
        t.armed = false;
        t.disarmedAt = now;
        boolean hit = p.getRNG().nextFloat() < ModConfig.KUVA_LICH.allyAssistChance.get();
        if (!hit || !summon(p, false, true).isEmpty()) {
            t.retryUntil = now + ModConfig.KUVA_LICH.allyRetrySeconds.get() * 20L;
        }
    }

    // ==================== 离场 ====================

    /** 化雾退去，不死、不掉东西。{@code line} 为 null 不说话；退去和被击倒的台词带一句给主人的提示 */
    public static void depart(KuvaMasterEntity ally, @Nullable LichLine line) {
        depart(ally, line, line == LichLine.ALLY_DOWNED ? NOTICE_DOWNED
                : line == LichLine.ALLY_LEAVE ? NOTICE_WITHDRAW : null);
    }

    private static void depart(KuvaMasterEntity ally, @Nullable LichLine line, @Nullable String notice) {
        if (isRemoved(ally) || !ally.isEntityAlive() || ally.isDeparting()) {
            return;
        }
        EntityPlayerMP owner = ally.getAllyOwnerPlayer();
        if (owner != null && !owner.hasDisconnected()) {
            if (notice != null) {
                PlayerFeedback.chat(owner, NOTICE_DOWNED.equals(notice) ? KuvaPalette.WARN : KuvaPalette.INFO, notice,
                        PlayerFeedback.allyName(ally.getLichName()));
            }
            if (line != null) {
                LichComms.say(owner, line, ally);
            }
        }
        ally.departNow(KuvaMasterEntity.NATURAL_LEAVE_FX);
    }

    /** 血量到 0 的那一下（实体那边已经把血量留在 1） */
    public static void onAllyKnockedOut(KuvaMasterEntity ally) {
        depart(ally, LichLine.ALLY_DOWNED);
    }

    public static void onAllyRemoved(KuvaMasterEntity ally) {
        UUID owner = ally.getAllyOwnerUUID();
        if (owner != null) {
            Present pr = PRESENT.get(owner);
            if (pr != null && pr.entity == ally) {
                PRESENT.remove(owner);
            }
        }
    }

    /** 名册里删掉了这一代（遣散、被挤出）：正在场上就马上退去 */
    static void onReleased(UUID owner, int generation) {
        Present pr = PRESENT.get(owner);
        if (pr != null && pr.generation == generation) {
            depart(pr.entity, null);
        }
    }

    private static void departOf(UUID owner, @Nullable LichLine line) {
        KuvaMasterEntity ally = presentOf(owner);
        if (ally != null) {
            depart(ally, line);
        }
    }

    // ==================== 巡检 ====================

    @SubscribeEvent(order = 7)
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = now(server);
        if (!HIT_THIS_TICK.isEmpty()) {
            double threshold = ModConfig.KUVA_LICH.allyTriggerHealthRatio.get();
            for (UUID id : new ArrayList<>(HIT_THIS_TICK)) {
                EntityPlayerMP p = server.getPlayerList().getPlayerByUUID(id);
                if (p == null || !p.isEntityAlive() || p.getHealth() >= p.getMaxHealth() * threshold) {
                    continue;
                }
                try {
                    roll(p, now);
                } catch (RuntimeException e) {
                    LogUtil.error("盟友助战判定出错：" + p.getGameProfile().getName(), e);
                }
            }
            HIT_THIS_TICK.clear();
        }
        if (server.getTickCounter() % PERIOD != 0) {
            return;
        }
        try {
            patrol(server, now);
        } catch (RuntimeException e) {
            LogUtil.error("盟友巡检出错", e);
        }
    }

    public static void patrol(MinecraftServer server, long now) {
        double threshold = ModConfig.KUVA_LICH.allyTriggerHealthRatio.get();
        for (Map.Entry<UUID, Trigger> e : TRIGGERS.entrySet()) {
            Trigger t = e.getValue();
            if (t.armed) {
                continue;
            }
            EntityPlayerMP p = server.getPlayerList().getPlayerByUUID(e.getKey());
            if (now - t.disarmedAt >= REARM_TICKS
                    || p != null && p.isEntityAlive() && p.getHealth() >= p.getMaxHealth() * threshold) {
                t.armed = true;
            }
        }
        long maxStay = ModConfig.KUVA_LICH.allyMaxStaySeconds.get() * 20L;
        for (Map.Entry<UUID, Present> e : new ArrayList<>(PRESENT.entrySet())) {
            Present pr = e.getValue();
            if (pr.gone()) {
                PRESENT.remove(e.getKey());
                continue;
            }
            KuvaMasterEntity ally = pr.entity;
            if (ally.isDeparting()) {
                continue;
            }
            EntityPlayerMP owner = server.getPlayerList().getPlayerByUUID(e.getKey());
            if (owner == null || !owner.isEntityAlive() || owner.world != ally.world
                    || owner.getDistanceSq(ally) > RANGE * RANGE || !contains(owner, pr.generation)) {
                depart(ally, null);
                continue;
            }
            if (now - pr.since >= maxStay) {
                depart(ally, LichLine.ALLY_LEAVE);
                continue;
            }
            boolean standby = MercyServer.isBusy(owner);
            long lastCombat = LAST_COMBAT.getOrDefault(e.getKey(), pr.since);
            if (!standby && ally.getAttackTarget() == null && now - lastCombat >= IDLE_LEAVE_TICKS) {
                depart(ally, LichLine.ALLY_LEAVE);
                continue;
            }
            Vec3d pos = ally.getPositionVector();
            boolean shouldMove = ally.getAttackTarget() != null || owner.getDistanceSq(ally) > 36.0D;
            if (!standby && !ally.isAppearing() && shouldMove && pos.squareDistanceTo(pr.lastPos) < 0.25D) {
                if (++pr.stuckSeconds >= STUCK_LEAVE_SECONDS) {
                    depart(ally, null, NOTICE_WITHDRAW);
                    continue;
                }
            } else {
                pr.stuckSeconds = 0;
            }
            pr.lastPos = pos;
        }
    }

    // ==================== 事件 ====================

    /** 只记一笔，判定放到 tick 末尾。主人自己出手也记成「交手中」 */
    @SubscribeEvent(priority = EventPriority.LOWEST, order = 1)
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        EntityLivingBase victim = event.getEntity();
        if (victim.world.isRemote) {
            return;
        }
        Entity attacker = event.getSource().getTrueSource();
        if (victim instanceof EntityPlayerMP p && attacker instanceof EntityLivingBase && !(attacker instanceof EntityPlayer)
                && !(attacker instanceof KuvaMasterEntity lich && lich.isAlly())) {
            HIT_THIS_TICK.add(p.getUniqueID());
            LAST_COMBAT.put(p.getUniqueID(), now(p.mcServer));
        }
        if (attacker instanceof EntityPlayerMP p && victim != p) {
            LAST_COMBAT.put(p.getUniqueID(), now(p.mcServer));
        }
    }

    @SubscribeEvent(order = 1)
    public static void onLivingDeath(LivingDeathEvent event) {
        EntityLivingBase victim = event.getEntity();
        if (victim.world.isRemote) {
            return;
        }
        if (victim instanceof EntityPlayerMP p) {
            departOf(p.getUniqueID(), null);
            return;
        }
        if (event.getSource().getTrueSource() instanceof KuvaMasterEntity ally && ally.isAlly() && ally != victim
                && victim.getRNG().nextFloat() < KILL_LINE_CHANCE) {
            EntityPlayerMP owner = ally.getAllyOwnerPlayer();
            if (owner != null) {
                LichComms.say(owner, LichLine.ALLY_KILL, ally);
            }
        }
    }

    /**
     * 盟友是 Monster，铁傀儡、守卫类模组、狼会按「敌对」去打它。不是敌对生物的、有主人的一律不许选它当目标；
     * 敌对生物照常可以回头打它
     */
    @SubscribeEvent(order = 1)
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewTarget() instanceof KuvaMasterEntity ally) || !ally.isAlly()) {
            return;
        }
        EntityLivingBase who = event.getEntity();
        if (!(who instanceof IMob) || who instanceof IEntityOwnable pet && pet.getOwnerId() != null
                || who instanceof KuvaMasterEntity other && other.isAlly()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(order = 4)
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof EntityPlayerMP p) {
            LOGIN_AT.put(p.getUniqueID(), now(p.mcServer));
        }
    }

    @SubscribeEvent(order = 7)
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUniqueID();
        departOf(id, null);
        TRIGGERS.remove(id);
        LAST_COMBAT.remove(id);
        LOGIN_AT.remove(id);
        HIT_THIS_TICK.remove(id);
    }

    @SubscribeEvent(order = 2)
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        departOf(event.getEntity().getUniqueID(), null);
    }

    @SubscribeEvent(order = 7)
    public static void onServerStopped(ServerStoppedEvent event) {
        PRESENT.clear();
        TRIGGERS.clear();
        HIT_THIS_TICK.clear();
        LAST_COMBAT.clear();
        LOGIN_AT.clear();
    }

    // ==================== 管理命令 /kuvalich ally ... ====================

    @SubscribeEvent(order = 2)
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> ally = Commands.literal("ally").requires(s -> s.hasPermission(2));
        ally.then(Commands.literal("summon").then(Commands.argument("player", EntityArgument.player())
                .executes(AllyDirector::cmdSummon)));
        ally.then(Commands.literal("list").then(Commands.argument("player", EntityArgument.player())
                .executes(AllyDirector::cmdList)));
        ally.then(Commands.literal("leave").then(Commands.argument("player", EntityArgument.player())
                .executes(AllyDirector::cmdLeave)));
        ally.then(Commands.literal("clear").then(Commands.argument("player", EntityArgument.player())
                .executes(AllyDirector::cmdClear)));
        ally.then(Commands.literal("cooldown").then(Commands.literal("clear")
                .then(Commands.argument("player", EntityArgument.player()).executes(AllyDirector::cmdCooldownClear))));
        d.register(Commands.literal(Reference.MOD_ID).then(ally));
    }

    private static int cmdSummon(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        EntityPlayerMP p = EntityArgument.getPlayer(ctx, "player");
        String why = summon(p, true, false);
        if (!why.isEmpty()) {
            return fail(ctx, "ally did not appear for " + p.getGameProfile().getName() + ": " + why);
        }
        KuvaMasterEntity e = presentOf(p.getUniqueID());
        return ok(ctx, (e != null ? e.getLichName() : "ally") + " appeared for " + p.getGameProfile().getName());
    }

    private static int cmdList(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        EntityPlayerMP p = EntityArgument.getPlayer(ctx, "player");
        List<NBTTagCompound> allies = PlayerLedger.getAllies(p);
        int active = PlayerLedger.getActiveAlly(p);
        KuvaMasterEntity present = presentOf(p.getUniqueID());
        StringBuilder sb = new StringBuilder(p.getGameProfile().getName()).append(" roster ")
                .append(allies.size()).append('/').append(AllyRoster.capacity());
        for (NBTTagCompound a : allies) {
            int gen = a.getInteger(AllyRoster.GENERATION);
            sb.append("\n  #").append(gen).append(' ').append(a.getString(AllyRoster.NAME))
                    .append(" rank ").append(a.getInteger(AllyRoster.RANK));
            if (gen == active) {
                sb.append(" [active]");
            }
            if (present != null && present.getAllyGeneration() == gen) {
                sb.append(" [present]");
            }
        }
        long left = PlayerLedger.getAllyCooldownUntil(p) - now(p.mcServer);
        sb.append("\n  cooldown ").append(Math.max(0L, left) / 20L).append(" s, server present ").append(activeCount());
        return ok(ctx, sb.toString());
    }

    private static int cmdLeave(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        EntityPlayerMP p = EntityArgument.getPlayer(ctx, "player");
        KuvaMasterEntity e = presentOf(p.getUniqueID());
        if (e == null) {
            return fail(ctx, p.getGameProfile().getName() + " has no ally present");
        }
        depart(e, null);
        return ok(ctx, e.getLichName() + " withdrew");
    }

    private static int cmdClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        EntityPlayerMP p = EntityArgument.getPlayer(ctx, "player");
        int n = 0;
        for (NBTTagCompound a : PlayerLedger.getAllies(p)) {
            if (AllyRoster.release(p, a.getInteger(AllyRoster.GENERATION))) {
                n++;
            }
        }
        return ok(ctx, "released " + n + " allies of " + p.getGameProfile().getName());
    }

    private static int cmdCooldownClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        EntityPlayerMP p = EntityArgument.getPlayer(ctx, "player");
        PlayerLedger.setAllyCooldownUntil(p, 0L);
        TRIGGERS.remove(p.getUniqueID());
        return ok(ctx, "ally cooldown cleared for " + p.getGameProfile().getName());
    }

    private static int ok(CommandContext<CommandSourceStack> ctx, String detail) {
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.kuvalich.lich.ok", detail), true);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String detail) {
        ctx.getSource().sendFailure(Component.translatable("commands.kuvalich.lich.fail", detail));
        return 0;
    }

    // ==================== 测试用 ====================

    /** 清掉某人的上膛 / 重试状态（测试里连着测几次触发用） */
    public static void resetTrigger(UUID player) {
        TRIGGERS.remove(player);
    }

    /** 模拟刚登录（测试登录宽限用） */
    public static void markLogin(EntityPlayerMP p) {
        LOGIN_AT.put(p.getUniqueID(), now(p.mcServer));
    }

    /** 测试造的玩家走过一遍登录，跳过登录后 60 秒不来的那一道 */
    public static void skipLoginDelay(EntityPlayerMP p) {
        LOGIN_AT.remove(p.getUniqueID());
    }

    public static boolean isArmed(UUID player) {
        Trigger t = TRIGGERS.get(player);
        return t == null || t.armed;
    }
}
