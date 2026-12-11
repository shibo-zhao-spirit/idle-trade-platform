package com.campus.trade.common;

public final class CurrentUser {
    private static final ThreadLocal<Long> ID = new ThreadLocal<>();
    private CurrentUser() {}
    public static Long id() { return ID.get(); }
    public static void set(Long id) { ID.set(id); }
    public static void clear() { ID.remove(); }
}
