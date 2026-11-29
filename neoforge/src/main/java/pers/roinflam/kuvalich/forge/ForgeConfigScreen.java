package pers.roinflam.kuvalich.forge;

import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import pers.roinflam.kuvalich.config.ClothConfigScreen;

/** 模组列表里「配置」按钮。只在客户端、装了 Cloth Config 时调，主类里不直接引用界面类。 */
public final class ForgeConfigScreen {

    private ForgeConfigScreen() {
    }

    public static void register(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (modContainer, parent) -> ClothConfigScreen.createConfigScreen(parent));
    }
}
