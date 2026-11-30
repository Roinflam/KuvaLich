package pers.roinflam.kuvalich.fabric.gametest;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.nio.file.Files;
import java.nio.file.Path;

// 存档升级验收「装回附属模组」那一步用：测试服目录下有 kuvalich-x2-othermod 时注册 othermod:thing，
// 测试存档里读不出的那几条就是这个 id（othermod:ench 由同一轮放进世界的数据包给）
public final class OtherModStandIn implements ModInitializer {

    @Override
    public void onInitialize() {
        if (!Files.exists(Path.of("kuvalich-x2-othermod"))) {
            return;
        }
        Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("othermod", "thing"),
                new Item(new Item.Properties()));
    }
}
