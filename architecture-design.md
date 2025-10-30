# 短链接服务架构设计文档

## 1. 技术方案选型

### 1.1 短链接生成策略
**选用方案: 基于自增ID的Base62编码**

**理由**:
- **唯一性保证**: 数据库自增ID天然保证唯一性,无需额外处理冲突
- **性能优异**: 无需复杂的哈希计算或冲突检测
- **长度可控**: Base62编码可以用较短的字符串表示较大的数字(6位可表示568亿种组合)
- **顺序性**: 有序的ID便于数据库索引优化

**实现细节**:
```
Base62字符集: [0-9a-zA-Z] 共62个字符
ID=1 -> 短码=1
ID=62 -> 短码=10
ID=1000000 -> 短码=4c92 (约6位)
```

### 1.2 重复URL处理策略
**选用方案: 同一URL返回已存在的短链接**

**理由**:
- **资源节约**: 避免数据库中存储大量重复数据
- **用户体验**: 相同URL总是得到相同短链接,符合预期
- **统计准确**: 便于后续扩展访问统计功能

**实现方式**: 
- 在`original_url`字段上建立唯一索引
- 创建短链接前先查询是否已存在

### 1.3 短链接长度
**设定为最少6位字符**

**计算依据**:
- 62^6 = 56,800,235,584 (约568亿种组合)
- 满足中小型应用的容量需求
- 如果ID超过6位编码长度,自动扩展到7位、8位

## 2. 系统架构设计

### 2.1 项目结构

```
src/main/java/com/shorturl/
├── controller/         # 控制器层
│   └── UrlController.java
├── service/           # 业务逻辑层
│   ├── UrlService.java
│   └── impl/
│       └── UrlServiceImpl.java
├── repository/        # 数据访问层
│   └── UrlRepository.java
├── entity/           # 实体类
│   └── UrlMapping.java
├── dto/              # 数据传输对象
│   ├── CreateShortUrlRequest.java
│   └── CreateShortUrlResponse.java
├── exception/        # 异常处理
│   ├── UrlNotFoundException.java
│   └── GlobalExceptionHandler.java
└── util/            # 工具类
    └── Base62Encoder.java
```

### 2.2 数据库设计

**表名**: `url_mapping`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PRIMARY KEY, AUTO_INCREMENT | 自增主键,用于生成短码 |
| original_url | VARCHAR(2048) | NOT NULL, UNIQUE | 原始长链接 |
| short_code | VARCHAR(10) | NOT NULL, UNIQUE | 短链接标识符 |
| created_at | TIMESTAMP | NOT NULL | 创建时间 |
| updated_at | TIMESTAMP | NOT NULL | 更新时间 |

**索引设计**:
- PRIMARY KEY (id) - 主键索引
- UNIQUE INDEX idx_original_url (original_url) - 用于快速查找是否存在
- UNIQUE INDEX idx_short_code (short_code) - 用于短链接重定向查询

### 2.3 核心流程设计

#### 流程1: 创建短链接

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Service
    participant Repository
    participant Database

    Client->>Controller: POST /api/v1/urls
    Controller->>Service: createShortUrl(originalUrl)
    Service->>Repository: findByOriginalUrl(originalUrl)
    
    alt URL已存在
        Repository-->>Service: 返回已有映射
        Service-->>Controller: 返回已有短链接
    else URL不存在
        Service->>Service: 创建UrlMapping对象
        Service->>Repository: save(urlMapping)
        Repository->>Database: INSERT记录
        Database-->>Repository: 返回自增ID
        Repository-->>Service: 返回保存的实体
        Service->>Service: Base62编码生成短码
        Service->>Repository: 更新短码字段
        Repository-->>Service: 返回完整实体
        Service-->>Controller: 返回新短链接
    end
    
    Controller-->>Client: JSON响应
```

#### 流程2: 短链接重定向

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Service
    participant Repository
    participant Database

    Client->>Controller: GET /{shortCode}
    Controller->>Service: getOriginalUrl(shortCode)
    Service->>Repository: findByShortCode(shortCode)
    Repository->>Database: SELECT查询
    
    alt 短码存在
        Database-->>Repository: 返回URL映射
        Repository-->>Service: 返回原始URL
        Service-->>Controller: 返回原始URL
        Controller-->>Client: 302重定向
    else 短码不存在
        Database-->>Repository: 返回null
        Repository-->>Service: 返回null
        Service-->>Controller: 抛出UrlNotFoundException
        Controller-->>Client: 404错误
    end
```

## 3. API接口设计

### 3.1 创建短链接接口

**请求**:
```http
POST /api/v1/urls
Content-Type: application/json

{
  "originalUrl": "https://www.example.com/very/long/url"
}
```

**成功响应** (HTTP 200):
```json
{
  "shortUrl": "http://localhost:8080/abc123",
  "originalUrl": "https://www.example.com/very/long/url"
}
```

**错误响应** (HTTP 400):
```json
{
  "error": "Invalid URL format",
  "message": "The provided URL is not valid"
}
```

### 3.2 短链接重定向接口

**请求**:
```http
GET /abc123
```

**成功响应** (HTTP 302):
```http
Location: https://www.example.com/very/long/url
```

**错误响应** (HTTP 404):
```json
{
  "error": "Short URL not found",
  "message": "The requested short URL does not exist"
}
```

## 4. 关键实现细节

### 4.1 Base62编码算法

```java
public class Base62Encoder {
    private static final String BASE62 = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int BASE = 62;
    private static final int MIN_LENGTH = 6;
    
    public static String encode(long num) {
        StringBuilder sb = new StringBuilder();
        while (num > 0) {
            sb.append(BASE62.charAt((int)(num % BASE)));
            num /= BASE;
        }
        
        // 补齐到最小长度
        while (sb.length() < MIN_LENGTH) {
            sb.append('0');
        }
        
        return sb.reverse().toString();
    }
}
```

### 4.2 URL验证

使用正则表达式验证URL格式:
```java
private static final Pattern URL_PATTERN = Pattern.compile(
    "^(https?://)?([\\da-z.-]+)\\.([a-z.]{2,6})([/\\w .-]*)*/?$"
);
```

### 4.3 并发安全

**问题**: 多个请求同时创建相同URL的短链接可能导致重复插入

**解决方案**:
1. 数据库层面: `original_url`字段设置UNIQUE约束
2. 应用层面: 捕获`DataIntegrityViolationException`异常
3. 重试机制: 异常时重新查询已存在的记录

### 4.4 性能优化

1. **数据库索引**: 在`short_code`和`original_url`上建立索引
2. **连接池配置**: 合理配置HikariCP连接池参数
3. **预留扩展**: 预留Redis缓存接口,便于后续添加缓存层

## 5. 配置文件示例

### application.yml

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

# 应用配置
app:
  base-url: http://localhost:8080
```

## 6. 测试策略

### 6.1 单元测试

- **Service层测试**: 测试业务逻辑(使用Mockito模拟Repository)
- **Repository层测试**: 测试数据库操作(使用@DataJpaTest)
- **工具类测试**: 测试Base62编码/解码逻辑

### 6.2 集成测试

- **API测试**: 使用MockMvc测试完整的HTTP请求/响应流程
- **端到端测试**: 测试创建短链接→重定向的完整流程

### 6.3 测试用例

1. 正常创建短链接
2. 重复URL返回相同短链接
3. 无效URL格式验证
4. 短链接重定向成功
5. 不存在的短链接返回404
6. Base62编码边界值测试

## 7. 扩展性考虑

### 7.1 短期扩展

- 添加访问统计功能(点击次数、最后访问时间)
- 支持自定义短链接(用户指定短码)
- 添加短链接过期时间

### 7.2 长期扩展

- 引入Redis缓存热门短链接
- 分布式ID生成(Snowflake算法)
- 短链接二维码生成
- 用户系统和短链接管理
- 数据分析和报表功能

## 8. 部署建议

### 8.1 开发环境

- 使用H2内存数据库
- 启用H2控制台便于调试

### 8.2 生产环境

- 切换到MySQL/PostgreSQL持久化数据库
- 配置连接池参数
- 启用应用监控(Actuator)
- 配置日志级别和输出