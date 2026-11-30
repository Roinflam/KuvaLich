package pers.roinflam.kuvalich.mc112test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 和 Forge 一样：没写或写 true 时测试名和模板名前面带上小写类名 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface PrefixGameTestTemplate {
    boolean value() default true;
}
