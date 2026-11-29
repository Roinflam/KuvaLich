package pers.roinflam.kuvalich.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import pers.roinflam.kuvalich.config.ClothConfigScreen;

// Mod Menu 没装时这个类不会被加载；打开的和 NeoForge 模组列表里「配置」按钮是同一个界面
public final class KuvaModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return ClothConfigScreen::createConfigScreen;
    }
}
