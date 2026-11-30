package pers.roinflam.kuvalich.mc112.registry;

import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.potion.Potion;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.registries.IForgeRegistryEntry;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

// 1.20.1 Registries 里本模组用到的几个键。菜单、粒子、创造栏在 1.12.2 没有注册表，键只用来分流。
public final class Registries {

    public static final Key<Item> ITEM = new Key<>("item", Item.class);
    public static final Key<Block> BLOCK = new Key<>("block", Block.class);
    public static final Key<SoundEvent> SOUND_EVENT = new Key<>("sound_event", SoundEvent.class);
    public static final Key<Enchantment> ENCHANTMENT = new Key<>("enchantment", Enchantment.class);
    public static final Key<Potion> MOB_EFFECT = new Key<>("mob_effect", Potion.class);
    public static final Key<EntityEntry> ENTITY_TYPE = new Key<>("entity_type", EntityEntry.class);
    public static final Key<MenuType<?>> MENU = new Key<>("menu", null);
    public static final Key<SimpleParticleType> PARTICLE_TYPE = new Key<>("particle_type", null);
    public static final Key<CreativeModeTab> CREATIVE_MODE_TAB = new Key<>("creative_mode_tab", null);

    private Registries() {
    }

    public static final class Key<R> {
        private final String name;
        @Nullable
        private final Class<? extends IForgeRegistryEntry<?>> forgeType;

        private Key(@Nonnull String name, @Nullable Class<? extends IForgeRegistryEntry<?>> forgeType) {
            this.name = name;
            this.forgeType = forgeType;
        }

        @Nonnull
        public String name() {
            return name;
        }

        // Forge 注册表的条目类型；没有注册表的为 null
        @Nullable
        public Class<? extends IForgeRegistryEntry<?>> forgeType() {
            return forgeType;
        }

        @Override
        public String toString() {
            return "Registries.Key{" + name + "}";
        }
    }
}
