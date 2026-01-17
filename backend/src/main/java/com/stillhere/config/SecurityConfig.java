package com.stillhere.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable) // 禁用 CSRF (JWT 模式不需要)
                .authorizeHttpRequests(auth -> auth
                        .anyRequest().permitAll() // 暂时允许所有请求，认证逻辑由 JwtInterceptor 处理
                )
                .formLogin(AbstractHttpConfigurer::disable) // 禁用默认登录页
                .httpBasic(AbstractHttpConfigurer::disable); // 禁用 Basic Auth

        return http.build();
    }
}
