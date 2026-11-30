package pers.roinflam.kuvalich.config;

import pers.roinflam.kuvalich.mc112.config.ModConfig.Type;
import pers.roinflam.kuvalich.guide.GuideConfigSync;

import java.util.List;
import java.util.Objects;
import pers.roinflam.kuvalich.mc112.jdk.Compat;

/**
 * 本模组三份配置文件加载、重载、卸载之后要做的事。平台入口收到配置库的事件后调 {@link #onConfigEvent}。
 * <p>
 * 先后照 Forge 上原来各监听的实际先后写死：同一种事件里先跑只管这一种的，再跑三种都管的
 * （Forge 的监听表先放订子类事件的、后接订父类的），客户端那段排在最后。
 * </p>
 */
public final class KuvaConfigs {

    private static final List<Listener> ON_LOADING = Compat.listOf(
            ModuleConfig::onConfigLoading,
            HoverCardConfig::onHoverCardConfigLoading,
            GuideDisplayConfig::onGuideDisplayConfigLoading,
            EffectsDisplayConfig::onEffectsDisplayConfigLoading);

    private static final List<Listener> ON_RELOADING = Compat.listOf(
            GuideConfigSync::onConfigReloading,
            ModuleConfig::onConfigReloading,
            HoverCardConfig::onHoverCardConfigReloading,
            GuideDisplayConfig::onGuideDisplayConfigReloading,
            EffectsDisplayConfig::onEffectsDisplayConfigReloading);

    private static final List<Listener> ON_ANY = Compat.listOf(ModConfig::onConfigReload);

    private static volatile Listener clientListener;

    private KuvaConfigs() {
    }

    /**
     * 客户端入口在登记配置之前调一次。客户端那段引用客户端类，不能写进上面的表。
     */
    public static void setClientListener(Listener listener) {
        if (clientListener != null) {
            throw new IllegalStateException("配置事件的客户端监听已经设过了");
        }
        clientListener = Objects.requireNonNull(listener);
    }

    /**
     * @param fileName 配置文件名（如 {@code kuvalich-common.toml}）
     */
    public static void onConfigEvent(Kind kind, String fileName, Type type) {
        List<Listener> specific = switch (kind) {
            case LOADING -> ON_LOADING;
            case RELOADING -> ON_RELOADING;
            case UNLOADING -> Compat.listOf();
        };
        RuntimeException failure = null;
        // 这几段原来是各自独立的监听，一段抛了不能让后面的跟着不跑；跑完再把第一个异常抛出去
        for (Listener listener : specific) {
            failure = run(listener, fileName, type, failure);
        }
        for (Listener listener : ON_ANY) {
            failure = run(listener, fileName, type, failure);
        }
        Listener client = clientListener;
        if (client != null) {
            failure = run(client, fileName, type, failure);
        }
        if (failure != null) {
            throw failure;
        }
    }

    private static RuntimeException run(Listener listener, String fileName, Type type, RuntimeException failure) {
        try {
            listener.on(fileName, type);
        } catch (RuntimeException e) {
            if (failure == null) {
                return e;
            }
            failure.addSuppressed(e);
        }
        return failure;
    }

    public enum Kind {
        LOADING,
        RELOADING,
        UNLOADING
    }

    @FunctionalInterface
    public interface Listener {
        void on(String fileName, Type type);
    }
}
