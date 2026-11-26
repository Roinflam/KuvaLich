package pers.roinflam.kuvalich.item;

import net.minecraft.network.chat.Component;
import pers.roinflam.kuvalich.utils.KuvaPalette;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import pers.roinflam.kuvalich.bus.event.client.ItemTooltipEvent;
import pers.roinflam.kuvalich.bus.EventBusSubscriber;
import pers.roinflam.kuvalich.bus.SubscribeEvent;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * 赤毒（1.20.1版本，GeckoLib 3D物品渲染）
 * Kuva (1.20.1 version, GeckoLib 3D item rendering)
 *
 * <p>GeckoLib 物品渲染器在两个加载器上接法不同，由各平台的子类接上；注册时经平台造实例。</p>
 */
@EventBusSubscriber(side = EventBusSubscriber.Side.CLIENT)
public abstract class Kuva extends Item implements GeoItem {

    /** GeckoLib动画缓存 */
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    protected Kuva(@Nonnull Item.Properties properties) {
        super(properties);
    }

    // ==================== GeckoLib 接口实现 ====================

    /**
     * 注册动画控制器
     * Kuva物品无动画，留空即可
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // 无动画
    }

    /**
     * 获取动画实例缓存
     */
    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== 原有逻辑（不变）====================

    @SubscribeEvent(order = 6)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack itemStack = event.getItemStack();
        Item item = itemStack.getItem();

        if (item instanceof Kuva) {
            List<Component> tooltip = event.getToolTip();
            tooltip.add(1, Component.translatable(item.getDescriptionId() + ".tooltip")
                    .withStyle(style -> style.withColor(TextColor.fromRgb(KuvaPalette.MUTED)).withItalic(true)));
        }
    }

    @Override
    public @NotNull Rarity getRarity(@NotNull ItemStack stack) {
        return Rarity.EPIC;
    }
}