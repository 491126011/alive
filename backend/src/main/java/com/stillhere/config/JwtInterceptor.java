package com.stillhere.config;

import com.stillhere.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class JwtInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 放行 OPTIONS 请求 (CORS 预检)
        System.out.println("[JwtInterceptor] Path: " + request.getRequestURI() + " Method: " + request.getMethod());
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // 显式放行认证相关路径
        String path = request.getRequestURI();
        if (path.contains("/api/v1/auth/") || path.contains("/api/v1/config")) {
            return true;
        }

        final String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                // 验证 token (这里只验证是否过期和签名正确，实际生产应查询数据库验证用户是否存在)
                // 简单起见，只要能解析出 userId 就算通过
                Long userId = jwtUtil.extractUserId(token);
                if (userId != null) {
                    // 将 userId 存入 request 属性，方便 Controller 获取
                    request.setAttribute("userId", userId);
                    return true;
                }
            } catch (Exception e) {
                // Token 无效或过期
            }
        }

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"message\":\"未授权或Token已过期\"}");
        return false;
    }
}
