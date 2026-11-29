package pers.roinflam.kuvalich.fabric.event.logic;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.BlockEvent;
import pers.roinflam.kuvalich.bus.event.BlockExperienceEvent;
import pers.roinflam.kuvalich.utils.KuvaIds;
import pers.roinflam.kuvalich.utils.Reference;

/**
 * 玩家挖方块的事件（{@code BlockEvent.BreakEvent}）：取消走 {@code PlayerBlockBreakEvents.BEFORE}。
 * 掉的经验不在这里，方块拆掉之后由 {@link BlockExperienceEvents} 发。
 * <p>
 * 原版在 BEFORE 之前就拒掉的情况（冒险模式、拿剑的创造模式、管理员方块）根本不发事件，对应 NeoForge 的预取消：
 * 本模组的监听在取消时都什么都不做。
 * </p>
 */
public final class BlockBreakEvents {

    // 排在默认阶段之后，领地保护这类模组先取消的话就轮不到这里
    private static final ResourceLocation PHASE = KuvaIds.of(Reference.MOD_ID, "after_default");

    private static boolean registered;

    private BlockBreakEvents() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        PlayerBlockBreakEvents.BEFORE.addPhaseOrdering(Event.DEFAULT_PHASE, PHASE);
        PlayerBlockBreakEvents.BEFORE.register(PHASE, BlockBreakEvents::before);
        KuvaBus.provide(BlockEvent.BreakEvent.class);
        KuvaBus.provide(BlockExperienceEvent.class);
    }

    private static boolean before(Level level, Player player, BlockPos pos, BlockState state,
                                  @Nullable BlockEntity blockEntity) {
        return !KuvaBus.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled();
    }
}
