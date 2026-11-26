package pers.roinflam.kuvalich.client.gui.guide;

import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nonnull;

/**
 * 资源重载时让指南内容失效
 *
 * <p>F3+T、换资源包、<b>切换语言</b>都会走一遍客户端资源重载（1.20 的语言界面点完成就是
 * {@code reloadResourcePacks}），所以挂在这里一处就同时覆盖了「改完 JSON 想看效果」和「换语言」。
 * 只做失效、不做加载：真正读文件等到下次打开指南时才做，没人看书时重载不多花一毫秒。</p>
 *
 * @author RoinFlam
 */
@OnlyIn(Dist.CLIENT)
public final class GuideReloadListener implements ResourceManagerReloadListener {

    public GuideReloadListener() {}

    @Override
    public void onResourceManagerReload(@Nonnull ResourceManager manager) {
        GuideContentLoader.invalidate();
    }
}
