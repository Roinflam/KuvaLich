package pers.roinflam.kuvalich.mc112test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 运行器靠这个注解找测试类（FML 扫类时记下的注解表），值是模板的命名空间 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface GameTestHolder {
    String value();
}
