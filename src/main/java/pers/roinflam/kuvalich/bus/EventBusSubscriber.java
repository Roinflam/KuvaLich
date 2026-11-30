package pers.roinflam.kuvalich.bus;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标在订阅类上：类里的 static {@link SubscribeEvent} 方法由平台入口按构建时生成的订阅清单登记到 {@link KuvaBus}。
 * 运行期不扫注解，清单生成读的就是这个注解和 {@link #side()}。
 * <p>
 * 仅客户端的订阅类只由客户端入口登记，专用服上连类都不加载。
 * </p>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface EventBusSubscriber {

    Side side() default Side.BOTH;

    enum Side {
        /** 双端都登记。监听参数不许是 {@code bus.event.client} 包下的客户端事件。 */
        BOTH,
        /** 只在客户端登记。 */
        CLIENT
    }
}
