package pers.roinflam.kuvalich.mixin.logic.block;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import pers.roinflam.kuvalich.fabric.event.logic.BlockExperienceEvents;

/**
 * 方块经验事件的发出点，同 NeoForge 的 {@code BlockDropsEvent}：带破坏者和工具的这个 {@code dropResources}，
 * 玩家挖（{@code playerDestroy}）和 {@code Level.destroyBlock} 都走它。另外两个不带破坏者的重载不发，
 * 本模组的监听只认玩家挖的。
 */
@Mixin(Block.class)
public abstract class BlockDropExperienceMixin {

    // 包住整个方法，抛异常也会出栈，不会把这一格以后的经验一直吞掉
    @WrapMethod(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V")
    private static void kuvalich$experienceEvent(BlockState state, Level level, BlockPos pos,
                                                 @Nullable BlockEntity blockEntity, @Nullable Entity breaker,
                                                 ItemStack tool, Operation<Void> original) {
        if (!(level instanceof ServerLevel serverLevel)) {
            original.call(state, level, pos, blockEntity, breaker, tool);
            return;
        }
        BlockExperienceEvents.Frame frame = BlockExperienceEvents.begin(serverLevel, pos);
        try {
            original.call(state, level, pos, blockEntity, breaker, tool);
        } finally {
            BlockExperienceEvents.end(frame);
        }
        BlockExperienceEvents.post(frame, state, blockEntity, breaker, tool);
    }
}
