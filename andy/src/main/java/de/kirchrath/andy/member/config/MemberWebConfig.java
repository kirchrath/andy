package de.kirchrath.andy.member.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import de.kirchrath.andy.member.inbound.MemberAccessInterceptor;
import de.kirchrath.andy.platform.api.ServerEdition;

/** Every request of a member for a tenant keeps the member list of the tenant up to date. */
@ServerEdition
@Configuration(proxyBeanMethods = false)
public class MemberWebConfig implements WebMvcConfigurer {

    private final MemberAccessInterceptor accessInterceptor;

    public MemberWebConfig(MemberAccessInterceptor accessInterceptor) {
        this.accessInterceptor = accessInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(accessInterceptor);
    }
}
