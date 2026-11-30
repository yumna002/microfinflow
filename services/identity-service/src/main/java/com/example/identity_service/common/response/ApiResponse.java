package com.example.identity_service.common.response;



public record ApiResponse<T>(int statusCode, String message, T data) {
    public static <T> ApiResponse<T> success(int statusCode, String message, T data) {
        return new ApiResponse<>(
            statusCode,
            message,
            data
        );
    }
}
