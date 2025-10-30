package com.example.shorturl.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * URL映射实体类
 * 存储原始URL和对应的短链接标识符的映射关系
 */
@Entity
@Table(name = "url_mapping", indexes = {
    @Index(name = "idx_original_url", columnList = "originalUrl", unique = true),
    @Index(name = "idx_short_code", columnList = "shortCode", unique = true)
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UrlMapping {
    
    /**
     * 自增主键ID,用于生成短链接标识符
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    /**
     * 原始长链接URL
     * 设置为UNIQUE确保相同URL不会重复创建短链接
     */
    @Column(nullable = false, length = 2048, unique = true)
    private String originalUrl;
    
    /**
     * 短链接标识符(Base62编码)
     * 例如: 000001, 0000ab 等
     */
    @Column(nullable = false, length = 10, unique = true)
    private String shortCode;
    
    /**
     * 创建时间,自动设置
     */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    /**
     * 更新时间,自动更新
     */
    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}