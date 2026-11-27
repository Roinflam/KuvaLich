package pers.roinflam.kuvalich.fabric.event.logic;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BaseSpawner;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.EntityTravelToDimensionEvent;
import pers.roinflam.kuvalich.bus.event.ItemTossEvent;
import pers.roinflam.kuvalich.bus.event.MobSpawnEvent;
import pers.roinflam.kuvalich.bus.event.PlayerContainerEvent;
import pers.roinflam.kuvalich.bus.event.PlayerInteractEvent;

import java.util.function.Supplier;

/**
 * 玩家交互、扔东西、开容器、换维度、刷怪笼落点这几种事件在 Fabric 上的发出。
 * 交互那五种走 Fabric API 的回调，其余由 {@code mixin/logic/world} 下的 mixin 调这里。
 */
public final class InteractEvents {

    private static final int TOSS_IDLE = 0;
    private static final int TOSS_ARMED = 1;
    private static final int TOSS_CANCELED = 2;

    private InteractEvents() {
    }

    /** 挂在 Player 上的扔物标记，由 {@code PlayerTossMixin} 实现 */
    public interface TossState {

        int kuvalich$tossState();

        void kuvalich$setTossState(int state);
    }

    public static void register() {
        KuvaBus.provide(
                PlayerInteractEvent.LeftClickBlock.class, PlayerInteractEvent.RightClickBlock.class,
                PlayerInteractEvent.RightClickItem.class, PlayerInteractEvent.EntityInteract.class,
                PlayerInteractEvent.EntityInteractSpecific.class,
                ItemTossEvent.class, PlayerContainerEvent.Open.class,
                EntityTravelToDimensionEvent.class, MobSpawnEvent.PositionCheck.class);

        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                canceled(new PlayerInteractEvent.LeftClickBlock(player, pos, direction))
                        ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                canceled(new PlayerInteractEvent.RightClickBlock(player, hand, hit.getBlockPos(), hit))
                        ? InteractionResult.FAIL : InteractionResult.PASS);
        // 拒绝时带回手上那份，不给空物品，免得被当成换手上的东西
        UseItemCallback.EVENT.register((player, level, hand) ->
                canceled(new PlayerInteractEvent.RightClickItem(player, hand))
                        ? InteractionResultHolder.fail(player.getItemInHand(hand))
                        : InteractionResultHolder.pass(ItemStack.EMPTY));
        // 带命中点的是 interactAt 那个包（Forge 的 EntityInteractSpecific），点位换回相对实体的坐标
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            boolean c = hit != null
                    ? canceled(new PlayerInteractEvent.EntityInteractSpecific(player, hand, entity,
                    hit.getLocation().subtract(entity.position())))
                    : canceled(new PlayerInteractEvent.EntityInteract(player, hand, entity));
            return c ? InteractionResult.FAIL : InteractionResult.PASS;
        });
    }

    private static <T extends Event & ICancellableEvent> boolean canceled(T event) {
        return KuvaBus.post(event).isCanceled();
    }

    /**
     * 包住「两个参数的 drop / 扔手上那格」对三参 drop 的调用。服务端先做标记，三参 drop 往世界里加的时候才发事件
     * （{@link #allowTossed}），取消时返回 null，和 Forge 一样；死亡掉落直接调三参 drop，没有标记，不发。
     */
    public static ItemEntity toss(Player player, Supplier<ItemEntity> drop) {
        if (!(player instanceof ServerPlayer)) {
            // 客户端的 drop 不往世界里加，Forge 在这里照样发一次
            ItemEntity item = drop.get();
            if (item == null) {
                return null;
            }
            return KuvaBus.post(new ItemTossEvent(item, player)).isCanceled() ? null : item;
        }
        TossState state = (TossState) player;
        int old = state.kuvalich$tossState();
        state.kuvalich$setTossState(TOSS_ARMED);
        try {
            ItemEntity item = drop.get();
            return state.kuvalich$tossState() == TOSS_CANCELED ? null : item;
        } finally {
            state.kuvalich$setTossState(old);
        }
    }

    /** 三参 drop 往世界里加之前调；返回 false 就不加。监听里再扔东西时标记已经清掉，不会串到那一次 */
    public static boolean allowTossed(ServerPlayer player, ItemEntity item) {
        TossState state = (TossState) player;
        if (state.kuvalich$tossState() != TOSS_ARMED) {
            return true;
        }
        state.kuvalich$setTossState(TOSS_IDLE);
        if (KuvaBus.post(new ItemTossEvent(item, player)).isCanceled()) {
            state.kuvalich$setTossState(TOSS_CANCELED);
            return false;
        }
        return true;
    }

    public static void containerOpened(ServerPlayer player) {
        KuvaBus.post(new PlayerContainerEvent.Open(player, player.containerMenu));
    }

    /** 返回 true = 取消这次换维度 */
    public static boolean travelCanceled(ServerPlayer player, ServerLevel destination) {
        return KuvaBus.post(new EntityTravelToDimensionEvent(player, destination.dimension())).isCanceled();
    }

    public static MobSpawnEvent.PositionCheck.Result spawnerCheck(Mob mob, ServerLevel level, BaseSpawner spawner) {
        return KuvaBus.post(new MobSpawnEvent.PositionCheck(mob, level, MobSpawnType.SPAWNER, spawner)).getResult();
    }
}
