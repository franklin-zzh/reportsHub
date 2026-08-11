package com.fmtsw.handler;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.SampleConfirmationResponse;
import com.fmtsw.exception.BusinessException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.transaction.TransactionException;

import java.util.stream.Collectors;

/**
 * 导入ClientAbortException
 */
import org.apache.catalina.connector.ClientAbortException;

/**
 * 全局异常处理器
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理请求参数验证异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<SampleConfirmationResponse> handleValidationException(MethodArgumentNotValidException e) {
        String errorMessage = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));

        logger.warn("请求参数验证失败: {}", errorMessage);

        SampleConfirmationResponse response = SampleConfirmationResponse.error("参数验证失败: " + errorMessage);
        return ResponseEntity.ok(response);
    }

    /**
     * 处理绑定异常
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<SampleConfirmationResponse> handleBindException(BindException e) {
        String errorMessage = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));

        logger.warn("请求参数绑定失败: {}", errorMessage);

        SampleConfirmationResponse response = SampleConfirmationResponse.error("参数绑定失败: " + errorMessage);
        return ResponseEntity.ok(response);
    }

    /**
     * 处理缺少请求参数异常
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<SampleConfirmationResponse> handleMissingServletRequestParameter(MissingServletRequestParameterException e) {
        logger.warn("缺少必需的请求参数: {}", e.getParameterName());

        SampleConfirmationResponse response = SampleConfirmationResponse.error("参数校验失败");
        return ResponseEntity.ok(response);
    }

    /**
     * 处理请求体缺失或格式错误异常
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<SampleConfirmationResponse> handleHttpMessageNotReadable(HttpMessageNotReadableException e) {
        logger.error("请求体解析异常", e);

        String message = e.getMessage();
        String errorMsg;

        if (message != null && message.contains("Required request body is missing")) {
            errorMsg = "请求体不能为空。请确保：1.设置Content-Type为application/json 2.发送有效的JSON数据";
        } else if (message != null && message.contains("JSON parse error")) {
            errorMsg = "JSON格式错误，请检查请求数据格式";
        } else {
            errorMsg = "请求数据格式错误，请检查Content-Type和JSON格式";
        }
        SampleConfirmationResponse response = SampleConfirmationResponse.error(errorMsg);
        return ResponseEntity.ok(response);
    }

    /**
     * 处理HTTP消息转换异常
     */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotWritableException.class)
    public ResponseEntity<SampleConfirmationResponse> handleHttpMessageNotWritable(org.springframework.http.converter.HttpMessageNotWritableException e) {
        logger.error("HTTP消息转换异常", e);

        String errorMessage = "响应格式转换错误";
        String exceptionMsg = e.getMessage();
        // 特别处理application/javascript转换问题
        if (exceptionMsg != null && exceptionMsg.contains("application/javascript")) {
            errorMessage = "不支持application/javascript响应格式，请使用application/json";
        } else if (exceptionMsg != null && exceptionMsg.contains("LinkedHashMap")) {
            errorMessage = "响应数据序列化失败，请检查响应格式配置";
        }

        SampleConfirmationResponse response = SampleConfirmationResponse.error(errorMessage);
        return ResponseEntity.ok()
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理认证异常（密码错误等）
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiResponse<?>> handleBadCredentialsException(BadCredentialsException e) {
        logger.warn("密码错误: {}", e.getMessage());
        
        ApiResponse<?> response = ApiResponse.error("用户名或密码错误！");
        return ResponseEntity.ok()
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理其他认证异常
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<?>> handleAuthenticationException(AuthenticationException e) {
        logger.warn("认证失败: {}", e.getMessage());
        
        String message = "认证失败";
        if (e.getMessage() != null && e.getMessage().contains("用户名")) {
            message = "用户名或密码错误！";
        }
        
        ApiResponse<?> response = ApiResponse.error(message);
        return ResponseEntity.ok()
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理客户端连接断开异常
     * ClientAbortException通常发生在客户端在服务器响应前断开连接时
     * 这通常不是应用层面的错误，而是网络连接问题
     */
    @ExceptionHandler(ClientAbortException.class)
    public void handleClientAbortException(ClientAbortException e) {
        // 记录为debug级别，因为这通常是正常的网络行为（客户端断开连接）
        logger.debug("客户端连接断开: {}", e.getMessage());
        // 不返回响应，因为连接已经断开
    }

    /**
     * 处理IO异常（包括网络连接问题）
     * 这些异常通常发生在网络层，不需要返回错误响应
     */
    @ExceptionHandler(java.io.IOException.class)
    public void handleIOException(java.io.IOException e) {
        // 检查是否是Broken pipe或连接重置相关的IO异常
        String message = e.getMessage();
        if (message != null && (message.contains("Broken pipe") || message.contains("Connection reset"))) {
            logger.debug("网络连接异常: {}", message);
        } else {
            logger.warn("IO异常: {}", e.getMessage(), e);
        }
        // 对于网络IO异常，不返回响应
    }

    /**
     * 处理数据访问异常
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<SampleConfirmationResponse> handleDataAccessException(DataAccessException e) {
        logger.error("数据库访问异常", e);

        String errorMessage = "数据库操作失败，请稍后重试";
        if (e instanceof DuplicateKeyException) {
            errorMessage = "数据已存在，请勿重复操作";
        } else if (e instanceof DataIntegrityViolationException) {
            errorMessage = "数据完整性约束违反，请检查输入数据";
        } else if (e instanceof EmptyResultDataAccessException) {
            errorMessage = "未找到相关数据";
        }

        SampleConfirmationResponse response = SampleConfirmationResponse.error(errorMessage);
        return ResponseEntity.ok()
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }


    /**
     * 处理事务异常
     */
    @ExceptionHandler(TransactionException.class)
    public ResponseEntity<SampleConfirmationResponse> handleTransactionException(TransactionException e) {
        logger.error("事务处理异常", e);

        SampleConfirmationResponse response = SampleConfirmationResponse.error("操作失败，请重试");
        return ResponseEntity.ok()
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理权限拒绝异常
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<?>> handleAccessDeniedException(AccessDeniedException e) {
        logger.warn("权限拒绝: {}", e.getMessage());

        ApiResponse<?> response = ApiResponse.error("权限不足，无法执行此操作");
        return ResponseEntity.status(403)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理用户未找到异常
     */
    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ApiResponse<?>> handleUsernameNotFoundException(UsernameNotFoundException e) {
        logger.warn("用户未找到: {}", e.getMessage());

        ApiResponse<?> response = ApiResponse.error("用户不存在");
        return ResponseEntity.status(404)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理请求方法不支持异常
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<SampleConfirmationResponse> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e) {
        logger.warn("不支持的请求方法: {}，支持的方法: {}", e.getMethod(), e.getSupportedMethods());

        String supportedMethods = e.getSupportedMethods() != null ? String.join(", ", e.getSupportedMethods()) : "未知";
        SampleConfirmationResponse response = SampleConfirmationResponse.error(
                String.format("请求方法不支持，支持的方法: %s", supportedMethods));
        return ResponseEntity.status(405)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理媒体类型不支持异常
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<SampleConfirmationResponse> handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException e) {
        logger.warn("不支持的媒体类型: {}，支持的类型: {}", e.getContentType(), e.getSupportedMediaTypes());

        SampleConfirmationResponse response = SampleConfirmationResponse.error("不支持的请求内容类型");
        return ResponseEntity.status(415)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理路径变量缺失异常
     */
    @ExceptionHandler(MissingPathVariableException.class)
    public ResponseEntity<SampleConfirmationResponse> handleMissingPathVariableException(MissingPathVariableException e) {
        logger.warn("缺少路径变量: {}", e.getVariableName());

        SampleConfirmationResponse response = SampleConfirmationResponse.error("请求路径参数缺失");
        return ResponseEntity.status(400)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理文件上传大小超限异常
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<SampleConfirmationResponse> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e) {
        logger.warn("文件上传大小超限: {}", e.getMessage());

        SampleConfirmationResponse response = SampleConfirmationResponse.error("上传文件大小超过限制");
        return ResponseEntity.status(413)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }


    /**
     * 处理没有处理器异常（404）
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<SampleConfirmationResponse> handleNoHandlerFoundException(NoHandlerFoundException e) {
        logger.warn("没有找到处理器: {} {}", e.getHttpMethod(), e.getRequestURL());

        SampleConfirmationResponse response = SampleConfirmationResponse.error("请求的接口不存在");
        return ResponseEntity.status(404)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理验证约束违反异常
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<SampleConfirmationResponse> handleConstraintViolationException(ConstraintViolationException e) {
        logger.warn("验证约束违反: {}", e.getMessage());

        SampleConfirmationResponse response = SampleConfirmationResponse.error("输入数据不符合要求");
        return ResponseEntity.status(400)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理空指针异常
     */
    @ExceptionHandler(NullPointerException.class)
    public ResponseEntity<SampleConfirmationResponse> handleNullPointerException(NullPointerException e) {
        logger.error("空指针异常", e);

        SampleConfirmationResponse response = SampleConfirmationResponse.error("系统内部错误，请联系管理员");
        return ResponseEntity.status(500)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理非法参数异常
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<SampleConfirmationResponse> handleIllegalArgumentException(IllegalArgumentException e) {
        logger.warn("非法参数异常: {}", e.getMessage());

        SampleConfirmationResponse response = SampleConfirmationResponse.error("参数错误：" + e.getMessage());
        return ResponseEntity.status(400)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理不支持操作异常
     */
    @ExceptionHandler(UnsupportedOperationException.class)
    public ResponseEntity<SampleConfirmationResponse> handleUnsupportedOperationException(UnsupportedOperationException e) {
        logger.warn("不支持的操作: {}", e.getMessage());

        SampleConfirmationResponse response = SampleConfirmationResponse.error("不支持的操作");
        return ResponseEntity.status(400)
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理业务逻辑异常
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<?>> handleBusinessException(BusinessException e) {
        logger.warn("业务逻辑异常: {} (错误码: {})", e.getMessage(), e.getErrorCode());

        ApiResponse<?> response = ApiResponse.error(e.getMessage());
        return ResponseEntity.status(e.getHttpStatus())
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }

    /**
     * 处理其他异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<SampleConfirmationResponse> handleException(Exception e) {
        logger.error("系统异常", e);

        SampleConfirmationResponse response = SampleConfirmationResponse.error("系统内部错误，请联系管理员！");
        return ResponseEntity.ok()
                .header("Content-Type", "application/json;charset=UTF-8")
                .body(response);
    }
}
