package com.gerardnantel.toolkit.telemetry.interception;

import org.springframework.aop.config.AopConfigUtils;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotationMetadata;

/**
 * Makes sure that Spring applies the call advisors to beans, when imported by a configuration class. Spring Boot does that by default, but
 * not with every combination of its {@code spring.aop} properties. With the proxy creator already there, this changes nothing. Otherwise it
 * follows Spring Boot's choice between class-based and interface-based proxies, so that beans can be injected by class where that is
 * expected.
 */
public final class CallInterceptionRegistrar implements ImportBeanDefinitionRegistrar {
    private final Environment environment;

    CallInterceptionRegistrar(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void registerBeanDefinitions(AnnotationMetadata importingClassMetadata, BeanDefinitionRegistry registry) {
        BeanDefinition addedProxyCreator = AopConfigUtils.registerAutoProxyCreatorIfNecessary(registry);
        if (addedProxyCreator != null && usesClassProxies()) {
            AopConfigUtils.forceAutoProxyCreatorToUseClassProxying(registry);
        }
    }

    private boolean usesClassProxies() {
        return environment.getProperty("spring.aop.proxy-target-class", boolean.class, true);
    }
}
