package com.leisure.gallery.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * 全局跨域配置
 * <p>
 * 来源白名单通过 app.cors.allowed-origins 配置（逗号分隔），
 * 默认仅放行本地前端开发地址；生产环境必须在 application-local.yml 或环境变量中配置为实际站点。
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    /**
     * 允许的来源白名单
     */
    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private List<String> allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                // 允许发送 Cookie
                .allowCredentials(true)
                // 只放行配置的白名单来源，禁止通配符与凭据模式同时开启
                .allowedOrigins(allowedOrigins.toArray(new String[0]))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("*");
    }
}
