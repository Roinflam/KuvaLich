package net.neoforged.neoforge.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// 只给 common 的测试过编译用，不进任何 jar；保留策略和目标要和 NeoForge 的一致，NeoForge 运行期认的是写进 class 文件的那份
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface GameTestHolder {
    String value() default "minecraft";
}
