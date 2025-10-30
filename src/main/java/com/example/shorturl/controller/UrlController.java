package com.example.shorturl.controller;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;
import com.example.shorturl.service.UrlService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

/**
 * URL短链接控制器
 * 提供REST API接口
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class UrlController {
    
    private final UrlService urlService;
    
    /**
     * 创建短链接
     * 
     * POST /api/v1/urls
     * 
     * @param request 包含原始URL的请求体
     * @return 包含短链接的响应
     */
    @PostMapping("/api/v1/urls")
    public ResponseEntity<CreateShortUrlResponse> createShortUrl(
            @Valid @RequestBody CreateShortUrlRequest request) {
        
        log.info("收到创建短链接请求: {}", request.getOriginalUrl());
        
        CreateShortUrlResponse response = urlService.createShortUrl(request);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 短链接重定向
     * 
     * GET /{shortCode}
     * 
     * @param shortCode 短链接标识符
     * @return 302重定向响应
     */
    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode) {
        log.info("短链接访问: {}", shortCode);
        
        String originalUrl = urlService.getOriginalUrl(shortCode);
        
        return ResponseEntity.status(HttpStatus.FOUND)
            .location(URI.create(originalUrl))
            .build();
    }
}