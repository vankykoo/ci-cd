package com.example.shorturl.repository;

import com.example.shorturl.entity.UrlMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * URL映射数据访问接口
 * Spring Data JPA会自动实现基本的CRUD操作和自定义查询方法
 */
@Repository
public interface UrlRepository extends JpaRepository<UrlMapping, Long> {
    
    /**
     * 根据原始URL查找映射关系
     * 用于检查URL是否已存在,实现去重功能
     * 
     * @param originalUrl 原始长链接URL
     * @return 包含映射关系的Optional对象,如果不存在则为empty
     */
    Optional<UrlMapping> findByOriginalUrl(String originalUrl);
    
    /**
     * 根据短链接标识符查找映射关系
     * 用于短链接重定向时查询原始URL
     * 
     * @param shortCode 短链接标识符
     * @return 包含映射关系的Optional对象,如果不存在则为empty
     */
    Optional<UrlMapping> findByShortCode(String shortCode);
    
    /**
     * 检查短链接标识符是否已存在
     * 可用于验证生成的短码是否重复(理论上不会重复)
     * 
     * @param shortCode 短链接标识符
     * @return true表示已存在,false表示不存在
     */
    boolean existsByShortCode(String shortCode);
}