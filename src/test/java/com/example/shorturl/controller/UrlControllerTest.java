package com.example.shorturl.controller;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;
import com.example.shorturl.exception.UrlNotFoundException;
import com.example.shorturl.service.UrlService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * UrlController集成测试
 * 使用MockMvc模拟HTTP请求
 */
@WebMvcTest(UrlController.class)
class UrlControllerTest {
    
    @Autowired
    private MockMvc mockMvc;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    @MockBean
    private UrlService urlService;
    
    @Test
    void testCreateShortUrl_Success() throws Exception {
        // Arrange
        // Arrange
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        ReflectionTestUtils.setField(request, "originalUrl", "https://www.example.com");

        CreateShortUrlResponse response = new CreateShortUrlResponse();
        ReflectionTestUtils.setField(response, "shortUrl", "http://localhost:8080/000001");
        ReflectionTestUtils.setField(response, "originalUrl", "https://www.example.com");
        
        when(urlService.createShortUrl(any())).thenReturn(response);
        
        // Act & Assert
        mockMvc.perform(post("/api/v1/urls")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shortUrl").value("http://localhost:8080/000001"))
            .andExpect(jsonPath("$.originalUrl").value("https://www.example.com"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "invalid-url", "ftp://example.com"})
    void testCreateShortUrl_WithInvalidUrl_ShouldReturnBadRequest(String invalidUrl) throws Exception {
        // Arrange
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        ReflectionTestUtils.setField(request, "originalUrl", invalidUrl);

        // Act & Assert
        mockMvc.perform(post("/api/v1/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
    
    @Test
    void testRedirect_Success() throws Exception {
        // Arrange
        when(urlService.getOriginalUrl("000001")).thenReturn("https://www.example.com");
        
        // Act & Assert
        mockMvc.perform(get("/000001"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://www.example.com"));
    }
    
    @Test
    void testRedirect_NotFound() throws Exception {
        // Arrange
        when(urlService.getOriginalUrl("invalid"))
            .thenThrow(new UrlNotFoundException("短链接不存在"));
        
        // Act & Assert
        mockMvc.perform(get("/invalid"))
            .andExpect(status().isNotFound());
    }
}