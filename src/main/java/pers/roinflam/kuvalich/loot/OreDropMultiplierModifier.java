package pers.roinflam.kuvalich.loot;

import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.world.BlockEvent;

import java.util.List;

/**
 * 挖矿倍率：战甲词条 {@code oreDropMultiplier} 的结算入口
 *
 * <p>1.20.1 用全局战利品修饰器，因为那边没有方块掉落事件。1.12.2 有 {@code HarvestDropsEvent}：
 * 掉落列表已经过了原版时运，事件里同时带着挖的玩家、精准采集与否和方块状态，
 * 和修饰器拿到的三样东西相同，所以本倍率照旧是「在时运结果之上再乘一次」。</p>
 *
 * <p><b>与战利品掉落倍率的关系</b>：{@code itemDropMultiplier} 挂在
 * {@code LivingDropsEvent} 上只管生物掉落，两者作用域不相交，各乘各的。</p>
 *
 * @author RoinFlam
 */
public final class OreDropMultiplierModifier {

    private OreDropMultiplierModifier() {
    }

    public static void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        World world = event.getWorld();
        if (world == null || world.isRemote) {
            return;
        }
        List<ItemStack> drops = event.getDrops();
        List<ItemStack> out = OreDropRules.applyMiningMultiplier(drops, event.getState(), event.getHarvester(),
                event.isSilkTouching(), world.rand);
        if (out != drops) {
            drops.clear();
            drops.addAll(out);
        }
    }
}
