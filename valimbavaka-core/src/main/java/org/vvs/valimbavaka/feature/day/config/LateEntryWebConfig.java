package org.vvs.valimbavaka.feature.day.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Écritures comptées sur la journée en cours : leur heure de saisie est contrôlée au rejeu (SYS-17). */
@Configuration(proxyBeanMethods = false)
class LateEntryWebConfig implements WebMvcConfigurer {

    private static final String[] DAY_BOUND_PATHS = {
        "/api/v1/sales",
        "/api/v1/expenses",
        "/api/v1/withdrawals",
        "/api/v1/service-records",
        "/api/v1/invoices/*/credit-note",
        "/api/v1/deliveries/*/deliver",
        "/api/v1/days",
        "/api/v1/days/closing/**"
    };

    private final LateEntryInterceptor interceptor;

    LateEntryWebConfig(LateEntryInterceptor interceptor) {
        this.interceptor = interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor).addPathPatterns(DAY_BOUND_PATHS);
    }
}
