package io.github.seraphina.nyx.sys.agent.asm.ann;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface AutoRegister {
    boolean canRedfine() default false;

    boolean canRetrans() default false;

    int order() default 0;
}
