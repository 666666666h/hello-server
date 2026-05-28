package com.stu.helloserver.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String method = request.getMethod();
        String uri = request.getRequestURI();

        // 放行规则：
        // 1. POST /api/users（注册）放行
        boolean isRegister = "POST".equalsIgnoreCase(method) && "/api/users".equals(uri);
        // 2. POST /api/users/login（登录）放行（已在 WebConfig 中放行，但这里再次判断也无妨）
        boolean isLogin = "POST".equalsIgnoreCase(method) && "/api/users/login".equals(uri);
        // 3. 注意：GET /api/users/{id} 不再放行，需要 Token（用于演示携带Token访问受保护资源）

        if (isRegister || isLogin) {
            return true;
        }

        // 其他请求需要 Token
        String token = request.getHeader("Authorization");
        if (token == null || token.isEmpty()) {
            response.setContentType("application/json;charset=UTF-8");
            String errorJson = "{\"code\": 401, \"msg\": \"非法操作: 需要授权\"}";
            response.getWriter().write(errorJson);
            return false;
        }
        return true;
    }
}