package com.ehs.platform.common;

public class TenantContext {
    private static final ThreadLocal<Context> LOCAL = new ThreadLocal<>();

    @lombok.Data
    public static class Context {
        private Long tenantId = 1L;
        private Long userId;
        private String userName;
        private String roleCode;
        private String displayName;
    }

    public static void set(Context ctx) { LOCAL.set(ctx); }
    public static Context get() {
        Context ctx = LOCAL.get();
        return ctx == null ? new Context() : ctx;
    }
    public static Long tenantId() { return get().getTenantId(); }
    public static void clear() { LOCAL.remove(); }
}
