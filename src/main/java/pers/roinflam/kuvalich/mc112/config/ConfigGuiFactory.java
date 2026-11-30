package pers.roinflam.kuvalich.mc112.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.IConfigElement;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 模组列表里「配置」按钮打开的界面：Forge 自带的 {@link GuiConfig}，顶替 1.20.1 的 Cloth Config 界面。
 * <p>
 * 三份配置文件的每个小节一个按钮，按定义先后排。名字和提示先找 {@code config.kuvalich.<键>} / {@code .tooltip} 的翻译，
 * 没有翻译的显示键名、提示显示配置文件里的说明。点完成后改过的文件照常校验、写回、发重载。
 */
@SideOnly(Side.CLIENT)
public class ConfigGuiFactory implements IModGuiFactory {

    private static final String MOD_ID = "kuvalich";
    private static final String LANG_PREFIX = "config." + MOD_ID + ".";

    @Override
    public void initialize(Minecraft minecraft) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public boolean hasConfigGui() {
        return true;
    }

    @Override
    public GuiScreen createConfigGui(GuiScreen parentScreen) {
        return new GuiConfig(parentScreen, elements(), MOD_ID, false, false, I18n.format(LANG_PREFIX + "title"));
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return Collections.emptySet();
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (MOD_ID.equals(event.getModID())) {
            ConfigTracker.applyEdits();
        }
    }

    private static List<IConfigElement> elements() {
        List<IConfigElement> out = new ArrayList<>();
        for (ModConfig config : ConfigTracker.configs()) {
            if (!config.isLoaded()) {
                continue;
            }
            Configuration cfg = config.configuration();
            List<String> seen = new ArrayList<>();
            for (List<String> path : config.getSpec().categories()) {
                String top = path.get(0);
                if (seen.contains(top)) {
                    continue;
                }
                seen.add(top);
                ConfigCategory category = cfg.getCategory(top);
                label(cfg, category);
                out.add(new ConfigElement(category));
            }
        }
        return out;
    }

    private static void label(Configuration cfg, ConfigCategory category) {
        category.setLanguageKey(LANG_PREFIX + "category." + category.getName());
        for (Property p : category.getOrderedValues()) {
            p.setLanguageKey(propertyKey(category.getQualifiedName(), p.getName()));
        }
        for (ConfigCategory child : category.getChildren()) {
            label(cfg, child);
        }
    }

    // 1.20.1 有的项带小节前缀（config.kuvalich.panel.showStacks），有的不带；从最长的路径往短里找
    private static String propertyKey(String categoryPath, String name) {
        String path = categoryPath;
        while (!path.isEmpty()) {
            String key = LANG_PREFIX + path + "." + name;
            if (I18n.hasKey(key)) {
                return key;
            }
            int dot = path.indexOf(Configuration.CATEGORY_SPLITTER);
            path = dot < 0 ? "" : path.substring(dot + 1);
        }
        return LANG_PREFIX + name;
    }
}
