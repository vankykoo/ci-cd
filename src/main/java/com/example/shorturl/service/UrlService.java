package com.example.shorturl.service;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;

/**
 * URL短链接服务接口
 * 定义核心业务逻辑方法
 */
public interface UrlService {
    
    /**
     * 创建短链接
     * 
     * @param request 包含原始URL的请求对象
     * @return 包含短链接和原始URL的响应对象
     */
    CreateShortUrlResponse createShortUrl(CreateShortUrlRequest request);
    
    /**
     * 根据短链接标识符获取原始URL
     * 
     * @param shortCode 短链接标识符
     * @return 原始长链接URL
     */
    String getOriginalUrl(String shortCode);
}