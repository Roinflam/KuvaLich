package pers.roinflam.kuvalich.bus.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 方块被拆、要掉经验的那一刻（Forge 1.20.1 是 BreakEvent 里的经验；NeoForge 1.21.1：BlockDropsEvent 的经验部分）。
 * <p>
 * 方块已经拆掉、能收获时才发，非玩家拆的也发，所以破坏者可能为空、也可能不是玩家，监听自己判。
 * 经验初值由发事件的一方算好传进来（NeoForge 是 processBlockExperience 过的 getExpDrop），发完按最终的数放。
 * </p>
 */
public class BlockExperienceEvent extends BlockEvent {

    @Nullable
    private final BlockEntity blockEntity;
    @Nullable
    private final Entity breaker;
    private final ItemStack tool;
    private int experience;

    public BlockExperienceEvent(ServerLevel level, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity,
                                @Nullable Entity breaker, ItemStack tool, int experience) {
        super(level, pos, state);
        this.blockEntity = blockEntity;
        this.breaker = breaker;
        this.tool = tool;
        this.experience = experience;
    }

    @Override
    public ServerLevel getLevel() {
        return (ServerLevel) super.getLevel();
    }

    @Nullable
    public BlockEntity getBlockEntity() {
        return blockEntity;
    }

    @Nullable
    public Entity getBreaker() {
        return breaker;
    }

    /** 拆方块用的工具，可能是空的（徒手、爆炸、别的模组直接拆） */
    public ItemStack getTool() {
        return tool;
    }

    public int getDroppedExperience() {
        return experience;
    }

    public void setDroppedExperience(int experience) {
        this.experience = experience;
    }
}
