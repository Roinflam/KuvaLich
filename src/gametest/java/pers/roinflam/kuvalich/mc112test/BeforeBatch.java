package pers.roinflam.kuvalich.mc112test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 方法签名是 {@code static void xxx(WorldServer)}，一个 batch 只能有一个 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface BeforeBatch {
    String batch();
}
