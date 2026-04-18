package com.campusbadminton.booking.security;

public final class AuthContext {

    private static final ThreadLocal<AuthUser> USER_HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(AuthUser authUser) {
        USER_HOLDER.set(authUser);
    }

    public static AuthUser getRequiredUser() {
        AuthUser authUser = USER_HOLDER.get();
        if (authUser == null) {
            throw new IllegalStateException("当前请求未认证");
        }
        return authUser;
    }

    public static void clear() {
        USER_HOLDER.remove();
    }
}
