package pers.roinflam.kuvalich.mc112test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 和 1.20.1 的 {@code net.minecraft.gametest.framework.GameTest} 同名同属性。
 * 1.12.2 的测试台只认 {@code rotationSteps = 0}、{@code attempts = 1}、{@code requiredSuccesses = 1}，
 * 写了别的值的用例直接记失败。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface GameTest {
    int timeoutTicks() default 100;

    String batch() default "defaultBatch";

    int rotationSteps() default 0;

    boolean required() default true;

    String templateNamespace() default "";

    String template() default "";

    long setupTicks() default 0L;

    int attempts() default 1;

    int requiredSuccesses() default 1;
}
