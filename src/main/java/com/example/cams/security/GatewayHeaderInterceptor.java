package com.example.cams.security;

import com.example.cams.exception.ForbiddenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class GatewayHeaderInterceptor implements HandlerInterceptor {

    static final String H_USER_ID = "X-User-Id";
    static final String H_USER_ROLE = "X-User-Role";
    static final String H_USER_NAME = "X-User-Name";
    static final String H_ORG_ID = "X-Organization-Id";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String userId = request.getHeader(H_USER_ID);
        String role = request.getHeader(H_USER_ROLE);
        String userName = request.getHeader(H_USER_NAME);
        String orgId = request.getHeader(H_ORG_ID);

        if (!StringUtils.hasText(userId) || !StringUtils.hasText(role)) {
            throw new ForbiddenException(
                    "Gateway identity headers missing: " + H_USER_ID + " and " + H_USER_ROLE + " are required");
        }

        UserContext ctx = new UserContext(
                parseLong(userId, H_USER_ID),
                userName,
                stripRolePrefix(role),
                StringUtils.hasText(orgId) ? parseLong(orgId, H_ORG_ID) : null
        );
        SecurityContextHolder.set(ctx);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        SecurityContextHolder.clear();
    }

    private static Long parseLong(String raw, String headerName) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw new ForbiddenException(headerName + " is not a valid numeric id");
        }
    }

    private static String stripRolePrefix(String role) {
        String trimmed = role.trim();
        return trimmed.toUpperCase().startsWith("ROLE_") ? trimmed.substring(5) : trimmed;
    }
}
