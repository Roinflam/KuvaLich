package pers.roinflam.kuvalich.bus;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标在监听方法上：public、只有一个参数，参数类型是 {@link Event} 的子类（父类上的监听也收得到子类事件）。
 * 用 {@link KuvaBus#register(Class)} 登记时方法要是 static，用 {@link KuvaBus#register(Object)} 登记时要是实例方法。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface SubscribeEvent {

    EventPriority priority() default EventPriority.NORMAL;

    /** 事件已被取消时还要不要收到。只对 {@link ICancellableEvent} 有意义。 */
    boolean receiveCanceled() default false;

    /**
     * 同一档内的排序值，从小到大执行，相同的按登记先后（静态监听按订阅清单的类名顺序、同一类里按方法名）。
     * Forge 上同档先后由加载器遍历类的顺序决定，换总线后要和原来一样就得照基准钉这个值。
     */
    int order() default 0;

    /** 监听分阶段发的事件时要哪几个阶段，见 {@link EventStage}。不分阶段的事件不写。 */
    EventStage[] stage() default {};
}
