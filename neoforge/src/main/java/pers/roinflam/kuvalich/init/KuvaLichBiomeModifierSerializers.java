package pers.roinflam.kuvalich.init;

import com.mojang.serialization.MapCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import pers.roinflam.kuvalich.utils.Reference;
import pers.roinflam.kuvalich.worldgen.KuvaLichBiomeModifier;

/**
 * 群系修饰器的序列化器注册。数据包里
 * {@code data/kuvalich/neoforge/biome_modifier/kuvalich_modifier.json} 的
 * {@code "type": "kuvalich:kuvalich_modifier"} 对应这里登记的那个。
 */
public class KuvaLichBiomeModifierSerializers {

    public static final DeferredRegister<MapCodec<? extends BiomeModifier>> BIOME_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, Reference.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends BiomeModifier>, MapCodec<KuvaLichBiomeModifier>> KUVALICH_MODIFIER_CODEC =
            BIOME_MODIFIER_SERIALIZERS.register("kuvalich_modifier", () -> KuvaLichBiomeModifier.CODEC);

    public static void register(IEventBus modEventBus) {
        BIOME_MODIFIER_SERIALIZERS.register(modEventBus);
    }
}
