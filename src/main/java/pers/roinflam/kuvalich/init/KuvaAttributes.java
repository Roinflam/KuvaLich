package pers.roinflam.kuvalich.init;

import net.minecraft.world.entity.EntityType;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import pers.roinflam.kuvalich.entity.KuvaLarvlingEntity;
import pers.roinflam.kuvalich.entity.KuvaMasterEntity;
import pers.roinflam.kuvalich.entity.KuvaSlaveEntity;

import java.util.function.BiConsumer;

/**
 * 三种赤毒实体的默认属性，由平台入口在各自的登记时机交出去。
 */
public final class KuvaAttributes {

    private KuvaAttributes() {
    }

    public static void forEach(BiConsumer<EntityType<? extends EntityLivingBase>, AttributeSupplier> sink) {
        sink.accept(KuvaLichEntities.KUVA_SLAVE.get(), KuvaSlaveEntity.createAttributes().build());
        sink.accept(KuvaLichEntities.KUVA_MASTER.get(), KuvaMasterEntity.createAttributes().build());
        sink.accept(KuvaLichEntities.KUVA_LARVLING.get(), KuvaLarvlingEntity.createAttributes().build());
    }
}
