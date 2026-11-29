package pers.roinflam.kuvalich.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import pers.roinflam.kuvalich.client.renderer.KuvaItemRenderer;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nonnull;
import java.util.function.Consumer;

/**
 * 赤毒（1.20.1版本，GeckoLib 3D物品渲染）
 * Kuva (1.20.1 version, GeckoLib 3D item rendering)
 *
 * <p>GeckoLib 只在物理客户端调 {@link #createGeoRenderer}，专用服上不会碰渲染器类。</p>
 */
public class Kuva extends Item implements GeoItem {

    /** GeckoLib动画缓存 */
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public Kuva(@Nonnull Item.Properties properties) {
        super(properties.rarity(Rarity.EPIC));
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

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(KuvaItemRenderer.provider());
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