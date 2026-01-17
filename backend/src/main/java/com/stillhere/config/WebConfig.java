package com.stillhere.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置
 * 配置跨域资源共享 (CORS)
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private JwtInterceptor jwtInterceptor;

    @Override
    public void addInterceptors(org.springframework.web.servlet.config.annotation.InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/api/**") // 拦截所有 API 请求
                .excludePathPatterns(
                        "/api/v1/auth/**", // 放行登录注册
                        "/api/v1/config", // 放行配置接口 (如果需要在未登录时获取部分配置)
                        "/api/v1/auth/public-key", // 放行公钥接口
                        "/error");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 允许所有路径的跨域请求
        registry.addMapping("/**")
                // 允许所有来源（开发环境方便调试，生产环境建议指定域名）
                .allowedOriginPatterns("*")
                // 允许的方法
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                // 允许的头信息
                .allowedHeaders("*")
                // 允许携带凭证（如Cookie）
                .allowCredentials(true)
                // 预检请求缓存时间（1小时）
                .maxAge(3600);
    }
}
