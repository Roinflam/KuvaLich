package pers.roinflam.kuvalich.loot;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

import javax.annotation.Nonnull;
import java.util.function.Supplier;

/**
 * 挖矿倍率：战甲词条 {@code oreDropMultiplier} 的结算入口
 *
 * <p><b>为什么用 Global Loot Modifier 而不是事件</b>：Forge 1.20.1 <b>没有方块掉落事件</b>。
 * {@code BlockEvent.BreakEvent} 在掉落计算<b>之前</b>触发、只带经验值，拿不到掉落列表；
 * 整个 {@code net.minecraftforge.event} 下只有 {@code LivingDropsEvent} 与
 * {@code LivingExperienceDropEvent} 两个 Drop 事件，都只管生物。
 * 而 {@code Block#getDrops} 会把 {@link LootContextParams#THIS_ENTITY}（挖的玩家）与
 * {@link LootContextParams#TOOL}（镐子）塞进 {@code LootParams}，
 * 所以 GLM 里能同时拿到战甲属性、工具附魔和方块状态 —— 这是唯一一个三者齐全的位置。</p>
 *
 * <p><b>独立乘区</b>：GLM 跑在战利品表<b>之后</b>，也就是原版时运
 * （{@code ApplyBonusCount$OreDrops}，时运 III 最大 ×4）已经算完之后，
 * 所以本倍率天然是「在时运结果之上再乘一次」，不会和时运挤同一个加法池。</p>
 *
 * <p><b>与战利品掉落倍率的关系</b>：{@code itemDropMultiplier} 挂在
 * {@code LivingDropsEvent} 上只管生物掉落，两者作用域不相交，各乘各的。
 * 常见的掉落倍率模组同样只挂 {@code LivingDropsEvent}（一般不碰
 * 方块破坏和战利品表），所以挖矿这条路上一般没有第二个乘区。</p>
 *
 * @author RoinFlam
 */
public class OreDropMultiplierModifier extends LootModifier {

    public static final Supplier<Codec<OreDropMultiplierModifier>> CODEC = Suppliers.memoize(
            () -> RecordCodecBuilder.create(inst -> codecStart(inst)
                    .apply(inst, OreDropMultiplierModifier::new)));

    public OreDropMultiplierModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Nonnull
    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        return OreDropRules.applyMiningMultiplier(loot, context);
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
