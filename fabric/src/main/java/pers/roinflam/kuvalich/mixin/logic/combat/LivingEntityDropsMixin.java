package pers.roinflam.kuvalich.mixin.logic.combat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import pers.roinflam.kuvalich.bus.KuvaBus;
import pers.roinflam.kuvalich.bus.event.LivingDropsEvent;
import pers.roinflam.kuvalich.fabric.combat.DropCaptureHolder;
import pers.roinflam.kuvalich.utils.KuvaEnchants;

import java.util.ArrayList;
import java.util.List;

/**
 * 死亡掉落事件：照 NeoForge 在 {@code dropAllDeathLoot} 期间收下这个实体自己的掉落物，跑完发事件，没取消才放进世界。
 * <p>
 * 整段包在 try / finally 里：中途抛异常时先关掉收集、把已经收下的照常放进世界，再把异常原样抛出去，
 * 不能让列表留在实体上把它以后的掉落全吞掉。嵌套进来时存旧列表、出去时恢复。
 * 事件是在收集关掉之后发的（Forge 也是先 {@code captureDrops(null)} 再发），监听里再让它掉东西直接进世界。
 * </p>
 * <p>
 * 玩家死亡时背包里的东西走 {@code Player#drop}，不经过 {@code spawnAtLocation}，不进列表；Forge 的 {@code ServerPlayer#drop}
 * 认收集，会进。本模组的两个掉落监听只管动物、怪物和 NPC，不受影响。
 * </p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDropsMixin {

    @Shadow
    protected int lastHurtByPlayerTime;

    // @WrapMethod 包住整个方法体（含别的模组注进来的代码），这样 finally 一定走得到
    @WrapMethod(method = "dropAllDeathLoot")
    private void kuvalich$captureDeathDrops(ServerLevel level, DamageSource source, Operation<Void> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        DropCaptureHolder holder = (DropCaptureHolder) self;
        List<ItemEntity> previous = holder.kuvalich$getCapturedDrops();
        List<ItemEntity> captured = new ArrayList<>();
        holder.kuvalich$setCapturedDrops(captured);
        try {
            original.call(level, source);
        } catch (Throwable t) {
            holder.kuvalich$setCapturedDrops(previous);
            kuvalich$release(self.level(), captured, t);
            throw t;
        } finally {
            holder.kuvalich$setCapturedDrops(previous);
        }

        // 本模组没人读掠夺等级，NeoForge 的事件里也没有了；照旧只认玩家主手
        int looting = source.getEntity() instanceof Player player
                ? KuvaEnchants.level(player.getMainHandItem(), Enchantments.LOOTING, level) : 0;
        LivingDropsEvent event = new LivingDropsEvent(self, source, captured, looting, lastHurtByPlayerTime > 0);
        Throwable postFailure = null;
        try {
            KuvaBus.post(event);
        } catch (Throwable t) {
            postFailure = t;
            throw t;
        } finally {
            // 监听抛异常时也照这里放：取消了的说明有人接手了这份掉落，不再放
            if (!event.isCanceled()) {
                kuvalich$release(self.level(), captured, postFailure);
            }
        }
    }

    // 一件放不进去不耽误后面的；本来就在抛异常的，放的时候出的错挂在它后面
    @Unique
    private static void kuvalich$release(Level level, List<ItemEntity> drops, @Nullable Throwable failure) {
        RuntimeException first = null;
        for (ItemEntity drop : drops) {
            try {
                level.addFreshEntity(drop);
            } catch (RuntimeException e) {
                if (failure != null) {
                    failure.addSuppressed(e);
                } else if (first == null) {
                    first = e;
                } else {
                    first.addSuppressed(e);
                }
            }
        }
        if (first != null) {
            throw first;
        }
    }
}
