package com.caption.server.common.security;

import com.caption.server.common.exception.BizException;
import com.caption.server.modules.auth.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** 角色权限拦截器：在登录拦截器之后执行，越权返回 403。 */
@Component
public class PermissionInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response, @NonNull Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RequireRole annotation = method.getMethodAnnotation(RequireRole.class);
        if (annotation == null) {
            annotation = method.getBeanType().getAnnotation(RequireRole.class);
        }
        if (annotation == null) {
            return true;
        }
        UserContext.CurrentUser user = UserContext.require();
        Role current = user.role();
        boolean allowed = current != null
                && Arrays.stream(annotation.value()).anyMatch(role -> role == current);
        if (!allowed) {
            throw BizException.forbidden("无权访问该资源");
        }
        return true;
    }
}
