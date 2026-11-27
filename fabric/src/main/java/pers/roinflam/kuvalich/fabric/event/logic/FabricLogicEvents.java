// 改写自卡利亚式附魔（CarianStyle）1.20.1 Fabric 版的逻辑事件接线，CC BY-NC-SA 4.0
package pers.roinflam.kuvalich.fabric.event.logic;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.ArrowLooseEvent;
import pers.roinflam.kuvalich.bus.event.AttackEntityEvent;
import pers.roinflam.kuvalich.bus.event.CriticalHitEvent;
import pers.roinflam.kuvalich.bus.event.EntityJoinLevelEvent;
import pers.roinflam.kuvalich.bus.event.EntityLeaveLevelEvent;
import pers.roinflam.kuvalich.bus.event.EntityTickEvent;
import pers.roinflam.kuvalich.bus.event.ItemEntityPickupEvent;
import pers.roinflam.kuvalich.bus.event.LivingChangeTargetEvent;
import pers.roinflam.kuvalich.bus.event.LivingDamageEvent;
import pers.roinflam.kuvalich.bus.event.LivingDeathEvent;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;
import pers.roinflam.kuvalich.bus.event.LivingEntityUseItemEvent;
import pers.roinflam.kuvalich.bus.event.LivingEvent;
import pers.roinflam.kuvalich.bus.event.LivingHealEvent;
import pers.roinflam.kuvalich.bus.event.LivingHurtEvent;
import pers.roinflam.kuvalich.bus.event.LivingIncomingDamageEvent;
import pers.roinflam.kuvalich.bus.event.PlayerEvent;
import pers.roinflam.kuvalich.bus.event.PlayerTickEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppedEvent;
import pers.roinflam.kuvalich.bus.event.ServerStoppingEvent;
import pers.roinflam.kuvalich.bus.event.ServerTickEvent;
import pers.roinflam.kuvalich.event.BookGive;
import pers.roinflam.kuvalich.mixin.logic.life.MinecraftServerInvoker;
import pers.roinflam.kuvalich.utils.LogUtil;
import pers.roinflam.kuvalich.world.inventory.RequiemMenuLogoutGuard;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * 逻辑事件在 Fabric 上的来源：位置和语义都和 Forge 对得上的 Fabric API 回调接在这里，
 * 其余由 {@code mixin/logic} 下的类注在 Forge 打补丁的同一处，登入、登出也从那边调进来。
 */
public final class FabricLogicEvents {

    private static boolean initialized;
    private static volatile Runnable taskTicker;

    private FabricLogicEvents() {
    }

    /** 这里和 {@code mixin/logic/life} 发的事件。 */
    public static List<Class<?>> forwardedEvents() {
        return List.of(
                ServerTickEvent.Pre.class, ServerTickEvent.Post.class,
                ServerStoppingEvent.class, ServerStoppedEvent.class,
                PlayerEvent.PlayerLoggedInEvent.class, PlayerEvent.PlayerLoggedOutEvent.class,
                PlayerEvent.PlayerRespawnEvent.class, PlayerEvent.PlayerChangedDimensionEvent.class,
                PlayerEvent.StartTracking.class,
                EntityJoinLevelEvent.class, EntityLeaveLevelEvent.class,
                LivingIncomingDamageEvent.class, LivingHurtEvent.class, LivingDamageEvent.Pre.class,
                LivingDeathEvent.class, LivingHealEvent.class, EntityTickEvent.Pre.class,
                CriticalHitEvent.class, PlayerTickEvent.Pre.class, LivingChangeTargetEvent.class);
    }

    /**
     * 只由 {@code mixin/logic/combat} 发的事件。mixin 类不能被直接引用、自己报不了，统一在这里报；
     * 那边加减事件要同步改这张表。
     */
    public static List<Class<?>> combatMixinEvents() {
        return List.of(
                LivingDropsEvent.class, AttackEntityEvent.class, PlayerTickEvent.Post.class,
                LivingEvent.LivingJumpEvent.class,
                LivingEntityUseItemEvent.Start.class, LivingEntityUseItemEvent.Tick.class, ArrowLooseEvent.class,
                PlayerEvent.BreakSpeed.class,
                ItemEntityPickupEvent.Pre.class, ItemEntityPickupEvent.Post.class);
    }

    /** 主入口 {@code onInitialize} 里调，要在 {@link KuvaBus#verifyProvided()} 之前。只装一次。 */
    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        // Forge 在 tickCount++ 之前发 START，这里晚过自增，读 getTickCount() 会差 1，现有监听都不读
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            KuvaBus.post(new ServerTickEvent.Pre(haveTime(server), server));
            Runnable ticker = taskTicker;
            if (ticker != null) {
                ticker.run();
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server ->
                KuvaBus.post(new ServerTickEvent.Post(haveTime(server), server)));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> KuvaBus.post(new ServerStoppingEvent(server)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> KuvaBus.post(new ServerStoppedEvent(server)));

        // alive = 从末地回来（没死），即 isEndConquered
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            KuvaBus.post(new PlayerEvent.PlayerRespawnEvent(newPlayer, alive));
            BookGive.tryGive(newPlayer);
        });
        EntityTrackingEvents.START_TRACKING.register((target, player) ->
                KuvaBus.post(new PlayerEvent.StartTracking(player, target)));

        KuvaBus.provide(forwardedEvents().toArray(new Class<?>[0]));
        KuvaBus.provide(combatMixinEvents().toArray(new Class<?>[0]));
    }

    /**
     * 平台接口 {@code hookTaskTicker} 转调这里：延时任务第一次排队时接到服务端 tick 开头，
     * 在本模组 START 那一轮监听之后跑。再调抛异常，同 Forge。
     */
    public static synchronized void hookTaskTicker(Runnable tickStart) {
        if (taskTicker != null) {
            throw new IllegalStateException("延时任务已经接上服务端 tick 了");
        }
        taskTicker = tickStart;
    }

    public static void loggedIn(ServerPlayer player) {
        KuvaBus.post(new PlayerEvent.PlayerLoggedInEvent(player));
        BookGive.tryGive(player);
    }

    /*
     * common 的 MixinPlayerListRemove 也注在 remove 开头，两个 mixin 类谁先谁后不保证，所以这里先关一次安魂界面再发登出事件，
     * 光标上的东西不会被登出监听先看到。beforeRemove 是幂等的，另一处再跑一次是空转。
     */
    public static void loggedOut(ServerPlayer player) {
        try {
            RequiemMenuLogoutGuard.beforeRemove(player);
        } catch (Throwable t) {
            if (t instanceof VirtualMachineError vm) {
                throw vm;
            }
            LogUtil.error("下线前关闭 " + player.getGameProfile().getName() + " 的安魂界面出错", t);
        }
        KuvaBus.post(new PlayerEvent.PlayerLoggedOutEvent(player));
    }

    public static void changedDimension(ServerPlayer player, ServerLevel origin) {
        KuvaBus.post(new PlayerEvent.PlayerChangedDimensionEvent(
                player, origin.dimension(), player.level().dimension()));
    }

    // tickServer 拿到的就是 this::haveTime，Fabric 的回调不带它，只能现问
    private static BooleanSupplier haveTime(MinecraftServer server) {
        return ((MinecraftServerInvoker) server)::kuvalich$haveTime;
    }
}
