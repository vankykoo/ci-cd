# 短链接服务快速参考

## 目录结构

```
short-url-service/
├── src/
│   ├── main/
│   │   ├── java/com/example/shorturl/
│   │   │   ├── ShortUrlServiceApplication.java  # 主程序入口
│   │   │   ├── controller/
│   │   │   │   └── UrlController.java          # REST API控制器
│   │   │   ├── service/
│   │   │   │   ├── UrlService.java             # 业务接口
│   │   │   │   └── impl/
│   │   │   │       └── UrlServiceImpl.java     # 业务实现
│   │   │   ├── repository/
│   │   │   │   └── UrlRepository.java          # 数据访问
│   │   │   ├── entity/
│   │   │   │   └── UrlMapping.java             # 实体类
│   │   │   ├── dto/
│   │   │   │   ├── CreateShortUrlRequest.java  # 请求DTO
│   │   │   │   └── CreateShortUrlResponse.java # 响应DTO
│   │   │   ├── exception/
│   │   │   │   ├── UrlNotFoundException.java   # 自定义异常
│   │   │   │   └── GlobalExceptionHandler.java # 全局异常处理
│   │   │   └── util/
│   │   │       └── Base62Encoder.java          # 编码工具
│   │   └── resources/
│   │       └── application.yml                  # 配置文件
│   └── test/
│       └── java/com/example/shorturl/
│           ├── service/UrlServiceTest.java      # Service测试
│           ├── controller/UrlControllerTest.java# Controller测试
│           └── util/Base62EncoderTest.java      # 工具类测试
├── pom.xml                                       # Maven配置
├── README.md                                     # 项目说明
├── architecture-design.md                        # 架构设计
├── implementation-guide.md                       # 实施指南
└── testing-scenarios.md                          # 测试场景
```

## 核心类职责

### 1. UrlController (控制器层)
**职责**: 处理HTTP请求和响应

**核心方法**:
```java
@PostMapping("/api/v1/urls")
CreateShortUrlResponse createShortUrl(@Valid @RequestBody CreateShortUrlRequest request)

@GetMapping("/{shortCode}")
ResponseEntity<Void> redirect(@PathVariable String shortCode)
```

### 2. UrlServiceImpl (业务逻辑层)
**职责**: 实现核心业务逻辑

**核心方法**:
```java
CreateShortUrlResponse createShortUrl(CreateShortUrlRequest request)
String getOriginalUrl(String shortCode)
```

**关键实现点**:
- 检查URL是否已存在(去重)
- 保存URL映射获取自增ID
- 使用Base62编码生成短码
- 更新短码字段
- 处理并发冲突

### 3. UrlRepository (数据访问层)
**职责**: 数据库操作

**核心方法**:
```java
Optional<UrlMapping> findByOriginalUrl(String originalUrl)
Optional<UrlMapping> findByShortCode(String shortCode)
boolean existsByShortCode(String shortCode)
```

### 4. Base62Encoder (工具类)
**职责**: ID到短码的编码转换

**核心方法**:
```java
public static String encode(long num)  // 编码
public static long decode(String str)  // 解码
```

**编码规则**:
- 字符集: `0-9a-zA-Z` (62个字符)
- 最小长度: 6位
- 不足补0

## 核心流程

### 创建短链接流程

```
1. 接收POST请求 -> UrlController.createShortUrl()
   ↓
2. 参数校验 (@Valid验证URL格式)
   ↓
3. 调用Service -> UrlServiceImpl.createShortUrl()
   ↓
4. 标准化URL (添加http/https前缀)
   ↓
5. 查询URL是否存在 -> urlRepository.findByOriginalUrl()
   ↓
6. [存在] 返回已有短链接
   [不存在] 继续
   ↓
7. 创建UrlMapping对象(shortCode临时为空)
   ↓
8. 保存到数据库 -> urlRepository.save()
   ↓
9. 获取自增ID
   ↓
10. Base62编码生成短码 -> Base62Encoder.encode(id)
   ↓
11. 更新shortCode字段
   ↓
12. 再次保存 -> urlRepository.save()
   ↓
13. 构建响应对象
   ↓
14. 返回JSON响应
```

### 短链接重定向流程

```
1. 接收GET请求 -> UrlController.redirect()
   ↓
2. 提取shortCode路径参数
   ↓
3. 调用Service -> UrlServiceImpl.getOriginalUrl()
   ↓
4. 查询数据库 -> urlRepository.findByShortCode()
   ↓
5. [存在] 返回原始URL
   [不存在] 抛出UrlNotFoundException
   ↓
6. [成功] 构建302重定向响应
   [失败] GlobalExceptionHandler处理,返回404
```

## 关键配置

### application.yml

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:shorturl       # H2内存数据库
    driver-class-name: org.h2.Driver
    username: sa
    password: 
  
  jpa:
    hibernate:
      ddl-auto: update               # 自动更新表结构
    show-sql: true                   # 显示SQL语句
  
  h2:
    console:
      enabled: true                  # 启用H2控制台
      path: /h2-console

server:
  port: 8080

app:
  base-url: http://localhost:8080    # 短链接的基础URL
```

### 生产环境配置 (application-prod.yml)

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/shorturl
    driver-class-name: com.mysql.cj.jdbc.Driver
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  
  jpa:
    hibernate:
      ddl-auto: validate             # 生产环境使用validate
    show-sql: false

server:
  port: 8080

app:
  base-url: https://your-domain.com
```

## 数据库表结构

```sql
CREATE TABLE url_mapping (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    original_url VARCHAR(2048) NOT NULL UNIQUE,
    short_code VARCHAR(10) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    
    INDEX idx_original_url (original_url),
    INDEX idx_short_code (short_code)
);
```

## 常用命令

### Maven命令

```bash
# 编译项目
mvn compile

# 运行测试
mvn test

# 打包项目
mvn clean package

# 运行应用
mvn spring-boot:run

# 跳过测试打包
mvn clean package -DskipTests
```

### curl测试命令

```bash
# 创建短链接
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://www.example.com/test"}'

# 查看重定向 (不跟随)
curl -I http://localhost:8080/000001

# 跟随重定向
curl -L http://localhost:8080/000001

# 测试不存在的短码
curl http://localhost:8080/invalid

# 测试无效URL
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"invalid-url"}'
```

### 数据库查询

```sql
-- 查看所有映射
SELECT * FROM url_mapping;

-- 按创建时间排序
SELECT * FROM url_mapping ORDER BY created_at DESC;

-- 统计总数
SELECT COUNT(*) FROM url_mapping;

-- 查找特定URL
SELECT * FROM url_mapping WHERE original_url = 'https://www.example.com';

-- 查找特定短码
SELECT * FROM url_mapping WHERE short_code = '000001';

-- 清空表
TRUNCATE TABLE url_mapping;
```

## API接口速查

### 1. 创建短链接

**请求**:
```http
POST /api/v1/urls HTTP/1.1
Content-Type: application/json

{
  "originalUrl": "https://www.example.com/very/long/url"
}
```

**成功响应 (200)**:
```json
{
  "shortUrl": "http://localhost:8080/000001",
  "originalUrl": "https://www.example.com/very/long/url"
}
```

**失败响应 (400)**:
```json
{
  "originalUrl": "URL格式不正确"
}
```

### 2. 短链接重定向

**请求**:
```http
GET /000001 HTTP/1.1
```

**成功响应 (302)**:
```http
HTTP/1.1 302 Found
Location: https://www.example.com/very/long/url
```

**失败响应 (404)**:
```json
{
  "error": "Short URL not found",
  "message": "短链接不存在: 000001"
}
```

## Base62编码对照表

| 十进制 | Base62 | 说明 |
|--------|--------|------|
| 0 | 0 | |
| 1 | 1 | |
| 9 | 9 | |
| 10 | a | |
| 35 | z | |
| 36 | A | |
| 61 | Z | |
| 62 | 10 | 第一次进位 |
| 124 | 20 | |
| 3843 | 100 | 第二次进位 |

**容量计算**:
- 6位: 62^6 = 56,800,235,584 (568亿)
- 7位: 62^7 = 3,521,614,606,208 (3.5万亿)
- 8位: 62^8 = 218,340,105,584,896 (218万亿)

## 常见问题快速解决

### Q1: 启动失败 - 端口被占用

```bash
# Windows查找占用端口的进程
netstat -ano | findstr :8080

# 杀死进程
taskkill /PID <PID> /F

# 或修改application.yml中的端口
server:
  port: 8081
```

### Q2: H2控制台无法访问

检查配置:
```yaml
spring:
  h2:
    console:
      enabled: true  # 确保为true
```

访问: http://localhost:8080/h2-console

### Q3: 测试失败 - 数据库连接问题

```yaml
# 确保测试配置正确
spring:
  datasource:
    url: jdbc:h2:mem:testdb  # 使用内存数据库
```

### Q4: 重复URL仍创建新短链接

检查:
1. 数据库唯一索引是否创建
2. Service层去重逻辑是否正确
3. URL是否经过标准化处理

### Q5: 短链接重定向失败

检查:
1. shortCode是否正确提取
2. 数据库中是否存在该记录
3. 日志中是否有异常信息

## 性能优化建议

### 1. 添加Redis缓存

```java
@Cacheable(value = "shortUrls", key = "#shortCode")
public String getOriginalUrl(String shortCode) {
    // 原有逻辑
}
```

### 2. 数据库索引优化

```sql
-- 创建覆盖索引
CREATE INDEX idx_short_code_url ON url_mapping(short_code, original_url);
```

### 3. 连接池配置

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      connection-timeout: 30000
```

### 4. 异步处理非核心逻辑

```java
@Async
public void recordAccess(String shortCode) {
    // 记录访问统计
}
```

## 监控指标

### 关键指标

1. **QPS/TPS**: 每秒请求/事务数
2. **响应时间**: P50, P95, P99
3. **错误率**: 4xx, 5xx错误比例
4. **数据库性能**: 慢查询,连接池使用率

### Spring Boot Actuator

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,metrics,info
```

访问:
- 健康检查: http://localhost:8080/actuator/health
- 指标: http://localhost:8080/actuator/metrics

## 部署检查清单

- [ ] 环境变量配置 (数据库连接等)
- [ ] 数据库初始化脚本执行
- [ ] 日志配置 (级别,输出路径)
- [ ] JVM参数调优
- [ ] 监控告警配置
- [ ] 备份策略
- [ ] 限流熔断配置

## 相关资源链接

- [Spring Boot官方文档](https://docs.spring.io/spring-boot/docs/current/reference/html/)
- [Spring Data JPA文档](https://docs.spring.io/spring-data/jpa/docs/current/reference/html/)
- [H2数据库文档](https://www.h2database.com/html/main.html)
- [Maven中央仓库](https://mvnrepository.com/)

---

**提示**: 将此文档保存在IDE侧边栏或浏览器书签,方便随时查阅!