package com.example.shorturl.service;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;
import com.example.shorturl.entity.UrlMapping;
import com.example.shorturl.exception.UrlNotFoundException;
import com.example.shorturl.repository.UrlRepository;
import com.example.shorturl.service.impl.UrlServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * UrlService单元测试
 */
@ExtendWith(MockitoExtension.class)
class UrlServiceTest {
    
    @Mock
    private UrlRepository urlRepository;
    
    @InjectMocks
    private UrlServiceImpl urlService;
    
    @BeforeEach
    void setUp() {
        // 通过反射设置@Value注入的字段
        ReflectionTestUtils.setField(urlService, "baseUrl", "http://localhost:8080");
        // 设置self为自己,用于模拟事务代理
        ReflectionTestUtils.setField(urlService, "self", urlService);
    }
    
    @Test
    void testCreateShortUrl_Success() {
        // Arrange
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        request.setOriginalUrl("https://www.example.com");
        
        UrlMapping newMapping = UrlMapping.builder()
            .originalUrl("https://www.example.com")
            .shortCode("")
            .build();
        
        UrlMapping savedMappingWithId = UrlMapping.builder()
            .id(1L)
            .originalUrl("https://www.example.com")
            .shortCode("") // Initially empty
            .build();

        UrlMapping finalMapping = UrlMapping.builder()
            .id(1L)
            .originalUrl("https://www.example.com")
            .shortCode("000001")
            .build();
        
        when(urlRepository.findByOriginalUrl(anyString())).thenReturn(Optional.empty());
        when(urlRepository.save(any(UrlMapping.class)))
            .thenReturn(savedMappingWithId) // First save returns with ID
            .thenReturn(finalMapping); // Second save returns with shortCode
        
        // Act
        CreateShortUrlResponse response = urlService.createShortUrl(request);
        
        // Assert
        assertNotNull(response);
        assertEquals("http://localhost:8080/000001", response.getShortUrl());
        assertEquals("https://www.example.com", response.getOriginalUrl());
        
        verify(urlRepository, times(1)).findByOriginalUrl(anyString());
        verify(urlRepository, times(2)).save(any(UrlMapping.class));
    }
    
    @Test
    void testCreateShortUrl_DuplicateUrl() {
        // Arrange
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        request.setOriginalUrl("https://www.example.com");
        
        UrlMapping existingMapping = UrlMapping.builder()
            .id(1L)
            .originalUrl("https://www.example.com")
            .shortCode("000001")
            .build();
        
        when(urlRepository.findByOriginalUrl(anyString())).thenReturn(Optional.of(existingMapping));
        
        // Act
        CreateShortUrlResponse response = urlService.createShortUrl(request);
        
        // Assert
        assertNotNull(response);
        assertEquals("http://localhost:8080/000001", response.getShortUrl());
        
        verify(urlRepository, times(1)).findByOriginalUrl(anyString());
        verify(urlRepository, never()).save(any(UrlMapping.class));
    }
    
    @Test
    void testGetOriginalUrl_Success() {
        // Arrange
        UrlMapping mapping = UrlMapping.builder()
            .id(1L)
            .originalUrl("https://www.example.com")
            .shortCode("000001")
            .build();
        
        when(urlRepository.findByShortCode("000001")).thenReturn(Optional.of(mapping));
        
        // Act
        String originalUrl = urlService.getOriginalUrl("000001");
        
        // Assert
        assertEquals("https://www.example.com", originalUrl);
    }
    
    @Test
    void testGetOriginalUrl_NotFound() {
        // Arrange
        when(urlRepository.findByShortCode("invalid")).thenReturn(Optional.empty());
        
        // Act & Assert
        assertThrows(UrlNotFoundException.class, () -> {
            urlService.getOriginalUrl("invalid");
        });
    }
    
    @Test
    void testNormalizeUrl() {
        // 使用反射调用私有方法进行测试
        String url1 = "example.com";
        String url2 = "http://example.com";
        String url3 = "https://example.com";
        
        String normalized1 = assertDoesNotThrow(() ->
            (String) ReflectionTestUtils.invokeMethod(urlService, "normalizeUrl", url1));
        String normalized2 = assertDoesNotThrow(() ->
            (String) ReflectionTestUtils.invokeMethod(urlService, "normalizeUrl", url2));
        String normalized3 = assertDoesNotThrow(() ->
            (String) ReflectionTestUtils.invokeMethod(urlService, "normalizeUrl", url3));
            
        assertEquals("https://example.com", normalized1);
        assertEquals("http://example.com", normalized2);
        assertEquals("https://example.com", normalized3);
    }
}