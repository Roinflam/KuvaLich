package pers.roinflam.kuvalich.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import pers.roinflam.kuvalich.init.KuvaLichEntities;
import pers.roinflam.kuvalich.utils.Reference;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 三种赤毒实体的同步数据：每个同步字段的序号和序列化器写成文本。
 *
 * <p>{@code defineId} 的先后决定序号，客户端和服务端靠序号对字段，挪类、改继承时顺序一变，
 * 老客户端连新服务端就会把数据读到别的字段上。这里拍下现在的样子。</p>
 */
@GameTestHolder(Reference.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SyncedDataGoldenTests {

    private SyncedDataGoldenTests() {
    }

    private static void export(GoldenText out, EntityType<?> type, Entity e) throws ReflectiveOperationException {
        out.line("== " + EntityType.getKey(type));
        Field f = SynchedEntityData.class.getDeclaredField("itemsById");
        f.setAccessible(true);
        Map<?, ?> items = (Map<?, ?>) f.get(e.getEntityData());
        TreeMap<Integer, String> byId = new TreeMap<>();
        for (Object item : items.values()) {
            EntityDataAccessor<?> a = ((SynchedEntityData.DataItem<?>) item).getAccessor();
            byId.put(a.getId(), "#" + EntityDataSerializers.getSerializedId(a.getSerializer()));
        }
        out.line("共 " + byId.size() + " 项");
        byId.forEach((id, s) -> out.line("  " + id + " " + s));
        List<String> own = new ArrayList<>();
        for (Class<?> c = e.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            if (!c.getName().startsWith("pers.roinflam.")) {
                continue;
            }
            for (Field d : c.getDeclaredFields()) {
                if (Modifier.isStatic(d.getModifiers()) && EntityDataAccessor.class.isAssignableFrom(d.getType())) {
                    d.setAccessible(true);
                    EntityDataAccessor<?> a = (EntityDataAccessor<?>) d.get(null);
                    own.add(String.format("%03d %s.%s #%d", a.getId(), c.getSimpleName(), d.getName(),
                            EntityDataSerializers.getSerializedId(a.getSerializer())));
                }
            }
        }
        own.sort(null);
        out.line("本模组声明的 " + own.size() + " 项");
        own.forEach(l -> out.line("  " + l));
    }

    @GameTest(template = "empty")
    public static void syncedDataGolden(GameTestHelper h) throws ReflectiveOperationException {
        GoldenText out = new GoldenText("SyncedDataGolden");
        List<EntityType<?>> types = List.of(KuvaLichEntities.KUVA_MASTER.get(), KuvaLichEntities.KUVA_SLAVE.get(),
                KuvaLichEntities.KUVA_LARVLING.get());
        for (EntityType<?> type : types) {
            Entity e = type.create(h.getLevel());
            h.assertTrue(e != null, "造不出 " + EntityType.getKey(type));
            export(out, type, e);
            e.discard();
        }
        out.write(h.getLevel().getServer());
        h.succeed();
    }
}
