package pers.roinflam.kuvalich.mc112.registry;

import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.IForgeRegistryEntry;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

// 1.20.1 DeferredRegister 的同名替身：先登记工厂，到对应的 RegistryEvent.Register 时按登记顺序建出来注册。
public final class DeferredRegister<T extends IForgeRegistryEntry<T>> {

    private final Class<T> type;
    private final String modid;
    private final List<Entry<T, ? extends T>> entries = new ArrayList<>();
    private final List<RegistryObject<T>> view = new ArrayList<>();
    private boolean registered;

    private DeferredRegister(@Nonnull Class<T> type, @Nonnull String modid) {
        this.type = type;
        this.modid = modid;
    }

    @Nonnull
    public static <T extends IForgeRegistryEntry<T>> DeferredRegister<T> create(@Nonnull Class<T> type, @Nonnull String modid) {
        return new DeferredRegister<>(type, modid);
    }

    @Nonnull
    public Class<T> getRegistryType() {
        return type;
    }

    @Nonnull
    @SuppressWarnings("unchecked")
    public <I extends T> RegistryObject<I> register(@Nonnull String name, @Nonnull Supplier<? extends I> factory) {
        if (registered) {
            throw new IllegalStateException("注册事件已经过去，不能再登记：" + modid + ":" + name);
        }
        RegistryObject<I> obj = new RegistryObject<>(new ResourceLocation(modid, name));
        entries.add(new Entry<>(name, factory, obj));
        view.add((RegistryObject<T>) (RegistryObject<?>) obj);
        return obj;
    }

    public void register(@Nonnull EventBus bus) {
        bus.register(this);
    }

    @Nonnull
    public Collection<RegistryObject<T>> getEntries() {
        return Collections.unmodifiableList(view);
    }

    // 1.12.2 的总线按参数的原始类型分发，写成泛型参数一次都收不到，只能收原始类型再比
    @SubscribeEvent
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void onRegister(RegistryEvent.Register event) {
        if (event.getGenericType() != type) {
            return;
        }
        IForgeRegistry<T> registry = event.getRegistry();
        for (Entry<T, ? extends T> entry : entries) {
            registerOne(registry, entry);
        }
        registered = true;
    }

    private <I extends T> void registerOne(@Nonnull IForgeRegistry<T> registry, @Nonnull Entry<T, I> entry) {
        I value = entry.factory.get();
        if (value == null) {
            throw new IllegalStateException("注册项工厂返回了 null：" + entry.object.getId());
        }
        if (value.getRegistryName() == null) {
            value.setRegistryName(entry.object.getId());
        }
        applyDefaultName(value, modid + "." + entry.name);
        registry.register(value);
        entry.object.set(value);
    }

    // 只补没设过的：物品、方块的翻译键因此是 item.kuvalich.<名> / tile.kuvalich.<名>，附魔是 enchantment.kuvalich.<名>
    private static void applyDefaultName(@Nonnull Object value, @Nonnull String key) {
        if (value instanceof Enchantment) {
            Enchantment e = (Enchantment) value;
            if ("enchantment.null".equals(e.getName())) {
                e.setName(key);
            }
        } else if (value instanceof Potion) {
            Potion p = (Potion) value;
            if (p.getName().isEmpty()) {
                p.setPotionName("effect." + key);
            }
        } else if (value instanceof Block) {
            Block b = (Block) value;
            if ("tile.null".equals(b.getUnlocalizedName())) {
                b.setUnlocalizedName(key);
            }
        } else if (value instanceof Item) {
            Item i = (Item) value;
            if ("item.null".equals(i.getUnlocalizedName())) {
                i.setUnlocalizedName(key);
            }
        }
    }

    private static final class Entry<T, I extends T> {
        final String name;
        final Supplier<? extends I> factory;
        final RegistryObject<I> object;

        Entry(String name, Supplier<? extends I> factory, RegistryObject<I> object) {
            this.name = name;
            this.factory = factory;
            this.object = object;
        }
    }
}
