package com.tplink.ac.controller;

import com.tplink.ac.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 将可预期业务异常转换成清晰的JSON。 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> business(Exception exception) { return ApiResponse.error(exception.getMessage()); }

    /**
     * 不存在的接口或静态资源应明确返回404，避免被误判为服务端内部错误。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiResponse<Void> notFound(NoResourceFoundException exception) { return ApiResponse.error("接口或资源不存在"); }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> unexpected(Exception exception) { return ApiResponse.error("服务器内部错误"); }
}
