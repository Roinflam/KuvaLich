package pers.roinflam.kuvalich.mc112.config;

import java.util.Map;

/**
 * {@link ForgeConfigSpec#getValues()} 的返回形状：每层按声明先后排，值是下一层或 {@link ForgeConfigSpec.ConfigValue}。
 */
public interface UnmodifiableConfig {

    Map<String, Object> valueMap();
}
