package pers.roinflam.kuvalich.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import pers.roinflam.kuvalich.client.renderer.RivenSliverItemRenderer;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nonnull;
import java.util.function.Consumer;

/**
 * 裂罅碎块（1.20.1版本，GeckoLib 3D物品渲染 + idle动画）
 * Riven Sliver (1.20.1 version, GeckoLib 3D item rendering + idle animation)
 *
 * <p>GeckoLib 只在物理客户端调 {@link #createGeoRenderer}，专用服上不会碰渲染器类。</p>
 */
public class RivenSliver extends Item implements GeoItem {

    /** idle浮动动画（循环播放） */
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");

    /** GeckoLib动画缓存 */
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public RivenSliver(@Nonnull Item.Properties properties) {
        super(properties.rarity(Rarity.EPIC));
    }

    // ==================== GeckoLib 接口实现 ====================

    /**
     * 注册动画控制器
     * 裂罅碎块有idle浮动动画
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle_controller", 0, state -> {
            state.getController().setAnimation(IDLE_ANIM);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(RivenSliverItemRenderer.provider());
    }

    /**
     * 获取动画实例缓存
     */
    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ==================== 原有逻辑（不变）====================
}