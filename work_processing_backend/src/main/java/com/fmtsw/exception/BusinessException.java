package com.fmtsw.exception;

/**
 * 业务逻辑异常
 * 用于处理业务逻辑相关的异常情况
 */
public class BusinessException extends RuntimeException {

    private final String errorCode;
    private final int httpStatus;

    public BusinessException(String message) {
        super(message);
        this.errorCode = "BUSINESS_ERROR";
        this.httpStatus = 400;
    }

    public BusinessException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = 400;
    }

    public BusinessException(String message, String errorCode, int httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "BUSINESS_ERROR";
        this.httpStatus = 400;
    }

    public BusinessException(String message, String errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.httpStatus = 400;
    }

    public BusinessException(String message, String errorCode, int httpStatus, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    // 静态工厂方法，方便使用
    public static BusinessException of(String message) {
        return new BusinessException(message);
    }

    public static BusinessException of(String message, String errorCode) {
        return new BusinessException(message, errorCode);
    }

    public static BusinessException of(String message, String errorCode, int httpStatus) {
        return new BusinessException(message, errorCode, httpStatus);
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(message, "NOT_FOUND", 404);
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException(message, "FORBIDDEN", 403);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(message, "CONFLICT", 409);
    }

    public static BusinessException validationError(String message) {
        return new BusinessException(message, "VALIDATION_ERROR", 400);
    }
}
