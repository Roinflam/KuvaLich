package pers.roinflam.kuvalich.init;

import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;
import pers.roinflam.kuvalich.mc112.registry.Registries;
import pers.roinflam.kuvalich.platform.Services;
import pers.roinflam.kuvalich.utils.Reference;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * 实体注册类（尺寸修正版）
 * Entity registration class (size corrected)
 *
 * <p>1.12.2：尺寸和防火写在各实体的构造里（setSize、isImmuneToFire），注册项只管名字、网络编号和追踪。
 * 名字和网络编号沿用 2.0.0（奴仆 0、玄骸 1），幼体往后排。追踪距离照 1.20.1 的区块数换成格数。</p>
 */
public class KuvaLichEntities {

    private static Supplier<EntityEntry> register(String name, int networkId, Class<? extends Entity> type,
                                                  int trackingChunks, int updateInterval,
                                                  @Nullable int[] eggColors) {
        return Services.registry().register(Registries.ENTITY_TYPE, name, () -> {
            EntityEntryBuilder<Entity> builder = EntityEntryBuilder.create()
                    .entity(type)
                    .id(new ResourceLocation(Reference.MOD_ID, name), networkId)
                    .name(name)
                    .tracker(trackingChunks * 16, updateInterval, true);
            if (eggColors != null) {
                builder.egg(eggColors[0], eggColors[1]);
            }
            return builder.build();
        });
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
    // 2.0.0 的奴仆、玄骸用的是原版刷怪蛋（带 EntityTag），原版只孵登记过蛋色的实体，老蛋要能孵就得照样登记
    public static final Supplier<EntityEntry> KUVA_SLAVE = register("kuva_slave", 0, KuvaSlaveEntity.class,
            8, 3, new int[]{0x8B0000, 0x35363F});

    public static final Supplier<EntityEntry> KUVA_MASTER = register("kuva_master", 1, KuvaMasterEntity.class,
            10, 3, new int[]{0x3D3B4B, 0xC09846});

    public static final Supplier<EntityEntry> KUVA_LARVLING = register("kuva_larvling", 2, KuvaLarvlingEntity.class,
            8, 3, null);
}
