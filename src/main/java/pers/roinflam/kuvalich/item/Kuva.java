package pers.roinflam.kuvalich.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import javax.annotation.Nonnull;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.util.GeckoLibUtil;


/**
 * 赤毒（1.20.1版本，GeckoLib 3D物品渲染）
 * Kuva (1.20.1 version, GeckoLib 3D item rendering)
 *
 * <p>GeckoLib 物品渲染器在两个加载器上接法不同，由各平台的子类接上；注册时经平台造实例。</p>
 */
public abstract class Kuva extends Item implements IAnimatable {

    /** GeckoLib动画缓存 */
    private final AnimationFactory cache = GeckoLibUtil.createInstanceCache(this);

    protected Kuva(@Nonnull Item.Properties properties) {
        super(properties);
    }

    // ==================== GeckoLib 接口实现 ====================

    /**
     * 注册动画控制器
     * Kuva物品无动画，留空即可
     */
    @Override
    public void registerControllers(AnimationData.ControllerRegistrar controllers) {
        // 无动画
    }

    /**
     * 获取动画实例缓存
     */
    @Override
    public AnimationFactory getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== 原有逻辑（不变）====================

    @Override
    public @Nonnull EnumRarity getRarity(@Nonnull ItemStack stack) {
        return EnumRarity.EPIC;
    }
}