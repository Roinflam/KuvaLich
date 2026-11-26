package pers.roinflam.kuvalich.bus.event;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：BlockEvent；NeoForge 1.21.1：BlockEvent。 */
public abstract class BlockEvent extends Event {

    private final LevelAccessor level;
    private final BlockPos pos;
    private final BlockState state;

    protected BlockEvent(LevelAccessor level, BlockPos pos, BlockState state) {
        this.level = level;
        this.pos = pos;
        this.state = state;
    }

    public LevelAccessor getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }

    public BlockState getState() {
        return state;
    }

    /**
     * Forge：BlockEvent.BreakEvent；NeoForge 1.21.1：BlockEvent.BreakEvent（掉落经验挪去了 BlockDropsEvent）。
     * 取消则不破坏。经验初值由发事件的一方算好传进来（Forge 在构造时按工具、时运、精准采集算）。
     */
    public static class BreakEvent extends BlockEvent implements ICancellableEvent {

        private final Player player;
        private int exp;

        public BreakEvent(Level level, BlockPos pos, BlockState state, Player player, int expToDrop) {
            super(level, pos, state);
            this.player = player;
            this.exp = expToDrop;
        }

        public Player getPlayer() {
            return player;
        }

        /** 取消后读到 0，同 Forge。 */
        public int getExpToDrop() {
            return isCanceled() ? 0 : exp;
        }

        public void setExpToDrop(int exp) {
            this.exp = exp;
        }
    }
}
