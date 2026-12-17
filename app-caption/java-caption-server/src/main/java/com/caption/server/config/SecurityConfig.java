package com.caption.server.config;

import com.caption.server.common.security.PermissionInterceptor;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.auth.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 登录拦截器：解析 Bearer Token 注入 UserContext，请求结束清理。 */
@Configuration
public class SecurityConfig implements WebMvcConfigurer {

    private final TokenService tokenService;
    private final PermissionInterceptor permissionInterceptor;

    public SecurityConfig(TokenService tokenService, PermissionInterceptor permissionInterceptor) {
        this.tokenService = tokenService;
        this.permissionInterceptor = permissionInterceptor;
    }

    @Override
    public void addInterceptors(@NonNull InterceptorRegistry registry) {
        registry.addInterceptor(new AuthInterceptor())
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/login", "/api/health");
        registry.addInterceptor(permissionInterceptor)
                .addPathPatterns("/api/**");
    }

    private class AuthInterceptor implements HandlerInterceptor {

        @Override
        public boolean preHandle(@NonNull HttpServletRequest request,
                @NonNull HttpServletResponse response, @NonNull Object handler) {
            String authorization = request.getHeader("Authorization");
            String token = authorization != null && authorization.startsWith("Bearer ")
                    ? authorization.substring(7) : null;
            UserContext.set(tokenService.verify(token));
            return true;
        }

        @Override
        public void afterCompletion(@NonNull HttpServletRequest request,
                @NonNull HttpServletResponse response, @NonNull Object handler, Exception ex) {
            UserContext.clear();
        }
    }
}
