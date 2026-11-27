package pers.roinflam.kuvalich.mixin.logic.loot;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pers.roinflam.kuvalich.loot.OreDropRules;

/**
 * 挖矿倍率，对应 Forge 的全局战利品修饰器：Forge 在这个方法出结果前调 {@code modifyLoot}，这里在返回处改。
 * 方块掉落走 {@code getRandomItems(LootParams)} → 这里；别的表（箱子、生物）也经过，倍率规则只认带方块状态、玩家亲手挖的，原样放行。
 * Forge 的修饰器排在所有模组的修饰之后，这里和别的模组谁先谁后不保证。
 */
@Mixin(LootTable.class)
public abstract class LootTableOreDropMixin {

    @Inject(method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;",
            at = @At("RETURN"), cancellable = true)
    private void kuvalich$oreDropMultiplier(LootContext context, CallbackInfoReturnable<ObjectArrayList<ItemStack>> cir) {
        ObjectArrayList<ItemStack> loot = cir.getReturnValue();
        ObjectArrayList<ItemStack> modified = OreDropRules.applyMiningMultiplier(loot, context);
        if (modified != loot) {
            cir.setReturnValue(modified);
        }
    }
}
