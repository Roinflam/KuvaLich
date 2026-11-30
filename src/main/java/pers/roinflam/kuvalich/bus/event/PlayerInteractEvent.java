package pers.roinflam.kuvalich.bus.event;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import pers.roinflam.kuvalich.bus.ICancellableEvent;

import javax.annotation.Nullable;

/**
 * Forge：PlayerInteractEvent；NeoForge 1.21.1：PlayerInteractEvent。
 * 下面几种都可取消，取消则这次操作不生效；Forge 上方块那两种取消时顺带把用方块、用物品都设成拒绝，转发直接取消原事件，照样生效。
 */
public abstract class PlayerInteractEvent extends PlayerEvent {

    private final EnumHand hand;
    private final BlockPos pos;
    @Nullable
    private final EnumFacing face;

    protected PlayerInteractEvent(EntityPlayer player, EnumHand hand, BlockPos pos, @Nullable EnumFacing face) {
        super(player);
        this.hand = hand;
        this.pos = pos;
        this.face = face;
    }

    public EnumHand getHand() {
        return hand;
    }

    public ItemStack getItemStack() {
        return getEntity().getHeldItem(hand);
    }

    public BlockPos getPos() {
        return pos;
    }

    @Nullable
    public EnumFacing getFace() {
        return face;
    }

    public World getLevel() {
        return getEntity().world;
    }

    /** Forge：PlayerInteractEvent.EntityInteractSpecific；NeoForge 1.21.1：PlayerInteractEvent.EntityInteractSpecific。 */
    public static class EntityInteractSpecific extends PlayerInteractEvent implements ICancellableEvent {

        private final Vec3d localPos;
        private final Entity target;

        public EntityInteractSpecific(EntityPlayer player, EnumHand hand, Entity target, Vec3d localPos) {
            super(player, hand, new BlockPos(target), null);
            this.localPos = localPos;
            this.target = target;
        }

        public Vec3d getLocalPos() {
            return localPos;
        }

        public Entity getTarget() {
            return target;
        }
    }

    /** Forge：PlayerInteractEvent.EntityInteract；NeoForge 1.21.1：PlayerInteractEvent.EntityInteract。 */
    public static class EntityInteract extends PlayerInteractEvent implements ICancellableEvent {

        private final Entity target;

        public EntityInteract(EntityPlayer player, EnumHand hand, Entity target) {
            super(player, hand, new BlockPos(target), null);
            this.target = target;
        }

        public Entity getTarget() {
            return target;
        }
    }

    /** Forge：PlayerInteractEvent.RightClickBlock；NeoForge 1.21.1：PlayerInteractEvent.RightClickBlock。 */
    public static class RightClickBlock extends PlayerInteractEvent implements ICancellableEvent {

        @Nullable
        private final Vec3d hitVec;

        // 1.12.2：没有 BlockHitResult，点中的面和位置分开给；位置是世界坐标，取不到时为 null
        public RightClickBlock(EntityPlayer player, EnumHand hand, BlockPos pos, @Nullable EnumFacing face,
                               @Nullable Vec3d hitVec) {
            super(player, hand, pos, face);
            this.hitVec = hitVec;
        }

        @Nullable
        public Vec3d getHitVec() {
            return hitVec;
        }
    }

    /** Forge：PlayerInteractEvent.RightClickItem；NeoForge 1.21.1：PlayerInteractEvent.RightClickItem。 */
    public static class RightClickItem extends PlayerInteractEvent implements ICancellableEvent {

        public RightClickItem(EntityPlayer player, EnumHand hand) {
            super(player, hand, new BlockPos(player), null);
        }
    }

    /** Forge：PlayerInteractEvent.LeftClickBlock；NeoForge 1.21.1：PlayerInteractEvent.LeftClickBlock。 */
    public static class LeftClickBlock extends PlayerInteractEvent implements ICancellableEvent {

        public LeftClickBlock(EntityPlayer player, BlockPos pos, EnumFacing face) {
            super(player, EnumHand.MAIN_HAND, pos, face);
        }
    }
}
