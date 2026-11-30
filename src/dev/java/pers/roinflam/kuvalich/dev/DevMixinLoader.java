package pers.roinflam.kuvalich.dev;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import zone.rong.mixinbooter.IEarlyMixinLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// 开发环境里模组是类目录，MixinBooter 只认 jar 清单里的 MixinConfigs，只好由这里把注入配置交给它。不进发布 jar
@IFMLLoadingPlugin.Name("KuvaLichDevMixins")
@IFMLLoadingPlugin.MCVersion("1.12.2")
public class DevMixinLoader implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override
    public List<String> getMixinConfigs() {
        List<String> configs = new ArrayList<>();
        for (String s : System.getProperty("kuvalich.dev.mixinConfigs", "").split(",")) {
            if (!s.trim().isEmpty()) configs.add(s.trim());
        }
        return configs;
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
