package com.campus.trade.common;

public record ApiResponse<T>(boolean success, T data, String error, String message) {
    public static <T> ApiResponse<T> ok(T data) { return new ApiResponse<>(true, data, null, null); }
    public static ApiResponse<Void> failure(String error, String message) { return new ApiResponse<>(false, null, error, message); }
}
