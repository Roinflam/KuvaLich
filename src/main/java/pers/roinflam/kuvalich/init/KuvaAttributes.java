package pers.roinflam.kuvalich.init;

import net.minecraftforge.fml.common.registry.EntityEntry;
import pers.roinflam.kuvalich.mc112.attr.AttributeSupplier;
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

    public static void forEach(BiConsumer<EntityEntry, AttributeSupplier> sink) {
        sink.accept(KuvaLichEntities.KUVA_SLAVE.get(), KuvaSlaveEntity.createAttributes().build());
        sink.accept(KuvaLichEntities.KUVA_MASTER.get(), KuvaMasterEntity.createAttributes().build());
        sink.accept(KuvaLichEntities.KUVA_LARVLING.get(), KuvaLarvlingEntity.createAttributes().build());
    }
}
