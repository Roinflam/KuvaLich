package pers.roinflam.kuvalich.bus.event;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraft.block.state.IBlockState;
import pers.roinflam.kuvalich.bus.Event;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

/** Forge：BlockEvent；NeoForge 1.21.1：BlockEvent。 */
public abstract class BlockEvent extends Event {

    private final World level;
    private final BlockPos pos;
    private final IBlockState state;

    protected BlockEvent(World level, BlockPos pos, IBlockState state) {
        this.level = level;
        this.pos = pos;
        this.state = state;
    }

    public World getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }

    public IBlockState getState() {
        return state;
    }

    /**
     * Forge：BlockEvent.BreakEvent；NeoForge 1.21.1：BlockEvent.BreakEvent（掉落经验挪去了 BlockDropsEvent）。
     * 取消则不破坏。经验初值由发事件的一方算好传进来（Forge 在构造时按工具、时运、精准采集算）。
     */
    public static class BreakEvent extends BlockEvent implements ICancellableEvent {

        private final EntityPlayer player;
        private int exp;

        public BreakEvent(World level, BlockPos pos, IBlockState state, EntityPlayer player, int expToDrop) {
            super(level, pos, state);
            this.player = player;
            this.exp = expToDrop;
        }

        public EntityPlayer getPlayer() {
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
