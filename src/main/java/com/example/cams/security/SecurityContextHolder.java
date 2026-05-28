package com.example.cams.security;

import com.example.cams.exception.ForbiddenException;

public final class SecurityContextHolder {

    private static final ThreadLocal<UserContext> CONTEXT = new ThreadLocal<>();

    private SecurityContextHolder() {
    }

    public static void set(UserContext ctx) {
        CONTEXT.set(ctx);
    }

    public static UserContext get() {
        UserContext ctx = CONTEXT.get();
        if (ctx == null) {
            throw new ForbiddenException("No authenticated user context on this request");
        }
        return ctx;
    }

    public static void clear() {
        CONTEXT.remove();
    }

    public static void requireRole(String role) {
        UserContext ctx = get();
        if (!ctx.hasRole(role)) {
            throw new ForbiddenException("Required role: " + role + ", caller role: " + ctx.role());
        }
    }
}
