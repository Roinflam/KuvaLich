package pers.roinflam.kuvalich.mc112.config;

/**
 * 配置文件读进来、改过重读、卸下时发给 {@link ConfigTracker#setListener} 登记的那一个监听。
 */
public abstract class ModConfigEvent {

    private final ModConfig config;

    ModConfigEvent(ModConfig config) {
        this.config = config;
    }

    public ModConfig getConfig() {
        return config;
    }

    public static final class Loading extends ModConfigEvent {
        Loading(ModConfig config) {
            super(config);
        }
    }

    public static final class Reloading extends ModConfigEvent {
        Reloading(ModConfig config) {
            super(config);
        }
    }

    public static final class Unloading extends ModConfigEvent {
        Unloading(ModConfig config) {
            super(config);
        }
    }
}
