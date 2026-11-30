package pers.roinflam.kuvalich.mc112.attr;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.RangedAttribute;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

// 1.12.2 没有属性注册表：自建的属性是常量，实体构造时挂到属性表上，存档里按名字存取。
@Mod.EventBusSubscriber(modid = "kuvalich")
public final class AttributeRegistry {

    // 1.20.1 Forge 的 forge:entity_reach（默认 3、0～1024、同步给客户端、只有玩家有）
    public static final IAttribute ENTITY_REACH =
            new RangedAttribute(null, "kuvalich.entity_reach", 3.0D, 0.0D, 1024.0D).setShouldWatch(true);

    private static final List<Entry> ENTRIES = new CopyOnWriteArrayList<>();

    static {
        register(ENTITY_REACH, e -> e instanceof EntityPlayer);
    }

    private AttributeRegistry() {
    }

    public static void register(@Nonnull IAttribute attribute, @Nonnull Predicate<EntityLivingBase> applies) {
        ENTRIES.add(new Entry(attribute, applies));
    }

    @SubscribeEvent
    public static void onEntityConstructing(@Nonnull EntityEvent.EntityConstructing event) {
        if (!(event.getEntity() instanceof EntityLivingBase)) {
            return;
        }
        EntityLivingBase living = (EntityLivingBase) event.getEntity();
        AbstractAttributeMap map = living.getAttributeMap();
        for (Entry entry : ENTRIES) {
            if (entry.applies.test(living) && map.getAttributeInstance(entry.attribute) == null) {
                map.registerAttribute(entry.attribute);
            }
        }
    }

    private static final class Entry {
        final IAttribute attribute;
        final Predicate<EntityLivingBase> applies;

        Entry(IAttribute attribute, Predicate<EntityLivingBase> applies) {
            this.attribute = attribute;
            this.applies = applies;
        }
    }
}
