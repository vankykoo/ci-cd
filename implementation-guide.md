
# 短链接服务实施指南

## 第一步: 项目初始化与配置

### 1.1 使用Spring Initializr创建项目

访问 https://start.spring.io/ 并配置:

- **Project**: Maven
- **Language**: Java
- **Spring Boot**: 3.4.3
- **Project Metadata**:
  - Group: com.example
  - Artifact: short-url-service
  - Name: short-url-service
  - Package name: com.example.shorturl
  - Packaging: Jar
  - Java: 17

- **Dependencies**:
  - Spring Web
  - Spring Data JPA
  - H2 Database
  - Lombok

点击"GENERATE"下载项目压缩包,解压到工作目录。

### 1.2 配置application.yml

在`src/main/resources/`目录下创建`application.yml`:

```yaml
spring:
  application:
    name: short-url-service
  
  datasource:
    url: jdbc:h2:mem:shorturl
    driver-class-name: org.h2.Driver
    username: sa
    password: 
  
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: true
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.H2Dialect
  
  h2:
    console:
      enabled: true
      path: /h2-console

server:
  port: 8080

app:
  base-url: http://localhost:8080
```

## 第二步: 实现数据模型层(Entity)

### 2.1 创建UrlMapping实体类

路径: `src/main/java/com/example/shorturl/entity/UrlMapping.java`

```java
package com.example.shorturl.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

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
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, length = 2048, unique = true)
    private String originalUrl;
    
    @Column(nullable = false, length = 10, unique = true)
    private String shortCode;
    
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
```

**关键点**:
- 使用`@Entity`标注为JPA实体
- `@Table`注解定义表名和索引
- 使用Lombok注解简化代码
- `@GenerationStrategy.IDENTITY`采用数据库自增ID
- 使用`@CreationTimestamp`和`@UpdateTimestamp`自动管理时间戳

## 第三步: 实现数据访问层(Repository)

### 3.1 创建UrlRepository接口

路径: `src/main/java/com/example/shorturl/repository/UrlRepository.java`

```java
package com.example.shorturl.repository;

import com.example.shorturl.entity.UrlMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UrlRepository extends JpaRepository<UrlMapping, Long> {
    
    /**
     * 根据原始URL查找映射
     */
    Optional<UrlMapping> findByOriginalUrl(String originalUrl);
    
    /**
     * 根据短码查找映射
     */
    Optional<UrlMapping> findByShortCode(String shortCode);
    
    /**
     * 检查短码是否存在
     */
    boolean existsByShortCode(String shortCode);
}
```

**关键点**:
- 继承`JpaRepository`获得基本CRUD功能
- Spring Data JPA会自动实现查询方法
- 返回`Optional`类型更优雅地处理空值

## 第四步: 实现工具类

### 4.1 创建Base62Encoder工具类

路径: `src/main/java/com/example/shorturl/util/Base62Encoder.java`

```java
package com.example.shorturl.util;

public class Base62Encoder {
    
    private static final String BASE62_CHARS = 
        "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int BASE = 62;
    private static final int MIN_LENGTH = 6;
    
    /**
     * 将长整型数字编码为Base62字符串
     * 
     * @param num 要编码的数字(通常是数据库自增ID)
     * @return Base62编码的字符串,最少6位
     */
    public static String encode(long num) {
        if (num == 0) {
            return "0".repeat(MIN_LENGTH);
        }
        
        StringBuilder encoded = new StringBuilder();
        
        while (num > 0) {
            int remainder = (int) (num % BASE);
            encoded.append(BASE62_CHARS.charAt(remainder));
            num = num / BASE;
        }
        
        // 补齐到最小长度
        while (encoded.length() < MIN_LENGTH) {
            encoded.append('0');
        }
        
        return encoded.reverse().toString();
    }
    
    /**
     * 将Base62字符串解码为长整型数字(预留功能)
     * 
     * @param str Base62编码的字符串
     * @return 解码后的数字
     */
    public static long decode(String str) {
        long decoded = 0;
        for (char c : str.toCharArray()) {
            decoded = decoded * BASE + BASE62_CHARS.indexOf(c);
        }
        return decoded;
    }
}
```

**实现逻辑**:
1. 将数字不断除以62取余数
2. 余数对应BASE62_CHARS中的字符
3. 反转字符串得到最终编码
4. 不足6位时前面补0

## 第五步: 实现DTO类

### 5.1 创建请求DTO

路径: `src/main/java/com/example/shorturl/dto/CreateShortUrlRequest.java`

```java
package com.example.shorturl.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class CreateShortUrlRequest {
    
    @NotBlank(message = "URL不能为空")
    @Pattern(
        regexp = "^(https?://)?([\\da-z.-]+)\\.([a-z.]{2,6})([/\\w .-]*)*/?$",
        message = "URL格式不正确"
    )
    private String originalUrl;
}
```

### 5.2 创建响应DTO

路径: `src/main/java/com/example/shorturl/dto/CreateShortUrlResponse.java`

```java
package com.example.shorturl.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateShortUrlResponse {
    
    private String shortUrl;
    private String originalUrl;
}
```

**关键点**:
- 使用`@NotBlank`验证必填项
- 使用`@Pattern`验证URL格式
- 请求和响应分离,符合单一职责原则

## 第六步: 实现业务逻辑层(Service)

### 6.1 创建Service接口

路径: `src/main/java/com/example/shorturl/service/UrlService.java`

```java
package com.example.shorturl.service;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;

public interface UrlService {
    
    /**
     * 创建短链接
     */
    CreateShortUrlResponse createShortUrl(CreateShortUrlRequest request);
    
    /**
     * 根据短码获取原始URL
     */
    String getOriginalUrl(String shortCode);
}
```

### 6.2 创建Service实现类

路径: `src/main/java/com/example/shorturl/service/impl/UrlServiceImpl.java`

```java
package com.example.shorturl.service.impl;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;
import com.example.shorturl.entity.UrlMapping;
import com.example.shorturl.exception.UrlNotFoundException;
import com.example.shorturl.repository.UrlRepository;
import com.example.shorturl.service.UrlService;
import com.example.shorturl.util.Base62Encoder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UrlServiceImpl implements UrlService {
    
    private final UrlRepository urlRepository;
    
    @Value("${app.base-url}")
    private String baseUrl;
    
    @Override
    @Transactional
    public CreateShortUrlResponse createShortUrl(CreateShortUrlRequest request) {
        String originalUrl = normalizeUrl(request.getOriginalUrl());
        
        // 检查URL是否已存在
        return urlRepository.findByOriginalUrl(originalUrl)
            .map(this::buildResponse)
            .orElseGet(() -> createNewShortUrl(originalUrl));
    }
    
    @Override
    @Transactional(readOnly = true)
    public String getOriginalUrl(String shortCode) {
        return urlRepository.findByShortCode(shortCode)
            .map(UrlMapping::getOriginalUrl)
            .orElseThrow(() -> new UrlNotFoundException("短链接不存在: " + shortCode));
    }
    
    /**
     * 创建新的短链接映射
     */
    private CreateShortUrlResponse createNewShortUrl(String originalUrl) {
        try {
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
            
        } catch (DataIntegrityViolationException e) {
            // 并发情况下可能已被其他线程创建,重新查询
            log.warn("并发创建短链接,重新查询: {}", originalUrl);
            return urlRepository.findByOriginalUrl(originalUrl)
                .map(this::buildResponse)
                .orElseThrow(() -> new RuntimeException("创建短链接失败"));
        }
    }
    
    /**
     * 构建响应对象
     */
    private CreateShortUrlResponse buildResponse(UrlMapping urlMapping) {
        return CreateShortUrlResponse.builder()
            .shortUrl(baseUrl + "/" + urlMapping.getShortCode())
            .originalUrl(urlMapping.getOriginalUrl())
            .build();
    }
    
    /**
     * 标准化URL(确保有http/https协议)
     */
    private String normalizeUrl(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return "https://" + url;
        }
        return url;
    }
}
```

**实现要点**:
1. **去重处理**: 先查询是否存在,避免重复创建
2. **两步保存**: 先保存获取ID,再更新短码(因为短码依赖ID)
3. **并发处理**: 捕获`DataIntegrityViolationException`并重新查询
4. **URL标准化**: 自动添加http/https协议前缀
5. **事务管理**: 使用`@Transactional`确保数据一致性

## 第七步: 实现异常处理

### 7.1 创建自定义异常

路径: `src/main/java/com/example/shorturl/exception/UrlNotFoundException.java`

```java
package com.example.shorturl.exception;

public class UrlNotFoundException extends RuntimeException {
    
    public UrlNotFoundException(String message) {
        super(message);
    }
}
```

### 7.2 创建全局异常处理器

路径: `src/main/java/com/example/shorturl/exception/GlobalExceptionHandler.java`

```java
package com.example.shorturl.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {
    
    /**
     * 处理短链接不存在异常
     */
    @ExceptionHandler(UrlNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleUrlNotFoundException(UrlNotFoundException ex) {
        log.error("短链接不存在: {}", ex.getMessage());
        
        Map<String, String> errorResponse = new HashMap<>();
        errorResponse.put("error", "Short URL not found");
        errorResponse.put("message", ex.getMessage());
        
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
    }
    
    /**
     * 处理参数校验异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationException(
            MethodArgumentNotValidException ex) {
        
        Map<String, String> errors = new HashMap<>();
        
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        
        log.error("参数校验失败: {}", errors);
        
        return ResponseEntity.badRequest().body(errors);
    }
    
    /**
     * 处理其他异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleGeneralException(Exception ex) {
        log.error("系统异常", ex);
        
        Map<String, String> errorResponse = new HashMap<>();
        errorResponse.put("error", "Internal server error");
        errorResponse.put("message", "服务器内部错误,请稍后重试");
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }
}
```

**关键点**:
- 使用`@RestControllerAdvice`统一处理异常
- 不同异常返回不同HTTP状态码
- 记录详细的错误日志便于排查问题

## 第八步: 实现控制器层(Controller)

### 8.1 创建UrlController

路径: `src/main/java/com/example/shorturl/controller/UrlController.java`

```java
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

@RestController
@RequiredArgsConstructor
@Slf4j
public class UrlController {
    
    private final UrlService urlService;
    
    /**
     * 创建短链接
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
```

**实现要点**:
1. **路径分离**: 创建接口使用`/api/v1/urls`,重定向使用根路径
2. **参数校验**: 使用`@Valid`触发DTO验证
3. **302重定向**: 使用`ResponseEntity.status(302).location()`实现
4. **日志记录**: 记录关键操作便于追踪

## 第九步: 编写单元测试

### 9.1 Service层测试

路径: `src/test/java/com/example/shorturl/service/UrlServiceTest.java`

```java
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

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {
    
    @Mock
    private UrlRepository urlRepository;
    
    @InjectMocks
    private UrlServiceImpl urlService;
    
    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(urlService, "baseUrl", "http://localhost:8080");
    }
    
    @Test
    void testCreateShortUrl_Success() {
        // Arrange
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        request.setOriginalUrl("https://www.example.com");
        
        UrlMapping savedMapping = UrlMapping.builder()
            .id(1L)
            .originalUrl("https://www.example.com")
            .shortCode("000001")
            .build();
        
        when(urlRepository.findByOriginalUrl(anyString())).thenReturn(Optional.empty());
        when(urlRepository.save(any(UrlMapping.class))).thenReturn(savedMapping);
        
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
}
```

### 9.2 Controller层测试

路径: `src/test/java/com/example/shorturl/controller/UrlControllerTest.java`

```java
package com.example.shorturl.controller;

import com.example.shorturl.dto.CreateShortUrlRequest;
import com.example.shorturl.dto.CreateShortUrlResponse;
import com.example.shorturl.exception.UrlNotFoundException;
import com.example.shorturl.service.UrlService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        request.setOriginalUrl("https://www.example.com");
        
        CreateShortUrlResponse response = CreateShortUrlResponse.builder()
            .shortUrl("http://localhost:8080/000001")
            .originalUrl("https://www.example.com")
            .build();
        
        when(urlService.createShortUrl(any())).thenReturn(response);
        
        // Act & Assert
        mockMvc.perform(post("/api/v1/urls")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shortUrl").value("http://localhost:8080/000001"))
            .andExpect(jsonPath("$.originalUrl").value("https://www.example.com"));
    }
    
    @Test
    void testCreateShortUrl_InvalidUrl() throws Exception {
        // Arrange
        CreateShortUrlRequest request = new CreateShortUrlRequest();
        request.setOriginalUrl("invalid-url");
        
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
```

### 9.3 Base62Encoder测试

路径: `src/test/java/com/example/shorturl/util/Base62EncoderTest.java`

```java
package com.example.shorturl.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Base62EncoderTest {
    
    @Test
    void testEncode_BasicCases() {
        assertEquals("000000", Base62Encoder.encode(0));
        assertEquals("000001", Base62Encoder.encode(1));
        assertEquals("00000a", Base62Encoder.encode(10));
        assertEquals("00000A", Base62Encoder.encode(36));
        assertEquals("00000z", Base62Encoder.encode(35));
        assertEquals("00000Z", Base62Encoder.encode(61));
        assertEquals("000010", Base62Encoder.encode(62));
    }
    
    @Test
    void testEncode_LargeNumbers() {
        String encoded = Base62Encoder.encode(1000000);
        assertEquals(6, encoded.length());
        
        encoded = Base62Encoder.encode(Long.MAX_VALUE);
        assertTrue(encoded.length() >= 6);
    }
    
    @Test
    void testEncodeDecode_Reversible() {
        long[] testNumbers = {0, 1, 62, 1000, 1000000, 999999999};
        
        for (long num : testNumbers) {
            String encoded = Base62Encoder.encode(num);
            long decoded = Base62Encoder.decode(encoded);
            assertEquals(num, decoded, "编码解码应该可逆: " + num);
        }
    }
}
```

## 第十步: 本地测试验证

### 10.1 启动应用

运行主类`ShortUrlServiceApplication.java`:

```java
package com.example.shorturl;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ShortUrlServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(ShortUrlServiceApplication.class, args);
    }
}
```

### 10.2 使用curl测试

#### 创建短链接

```bash
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://www.example.com/very/long/url"}'
```

预期响应:
```json
{
  "shortUrl": "http://localhost:8080/000001",
  "originalUrl": "https://www.example.com/very/long/url"
}
```

#### 测试重定向

```bash
curl -L http://localhost:8080/000001
```

应该重定向到原始URL。

#### 测试重复URL

```bash
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://www.example.com/very/long/url"}'
```

应该返回相同的短链接`000001`。

#### 测试不存在的短码

```bash
curl http://localhost:8080/invalid
```

应该返回404错误。

### 10.3 访问H2控制台

浏览器访问: http://localhost:8080/h2-console

- JDBC URL: `jdbc:h2:mem:shorturl`
- User Name: `sa`
- Password: (留空)

查询数据:
```sql
SELECT * FROM url_mapping;
```

## 部署与运行

### 打包应用

```bash
mvn clean package
```

### 运行JAR包

```bash
java -jar target/short-url-service-0.0.1-SNAPSHOT.jar
```

### Docker部署(可选)

创建`