package com.taptales.config;

import com.taptales.util.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * 全局异常兜底：项目此前无任何异常处理器，Controller 抛异常时 Spring 会返回默认的
 * whitelabel 错误页（HTML）。前端 wx.uploadFile/wx.request 拿到 HTML 后 JSON.parse
 * 失败，表现为 "JSON Parse error: Unrecognized token '<'"，用户无法理解。
 * 这里统一捕获并返回 JSON，保证前端永远能解析出 code/msg。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result handleMaxUploadSize(MaxUploadSizeExceededException e) {
        log.warn("[global] 上传文件过大 | msg={}", e.getMessage());
        return Result.fail(413, "上传文件过大，最大支持 10MB");
    }

    @ExceptionHandler(Exception.class)
    public Result handleException(Exception e) {
        log.error("[global] 未处理异常", e);
        return Result.fail(500, "服务器异常，请稍后重试");
    }
}
