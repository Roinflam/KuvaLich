package pers.roinflam.kuvalich.mixin.logic.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pers.roinflam.kuvalich.block.RequiemOreBlock;

/**
 * 安魂矿石的经验。矿石的经验写在 Forge 加的 {@code getExpDrop} 里（不带 @Override），Fabric 上没人调，
 * 改成原版矿石的出法：破坏后 {@code spawnAfterBreak} 要掉经验时按它抽一个数，走 {@code popExperience} 放出来，
 * 挖掘经验事件在 {@code popExperience} 上照常改倍率。时运、精准采集从挖掘用的工具上读，同 Forge 的 {@code dropXpForBlock}。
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
        int fortune = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_FORTUNE, tool);
        int silkTouch = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool);
        int exp = ore.getExpDrop(state, level, level.random, pos, fortune, silkTouch);
        if (exp > 0) {
            ((BlockExperienceInvoker) ore).kuvalich$popExperience(level, pos, exp);
        }
    }
}
