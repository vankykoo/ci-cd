package com.example.shorturl.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建短链接请求DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateShortUrlRequest {
    
    /**
     * 原始长链接URL
     * 必填,且必须符合URL格式
     */
    @NotBlank(message = "URL不能为空")
    @Pattern(
        regexp = "^(https?://)?([\\da-zA-Z.-]+)\\.([a-zA-Z.]{2,})([/\\w.~:?#\\[\\]@!$&'()*+,;=%\\-]*)*/?$",
        message = "URL格式不正确"
    )
    private String originalUrl;
}