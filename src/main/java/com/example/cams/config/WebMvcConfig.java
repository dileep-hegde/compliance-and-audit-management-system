package com.example.cams.config;

import com.example.cams.security.GatewayHeaderInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final GatewayHeaderInterceptor gatewayHeaderInterceptor;

    public WebMvcConfig(GatewayHeaderInterceptor gatewayHeaderInterceptor) {
        this.gatewayHeaderInterceptor = gatewayHeaderInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(gatewayHeaderInterceptor)
                .addPathPatterns("/api/**");
    }
}
