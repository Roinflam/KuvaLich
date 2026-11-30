package pers.roinflam.kuvalich.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.entity.EnumCreatureType;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.platform.Services;

import java.util.function.Supplier;

/**
 * 实体注册类（尺寸修正版）
 * Entity registration class (size corrected)
 */
public class KuvaLichEntities {

    private static <T extends Entity> Supplier<EntityType<T>> register(String name, Supplier<EntityType<T>> factory) {
        return Services.registry().register(Registries.ENTITY_TYPE, name, factory);
    }

    public static void init() {
    }

    /**
     * 赤毒奴仆
     * Kuva Slave
     *
     * 原代码尺寸：1.5F x 2.9F
     * Original size: 1.5F x 2.9F
     */
    public static final Supplier<EntityType<KuvaSlaveEntity>> KUVA_SLAVE = register("kuva_slave",
            () -> EntityType.Builder.of(KuvaSlaveEntity::new, EnumCreatureType.MONSTER)
                    .sized(1.5F, 2.9F)  // 修正尺寸
                    .clientTrackingRange(8)
                    .updateInterval(3)
                    .build("kuva_slave"));

    /**
     * 赤毒玄骸
     * Kuva Master
     *
     * 原代码尺寸：1.75F x 3.4F
     * Original size: 1.75F x 3.4F
     */
    public static final Supplier<EntityType<KuvaMasterEntity>> KUVA_MASTER = register("kuva_master",
            () -> EntityType.Builder.of(KuvaMasterEntity::new, EnumCreatureType.MONSTER)
                    .sized(1.75F, 3.4F)  // 修正尺寸
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .fireImmune()
                    .build("kuva_master"));

    /**
     * 赤毒幼体：还没有玄骸的玩家附近出现，处决它诞生玄骸。骨架和奴仆同一套，渲染时整只缩到 0.75（见
     * KuvaLarvlingRenderer.MODEL_SCALE），碰撞箱按缩放后的身高 1.9 格，宽比玩家多一点
     * Kuva Larvling
     */
    public static final Supplier<EntityType<KuvaLarvlingEntity>> KUVA_LARVLING = register("kuva_larvling",
            () -> EntityType.Builder.of(KuvaLarvlingEntity::new, EnumCreatureType.MONSTER)
                    .sized(0.7F, 1.9F)
                    .clientTrackingRange(8)
                    .updateInterval(3)
                    .build("kuva_larvling"));
}