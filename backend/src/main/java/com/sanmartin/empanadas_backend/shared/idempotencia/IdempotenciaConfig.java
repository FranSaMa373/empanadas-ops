package com.sanmartin.empanadas_backend.shared.idempotencia;

import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Role;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Wires {@link Idempotente}: one advisor around every annotated method, and scheduling for the daily
 * cleanup. A plain Spring AOP advisor instead of an {@code @Aspect}: AspectJ is not on the classpath
 * and one annotation-matching pointcut does not need it. Infrastructure role, so the auto-proxy
 * creator that already proxies {@code @Transactional} beans applies it too.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class IdempotenciaConfig {

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor idempotenciaAdvisor(@Lazy IdempotenciaInterceptor interceptor) {
        return new DefaultPointcutAdvisor(new AnnotationMatchingPointcut(null, Idempotente.class, true), interceptor);
    }
}
