package pers.roinflam.kuvalich.gametest;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.nio.file.Files;
import java.nio.file.Path;

// 存档升级验收「装回附属模组」那一步用：测试服目录下有 kuvalich-x2-othermod 时注册 othermod:thing，
// 测试存档里读不出的那几条就是这个 id（othermod:ench 由同一轮放进世界的数据包给）
@EventBusSubscriber(modid = "kuvalich", bus = EventBusSubscriber.Bus.MOD)
public final class OtherModStandIn {

    private OtherModStandIn() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        if (!Files.exists(Path.of("kuvalich-x2-othermod"))) {
            return;
        }
        event.register(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("othermod", "thing"),
                () -> new Item(new Item.Properties()));
    }
}
