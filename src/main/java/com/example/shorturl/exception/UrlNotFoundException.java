package com.example.shorturl.exception;

/**
 * URL未找到异常
 * 当查询的短链接不存在时抛出
 */
public class UrlNotFoundException extends RuntimeException {
    
    public UrlNotFoundException(String message) {
        super(message);
    }
}