package pers.roinflam.kuvalich.fabric.event.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.BlockExperienceEvent;
import pers.roinflam.kuvalich.mixin.logic.combat.BlockExperienceInvoker;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 方块经验事件。NeoForge 在 {@code Block.dropResources(…, Entity, ItemStack)} 里先算好经验、发 {@code BlockDropsEvent}、
 * 再按事件里的数放；Fabric 上原版方块是在 {@code spawnAfterBreak} 里自己抽经验、直接 {@code popExperience}。
 * 这里在同一个方法里把这一格放出来的经验先收下，跑完发事件，再按事件里的数一次放出来。
 * 收的是所有方块（包括别的模组的）在这一格放的经验，原值和 NeoForge 一样是附魔处理过的数。
 */
public final class BlockExperienceEvents {

    private static final ThreadLocal<Deque<Frame>> FRAMES = ThreadLocal.withInitial(ArrayDeque::new);

    private BlockExperienceEvents() {
    }

    public static final class Frame {
        private final ServerLevel level;
        private final BlockPos pos;
        private int experience;

        private Frame(ServerLevel level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }
    }

    public static Frame begin(ServerLevel level, BlockPos pos) {
        Frame frame = new Frame(level, pos.immutable());
        FRAMES.get().push(frame);
        return frame;
    }

    public static void end(Frame frame) {
        // 正常是栈顶；万一中间有没配对的，连它上面的一起丢掉
        Deque<Frame> frames = FRAMES.get();
        while (!frames.isEmpty()) {
            if (frames.pop() == frame) {
                break;
            }
        }
    }

    /** 收集期间这一格放的经验记下、不放；返回 true 表示已收下 */
    public static boolean capture(Level level, BlockPos pos, int amount) {
        Frame top = FRAMES.get().peek();
        if (top == null || top.level != level || !top.pos.equals(pos)) {
            return false;
        }
        if (amount > 0) {
            top.experience += amount;
        }
        return true;
    }

    /** 在 {@link #end} 之后调，放经验时已经不在收集里了 */
    public static void post(Frame frame, BlockState state, @Nullable BlockEntity blockEntity, @Nullable Entity breaker,
                            ItemStack tool) {
        BlockExperienceEvent event = KuvaBus.post(new BlockExperienceEvent(frame.level, frame.pos, state, blockEntity,
                breaker, tool, frame.experience));
        int experience = event.getDroppedExperience();
        if (experience > 0) {
            ((BlockExperienceInvoker) state.getBlock()).kuvalich$popExperience(frame.level, frame.pos, experience);
        }
    }
}
