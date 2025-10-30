package com.example.shorturl.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建短链接响应DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateShortUrlResponse {
    
    /**
     * 完整的短链接URL
     * 例如: http://localhost:8080/000001
     */
    private String shortUrl;
    
    /**
     * 原始长链接URL
     */
    private String originalUrl;
}