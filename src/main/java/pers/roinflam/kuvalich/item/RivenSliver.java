package pers.roinflam.kuvalich.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumRarity;
import javax.annotation.Nonnull;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.controller.AnimationController;
import pers.roinflam.kuvalich.mc112.geo.RawAnimation;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.util.GeckoLibUtil;


/**
 * 裂罅碎块（1.20.1版本，GeckoLib 3D物品渲染 + idle动画）
 * Riven Sliver (1.20.1 version, GeckoLib 3D item rendering + idle animation)
 *
 * <p>GeckoLib 物品渲染器在两个加载器上接法不同，由各平台的子类接上；注册时经平台造实例。</p>
 */
public abstract class RivenSliver extends Item implements IAnimatable {

    /** idle浮动动画（循环播放） */
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");

    /** GeckoLib动画缓存 */
    private final AnimationFactory cache = GeckoLibUtil.createInstanceCache(this);

    protected RivenSliver(@Nonnull Item.Properties properties) {
        super(properties);
    }

    // ==================== GeckoLib 接口实现 ====================

    /**
     * 注册动画控制器
     * 裂罅碎块有idle浮动动画
     */
    @Override
    public void registerControllers(AnimationData.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle_controller", 0, state -> {
            state.getController().setAnimation(IDLE_ANIM);
            return PlayState.CONTINUE;
        }));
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