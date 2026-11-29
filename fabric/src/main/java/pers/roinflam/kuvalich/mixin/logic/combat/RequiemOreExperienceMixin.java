package pers.roinflam.kuvalich.mixin.logic.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.block.RequiemOreBlock;

/**
 * 安魂矿石的经验。矿石的经验写在 NeoForge 的 {@code getExpDrop} 里（不带 @Override），Fabric 上没人调，
 * 改成原版矿石的出法：破坏后 {@code spawnAfterBreak} 要掉经验时按它抽一个数，过一遍附魔（同 NeoForge 的 BlockDropsEvent），
 * 走 {@code popExperience} 放出来；拆方块的经验事件会把这份收下、按事件里的数再放。
 */
@Mixin(BlockBehaviour.class)
public abstract class RequiemOreExperienceMixin {

    // 矿石没覆写 spawnAfterBreak，走的是 BlockBehaviour 这份空实现
    @Inject(method = "spawnAfterBreak", at = @At("TAIL"))
    private void kuvalich$requiemOreExperience(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool,
                                               boolean dropExperience, CallbackInfo ci) {
        if (!dropExperience || !((Object) this instanceof RequiemOreBlock ore)) {
            return;
        }
        int exp = EnchantmentHelper.processBlockExperience(level, tool,
                ore.getExpDrop(state, level, pos, null, null, tool));
        if (exp > 0) {
            ((BlockExperienceInvoker) ore).kuvalich$popExperience(level, pos, exp);
        }
    }
}
