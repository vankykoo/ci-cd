# 短链接服务 (Short URL Service)

一个基于 Spring Boot 的短链接服务,实现长链接转短链接和短链接重定向功能。

## 项目特点

- ✅ **简洁高效**: 基于自增ID的Base62编码,性能优异
- ✅ **去重设计**: 相同URL返回已存在的短链接,避免数据冗余
- ✅ **RESTful API**: 标准的HTTP接口设计
- ✅ **完整测试**: 包含单元测试和集成测试
- ✅ **易于扩展**: 标准的分层架构,便于后续功能扩展

## 技术栈

- **Java 17**
- **Spring Boot 3.4.3**
- **Spring Data JPA**
- **H2 Database** (内存数据库,可切换为MySQL/PostgreSQL)
- **Lombok** (简化代码)
- **JUnit 5** (单元测试)
- **Maven** (构建工具)

## 核心功能

### 1. 创建短链接

将长链接转换为短链接。

**请求示例**:
```bash
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://www.example.com/very/long/url"}'
```

**响应示例**:
```json
{
  "shortUrl": "http://localhost:8080/000001",
  "originalUrl": "https://www.example.com/very/long/url"
}
```

### 2. 短链接重定向

访问短链接自动跳转到原始长链接。

**请求示例**:
```bash
curl -L http://localhost:8080/000001
```

## 项目结构

```
src/main/java/com/example/shorturl/
├── controller/         # 控制器层 - 处理HTTP请求
│   └── UrlController.java
├── service/           # 业务逻辑层 - 核心业务逻辑
│   ├── UrlService.java
│   └── impl/
│       └── UrlServiceImpl.java
├── repository/        # 数据访问层 - 数据库操作
│   └── UrlRepository.java
├── entity/           # 实体类 - 数据模型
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

## 快速开始

### 前置要求

- JDK 17+
- Maven 3.6+

### 步骤1: 创建项目

访问 [Spring Initializr](https://start.spring.io/) 并配置:

- **Project**: Maven
- **Language**: Java  
- **Spring Boot**: 3.4.3
- **Java**: 17
- **Dependencies**: Spring Web, Spring Data JPA, H2 Database, Lombok

### 步骤2: 配置应用

在 `src/main/resources/application.yml` 中配置:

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
  h2:
    console:
      enabled: true
      path: /h2-console

server:
  port: 8080

app:
  base-url: http://localhost:8080
```

### 步骤3: 实现代码

按照以下顺序实现:

1. **Entity层**: 创建 `UrlMapping` 实体类
2. **Repository层**: 创建 `UrlRepository` 接口
3. **工具类**: 实现 `Base62Encoder`
4. **DTO层**: 创建请求和响应对象
5. **Service层**: 实现业务逻辑
6. **Exception层**: 实现异常处理
7. **Controller层**: 实现API接口

详细实现请参考 [`implementation-guide.md`](implementation-guide.md)

### 步骤4: 运行应用

```bash
mvn spring-boot:run
```

### 步骤5: 测试

#### 创建短链接
```bash
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://www.example.com"}'
```

#### 访问短链接
```bash
curl -L http://localhost:8080/000001
```

#### 查看数据库
访问 http://localhost:8080/h2-console

- JDBC URL: `jdbc:h2:mem:shorturl`
- Username: `sa`
- Password: (留空)

## 核心算法 - Base62编码

Base62编码使用62个字符 `[0-9a-zA-Z]` 来表示数字,实现原理:

```
数字 -> Base62
1    -> 000001
62   -> 000010
1000 -> 0000g8
```

**优势**:
- 6位字符可表示568亿种组合
- 比Base10更短,比Base16/Base64更易读
- 无需担心URL特殊字符问题

## API文档

### POST /api/v1/urls

创建短链接

**请求体**:
```json
{
  "originalUrl": "string (必填,必须是有效URL)"
}
```

**响应**:
- **200 OK**: 成功创建
  ```json
  {
    "shortUrl": "string",
    "originalUrl": "string"
  }
  ```
- **400 Bad Request**: URL格式无效

### GET /{shortCode}

短链接重定向

**路径参数**:
- `shortCode`: 短链接标识符

**响应**:
- **302 Found**: 重定向到原始URL
- **404 Not Found**: 短链接不存在

## 数据库设计

### url_mapping 表

| 字段名 | 类型 | 说明 |
|--------|------|------|
| id | BIGINT | 自增主键 |
| original_url | VARCHAR(2048) | 原始长链接 (UNIQUE) |
| short_code | VARCHAR(10) | 短链接标识符 (UNIQUE) |
| created_at | TIMESTAMP | 创建时间 |
| updated_at | TIMESTAMP | 更新时间 |

**索引**:
- PRIMARY KEY (id)
- UNIQUE INDEX (original_url)
- UNIQUE INDEX (short_code)

## 测试

### 运行所有测试

```bash
mvn test
```

### 测试覆盖

- ✅ Service层单元测试
- ✅ Controller层集成测试
- ✅ Base62编码/解码测试
- ✅ 异常处理测试

## 部署

### 打包

```bash
mvn clean package
```

### 运行JAR

```bash
java -jar target/short-url-service-0.0.1-SNAPSHOT.jar
```

### 切换到生产数据库

修改 `application.yml`:

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/shorturl
    driver-class-name: com.mysql.cj.jdbc.Driver
    username: your_username
    password: your_password
```

添加MySQL依赖到 `pom.xml`:

```xml
<dependency>
    <groupId>com.mysql</groupId>
    <artifactId>mysql-connector-j</artifactId>
    <scope>runtime</scope>
</dependency>
```

## 扩展功能建议

### 短期扩展
- [ ] 添加访问统计(点击次数)
- [ ] 支持自定义短链接
- [ ] 添加短链接过期时间
- [ ] 批量创建短链接

### 长期扩展
- [ ] 引入Redis缓存热门短链接
- [ ] 实现分布式ID生成(Snowflake)
- [ ] 短链接二维码生成
- [ ] 用户系统和权限管理
- [ ] 数据分析和统计报表
- [ ] API限流和防刷

## 技术亮点

### 1. 去重设计
通过唯一索引和业务逻辑双重保障,确保相同URL不会重复生成短链接。

### 2. 并发安全
使用数据库约束 + 异常捕获机制,优雅处理并发创建场景。

### 3. 两步保存策略
先保存获取ID,再更新短码,充分利用数据库自增特性。

### 4. URL标准化
自动为URL添加协议前缀,提升用户体验。

### 5. 分层架构
清晰的职责划分,易于维护和扩展。

## 常见问题

### Q1: 如何修改短链接长度?

修改 `Base62Encoder` 中的 `MIN_LENGTH` 常量。

### Q2: 如何处理短码冲突?

本方案基于自增ID,天然避免冲突。如果使用哈希算法,需要添加冲突检测和重试逻辑。

### Q3: 如何提升性能?

- 添加Redis缓存
- 数据库读写分离
- 异步处理非核心逻辑

### Q4: 短链接的最大容量?

6位Base62编码可表示 62^6 ≈ 568亿 个短链接,满足大多数应用需求。

## 相关文档

- [架构设计文档](architecture-design.md) - 详细的技术方案和设计思路
- [实施指南](implementation-guide.md) - 完整的代码实现步骤

## 许可证

MIT License

## 作者

短链接服务项目团队

---

如有问题或建议,欢迎提Issue或PR!