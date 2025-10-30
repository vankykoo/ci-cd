package com.example.shorturl;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;
import com.example.shorturl.repository.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 端到端集成测试
 * 使用@SpringBootTest加载完整应用上下文
 * 使用H2内存数据库
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test") // 使用测试配置文件(如果需要)
class ShortUrlServiceIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private UrlRepository urlRepository;

    @BeforeEach
    void setUp() {
        // 每次测试前清空数据库,确保测试独立性
        urlRepository.deleteAll();
    }

    @Test
    void testEndToEndFlow_CreateAndRedirect() {
        // 1. 创建短链接
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        ReflectionTestUtils.setField(request, "originalUrl", "https://www.very-long-and-complex-url.com/test-page?param1=value1&param2=value2");

        ResponseEntity<CreateShortUrlResponse> createResponse = restTemplate.postForEntity(
            "/api/v1/urls",
            request,
            CreateShortUrlResponse.class
        );

        assertEquals(HttpStatus.OK, createResponse.getStatusCode());
        CreateShortUrlResponse responseBody = createResponse.getBody();
        assertNotNull(responseBody);
        String shortUrl = (String) ReflectionTestUtils.getField(responseBody, "shortUrl");
        assertNotNull(shortUrl);
        // The port is random, so we check for the prefix only
        assertTrue(shortUrl.startsWith("http://localhost"));

        // 2. 提取shortCode
        String shortCode = shortUrl.substring(shortUrl.lastIndexOf('/') + 1);
        assertEquals(6, shortCode.length());

        // 3. 访问短链接并验证重定向
        ResponseEntity<String> redirectResponse = restTemplate.getForEntity(
            "/" + shortCode,
            String.class
        );

        // TestRestTemplate会自动处理重定向,所以我们期望得到最终页面的内容
        // 但在这里,我们检查重定向的中间状态
        // 注意: TestRestTemplate默认不跟随重定向,所以我们可以检查302状态码
        // 如果需要跟随重定向,需要配置RestTemplate
        // 这里我们直接获取原始的ResponseEntity来检查
        assertEquals(HttpStatus.FOUND, redirectResponse.getStatusCode());
        assertNotNull(redirectResponse.getHeaders().getLocation());
        assertEquals(
            "https://www.very-long-and-complex-url.com/test-page?param1=value1&param2=value2",
            redirectResponse.getHeaders().getLocation().toString()
        );

        // 4. 验证数据库
        assertEquals(1, urlRepository.count());
        assertTrue(urlRepository.findByShortCode(shortCode).isPresent());
    }

    @Test
    void testDuplicateUrl_ReturnsSameShortUrl() {
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        ReflectionTestUtils.setField(request, "originalUrl", "https://duplicate-test.com");

        // 第一次请求
        ResponseEntity<CreateShortUrlResponse> response1 = restTemplate.postForEntity(
            "/api/v1/urls", request, CreateShortUrlResponse.class);
        
        // 第二次请求
        ResponseEntity<CreateShortUrlResponse> response2 = restTemplate.postForEntity(
            "/api/v1/urls", request, CreateShortUrlResponse.class);

        assertEquals(HttpStatus.OK, response1.getStatusCode());
        assertEquals(HttpStatus.OK, response2.getStatusCode());
        
        CreateShortUrlResponse body1 = response1.getBody();
        CreateShortUrlResponse body2 = response2.getBody();
        assertNotNull(body1);
        assertNotNull(body2);
        
        // 验证两次返回的短链接相同
        assertEquals(ReflectionTestUtils.getField(body1, "shortUrl"), ReflectionTestUtils.getField(body2, "shortUrl"));

        // 验证数据库中只有一条记录
        assertEquals(1, urlRepository.count());
    }

    @Test
    void testInvalidUrl_ReturnsBadRequest() {
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        // In integration tests, validation is handled by Spring, so we just need to provide an invalid URL
        ReflectionTestUtils.setField(request, "originalUrl", "not-a-valid-url");

        ResponseEntity<Object> response = restTemplate.postForEntity(
            "/api/v1/urls", request, Object.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void testNonExistentShortUrl_ReturnsNotFound() {
        ResponseEntity<Object> response = restTemplate.getForEntity(
            "/invalid", Object.class);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void testConcurrentCreate_ShouldReturnSameShortUrl() throws InterruptedException {
        final int concurrentRequests = 10;
        final String originalUrl = "https://concurrent-test.com";
        
        ExecutorService executorService = Executors.newFixedThreadPool(concurrentRequests);
        CountDownLatch latch = new CountDownLatch(concurrentRequests);
        List<String> shortUrls = Collections.synchronizedList(new ArrayList<>());

        CreateShortUrlRequest request = new CreateShortUrlRequest();
        ReflectionTestUtils.setField(request, "originalUrl", originalUrl);

        for (int i = 0; i < concurrentRequests; i++) {
            executorService.submit(() -> {
                try {
                    ResponseEntity<CreateShortUrlResponse> response = restTemplate.postForEntity(
                        "/api/v1/urls", request, CreateShortUrlResponse.class);
                    
                    if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                        shortUrls.add((String) ReflectionTestUtils.getField(response.getBody(), "shortUrl"));
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(); // 等待所有线程完成
        executorService.shutdown();

        // 1. 验证所有返回的短链接都相同
        assertEquals(concurrentRequests, shortUrls.size(), "所有请求都应成功返回");
        long distinctUrls = shortUrls.stream().distinct().count();
        assertEquals(1, distinctUrls, "所有并发请求应返回同一个短链接");

        // 2. 验证数据库中只有一条记录
        assertEquals(1, urlRepository.count(), "数据库中只应有一条记录");
    }
}