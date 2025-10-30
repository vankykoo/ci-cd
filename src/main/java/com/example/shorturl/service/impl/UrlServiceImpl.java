package com.example.shorturl.service.impl;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;
import com.example.shorturl.entity.UrlMapping;
import com.example.shorturl.exception.UrlNotFoundException;
import com.example.shorturl.repository.UrlRepository;
import com.example.shorturl.service.UrlService;
import com.example.shorturl.util.Base62Encoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * URL短链接服务实现类
 * 实现短链接的创建和查询功能
 */
@Service
@Slf4j
public class UrlServiceImpl implements UrlService {
    
    private final UrlRepository urlRepository;
    private final UrlServiceImpl self;
    
    @Value("${app.base-url}")
    private String baseUrl;
    
    public UrlServiceImpl(UrlRepository urlRepository, @Lazy UrlServiceImpl self) {
        this.urlRepository = urlRepository;
        this.self = self;
    }
    
    /**
     * 创建短链接
     * 流程:
     * 1. 标准化URL(添加协议前缀)
     * 2. 检查URL是否已存在
     * 3. 如果存在,返回已有短链接
     * 4. 如果不存在,创建新的短链接映射
     */
    @Override
    public CreateShortUrlResponse createShortUrl(CreateShortUrlRequest request) {
        String originalUrl = normalizeUrl(request.getOriginalUrl());
        
        try {
            return self.createShortUrlInternal(originalUrl);
        } catch (DataIntegrityViolationException e) {
            // 并发情况下,其他线程已经创建了记录
            // 在新事务中重新查询
            log.warn("Data integrity violation for {}, querying in new transaction...", originalUrl);
            return self.findExistingUrl(originalUrl);
        }
    }
    
    /**
     * 内部方法:在事务中创建短链接
     */
    @Transactional
    public CreateShortUrlResponse createShortUrlInternal(String originalUrl) {
        // 检查URL是否已存在
        return urlRepository.findByOriginalUrl(originalUrl)
            .map(this::buildResponse)
            .orElseGet(() -> createNewShortUrl(originalUrl));
    }
    
    /**
     * 在新事务中查询已存在的URL
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public CreateShortUrlResponse findExistingUrl(String originalUrl) {
        return urlRepository.findByOriginalUrl(originalUrl)
            .map(this::buildResponse)
            .orElseThrow(() -> new RuntimeException(
                "Failed to find URL after concurrent creation: " + originalUrl
            ));
    }
    
    /**
     * 根据短码获取原始URL
     */
    @Override
    @Transactional(readOnly = true)
    public String getOriginalUrl(String shortCode) {
        return urlRepository.findByShortCode(shortCode)
            .map(UrlMapping::getOriginalUrl)
            .orElseThrow(() -> new UrlNotFoundException("短链接不存在: " + shortCode));
    }
    
    /**
     * 创建新的短链接映射
     * 
     * 实现步骤:
     * 1. 创建UrlMapping对象(shortCode临时为空)
     * 2. 保存到数据库获取自增ID
     * 3. 使用ID生成Base62短码
     * 4. 更新shortCode字段
     * 5. 再次保存
     * 
     * @param originalUrl 标准化后的原始URL
     * @return 创建成功的响应对象
     */
    private CreateShortUrlResponse createNewShortUrl(String originalUrl) {
        // 第一步: 保存URL映射,获取自增ID
        UrlMapping urlMapping = UrlMapping.builder()
            .originalUrl(originalUrl)
            .shortCode("") // 临时占位
            .build();
        
        UrlMapping saved = urlRepository.save(urlMapping);
        
        // 第二步: 基于ID生成短码
        String shortCode = Base62Encoder.encode(saved.getId());
        
        // 第三步: 更新短码
        saved.setShortCode(shortCode);
        UrlMapping updated = urlRepository.save(saved);
        
        log.info("创建短链接成功: {} -> {}", shortCode, originalUrl);
        
        return buildResponse(updated);
    }
    
    /**
     * 构建响应对象
     * 
     * @param urlMapping URL映射实体
     * @return 响应DTO对象
     */
    private CreateShortUrlResponse buildResponse(UrlMapping urlMapping) {
        return CreateShortUrlResponse.builder()
            .shortUrl(baseUrl + "/" + urlMapping.getShortCode())
            .originalUrl(urlMapping.getOriginalUrl())
            .build();
    }
    
    /**
     * 标准化URL
     * 确保URL包含http或https协议前缀
     *
     * @param url 原始URL
     * @return 标准化后的URL
     */
    private String normalizeUrl(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return "https://" + url;
        }
        return url;
    }

}