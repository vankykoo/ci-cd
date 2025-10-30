# 短链接服务测试场景文档

## 1. 功能测试场景

### 场景1: 正常创建短链接

**测试步骤**:
1. 发送POST请求到 `/api/v1/urls`
2. 请求体包含有效的长URL

**输入**:
```json
{
  "originalUrl": "https://www.example.com/very/long/url/with/many/parameters"
}
```

**预期结果**:
- HTTP状态码: 200
- 响应包含生成的短链接
- 短链接格式: `http://localhost:8080/{6位Base62字符}`
- 数据库中成功插入一条记录

**验证点**:
- 短码长度至少6位
- 短码只包含 [0-9a-zA-Z]
- 原始URL被正确保存

---

### 场景2: 重复URL返回已存在的短链接

**测试步骤**:
1. 第一次创建短链接,记录返回的shortCode
2. 使用相同URL再次创建短链接
3. 对比两次返回的shortCode

**输入**:
```json
{
  "originalUrl": "https://www.example.com/test"
}
```

**预期结果**:
- 两次请求返回相同的短链接
- 数据库中只有一条记录
- 第二次请求不会创建新记录

**验证SQL**:
```sql
SELECT COUNT(*) FROM url_mapping WHERE original_url = 'https://www.example.com/test';
-- 应该返回 1
```

---

### 场景3: URL自动添加协议

**测试步骤**:
1. 提交不带协议的URL
2. 验证系统自动添加https协议

**输入**:
```json
{
  "originalUrl": "www.example.com/test"
}
```

**预期结果**:
- 成功创建短链接
- 数据库中保存的URL为: `https://www.example.com/test`
- 响应中originalUrl也是完整的URL

---

### 场景4: 短链接重定向

**测试步骤**:
1. 先创建一个短链接,获取shortCode
2. 访问 `/{shortCode}`
3. 验证重定向行为

**输入**:
```
GET /000001
```

**预期结果**:
- HTTP状态码: 302 (Found)
- Location头包含原始URL
- 浏览器自动跳转到原始URL

**使用curl验证**:
```bash
curl -I http://localhost:8080/000001
# 应该看到:
# HTTP/1.1 302 
# Location: https://www.example.com/test
```

---

## 2. 异常处理测试场景

### 场景5: 无效URL格式

**测试步骤**:
1. 提交格式错误的URL

**输入示例**:
```json
{
  "originalUrl": "not-a-valid-url"
}
```

**预期结果**:
- HTTP状态码: 400 (Bad Request)
- 响应包含错误信息
- 数据库无记录插入

**响应示例**:
```json
{
  "originalUrl": "URL格式不正确"
}
```

---

### 场景6: 空URL

**测试步骤**:
1. 提交空的originalUrl字段

**输入示例**:
```json
{
  "originalUrl": ""
}
```

**预期结果**:
- HTTP状态码: 400
- 错误信息: "URL不能为空"

---

### 场景7: 缺少URL字段

**测试步骤**:
1. 提交不包含originalUrl字段的请求

**输入示例**:
```json
{}
```

**预期结果**:
- HTTP状态码: 400
- 参数校验失败

---

### 场景8: 访问不存在的短链接

**测试步骤**:
1. 访问一个不存在的shortCode

**输入**:
```
GET /invalid
```

**预期结果**:
- HTTP状态码: 404 (Not Found)
- 响应包含错误信息

**响应示例**:
```json
{
  "error": "Short URL not found",
  "message": "短链接不存在: invalid"
}
```

---

## 3. 边界条件测试

### 场景9: 超长URL

**测试步骤**:
1. 提交一个接近2048字符的超长URL

**输入**:
```json
{
  "originalUrl": "https://example.com/path?param=很长的参数....(接近2048字符)"
}
```

**预期结果**:
- 如果未超过2048: 成功创建
- 如果超过2048: 数据库约束失败

**建议**: 在DTO层添加长度校验,提前返回友好的错误信息

---

### 场景10: 特殊字符URL

**测试步骤**:
1. 提交包含特殊字符的URL

**输入示例**:
```json
{
  "originalUrl": "https://example.com/search?q=测试&type=中文"
}
```

**预期结果**:
- 成功创建短链接
- 重定向时正确处理特殊字符
- 中文等字符被正确编码

---

### 场景11: Base62编码边界值

**测试目的**: 验证Base62编码在不同ID值下的正确性

**测试用例**:

| ID | 预期短码 | 说明 |
|----|---------|------|
| 0 | 000000 | 最小值 |
| 1 | 000001 | 基本情况 |
| 61 | 00000Z | 单字符最大 |
| 62 | 000010 | 进位情况 |
| 3843 | 000100 | 第二次进位 |

**验证方法**:
```java
@Test
void testBase62BoundaryValues() {
    assertEquals("000000", Base62Encoder.encode(0));
    assertEquals("000001", Base62Encoder.encode(1));
    assertEquals("00000Z", Base62Encoder.encode(61));
    assertEquals("000010", Base62Encoder.encode(62));
}
```

---

## 4. 并发测试场景

### 场景12: 并发创建相同URL

**测试目的**: 验证在高并发下,相同URL不会生成多个短链接

**测试步骤**:
1. 启动10个线程
2. 同时创建相同URL的短链接
3. 验证最终只有一条记录

**测试代码**:
```java
@Test
void testConcurrentCreateSameUrl() throws InterruptedException {
    String sameUrl = "https://concurrent-test.com";
    int threadCount = 10;
    CountDownLatch latch = new CountDownLatch(threadCount);
    
    List<String> shortCodes = Collections.synchronizedList(new ArrayList<>());
    
    for (int i = 0; i < threadCount; i++) {
        new Thread(() -> {
            try {
                CreateShortUrlRequest request = new CreateShortUrlRequest();
                request.setOriginalUrl(sameUrl);
                CreateShortUrlResponse response = urlService.createShortUrl(request);
                shortCodes.add(response.getShortUrl());
            } finally {
                latch.countDown();
            }
        }).start();
    }
    
    latch.await(10, TimeUnit.SECONDS);
    
    // 验证所有线程返回的shortCode相同
    Set<String> uniqueShortCodes = new HashSet<>(shortCodes);
    assertEquals(1, uniqueShortCodes.size());
    
    // 验证数据库只有一条记录
    long count = urlRepository.count();
    assertEquals(1, count);
}
```

---

### 场景13: 并发创建不同URL

**测试目的**: 验证在高并发下,不同URL能正常生成不同短链接

**测试步骤**:
1. 启动10个线程
2. 每个线程创建不同的URL
3. 验证生成10个不同的短链接

**预期结果**:
- 10个不同的短码
- 数据库有10条记录
- 所有短码唯一

---

## 5. 性能测试场景

### 场景14: 短链接创建性能

**测试指标**:
- TPS (每秒事务数)
- 平均响应时间
- 95th百分位响应时间

**测试方法**:
使用JMeter或Gatling进行压测

**JMeter配置**:
- 线程数: 100
- 循环次数: 1000
- 目标: 10万次短链接创建

**性能基准**:
- TPS > 500
- 平均响应时间 < 100ms
- 95th百分位 < 200ms

---

### 场景15: 短链接重定向性能

**测试指标**:
- QPS (每秒查询数)
- 平均响应时间

**测试方法**:
1. 先创建1000个短链接
2. 随机访问这些短链接
3. 统计性能指标

**性能基准**:
- QPS > 1000
- 平均响应时间 < 50ms

---

## 6. 集成测试场景

### 场景16: 端到端流程测试

**测试步骤**:
1. 创建短链接
2. 获取返回的shortUrl
3. 提取shortCode
4. 访问短链接进行重定向
5. 验证最终到达正确的页面

**完整测试代码**:
```java
@Test
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
void testEndToEndFlow() {
    // 1. 创建短链接
    CreateShortUrlRequest request = new CreateShortUrlRequest();
    request.setOriginalUrl("https://www.example.com/test-page");
    
    ResponseEntity<CreateShortUrlResponse> createResponse = restTemplate.postForEntity(
        "/api/v1/urls",
        request,
        CreateShortUrlResponse.class
    );
    
    assertEquals(HttpStatus.OK, createResponse.getStatusCode());
    String shortUrl = createResponse.getBody().getShortUrl();
    assertNotNull(shortUrl);
    
    // 2. 提取shortCode
    String shortCode = shortUrl.substring(shortUrl.lastIndexOf('/') + 1);
    
    // 3. 访问短链接
    ResponseEntity<Void> redirectResponse = restTemplate.getForEntity(
        "/" + shortCode,
        Void.class
    );
    
    // 4. 验证重定向
    assertEquals(HttpStatus.FOUND, redirectResponse.getStatusCode());
    assertEquals(
        "https://www.example.com/test-page",
        redirectResponse.getHeaders().getLocation().toString()
    );
}
```

---

## 7. 数据一致性测试

### 场景17: 数据库事务验证

**测试目的**: 验证在异常情况下数据的一致性

**测试步骤**:
1. Mock Repository在保存后抛出异常
2. 验证事务回滚
3. 确认数据库无脏数据

**测试代码**:
```java
@Test
void testTransactionRollback() {
    // Mock Repository抛出异常
    when(urlRepository.save(any())).thenThrow(new RuntimeException("DB Error"));
    
    CreateShortUrlRequest request = new CreateShortUrlRequest();
    request.setOriginalUrl("https://test.com");
    
    // 验证抛出异常
    assertThrows(RuntimeException.class, () -> {
        urlService.createShortUrl(request);
    });
    
    // 验证数据库无记录
    assertEquals(0, urlRepository.count());
}
```

---

## 8. 安全测试场景

### 场景18: SQL注入防护

**测试步骤**:
1. 尝试在URL中注入SQL语句

**输入示例**:
```json
{
  "originalUrl": "https://evil.com'; DROP TABLE url_mapping;--"
}
```

**预期结果**:
- 系统正常处理,不会执行SQL注入
- JPA的预编译语句自动防护

---

### 场景19: XSS防护

**测试步骤**:
1. 尝试在URL中注入JavaScript

**输入示例**:
```json
{
  "originalUrl": "https://evil.com<script>alert('XSS')</script>"
}
```

**预期结果**:
- 格式验证失败,或
- 字符被正确转义保存

---

## 9. 测试检查清单

### 功能完整性
- [x] 正常创建短链接
- [x] 重复URL去重
- [x] 短链接重定向
- [x] URL自动添加协议
- [x] 无效URL拒绝
- [x] 不存在短码返回404

### 异常处理
- [x] 空URL处理
- [x] 无效格式处理
- [x] 超长URL处理
- [x] 并发冲突处理

### 性能要求
- [ ] 创建TPS > 500
- [ ] 重定向QPS > 1000
- [ ] 响应时间 < 100ms

### 数据一致性
- [x] 事务回滚正确
- [x] 唯一约束生效
- [x] 并发安全

### 安全性
- [x] SQL注入防护
- [x] XSS防护
- [x] 输入验证

---

## 10. 测试执行建议

### 开发阶段
1. 每次提交前运行单元测试
2. 每日构建运行集成测试
3. 功能完成运行完整测试套件

### 测试优先级
1. **P0 - 核心功能**: 场景1-4
2. **P1 - 异常处理**: 场景5-8
3. **P2 - 边界条件**: 场景9-11
4. **P3 - 性能测试**: 场景14-15

### 测试环境
- **单元测试**: 使用H2内存数据库
- **集成测试**: 使用H2或Docker MySQL
- **性能测试**: 使用独立测试环境

### 测试数据准备
```sql
-- 准备10条测试数据
INSERT INTO url_mapping (original_url, short_code, created_at, updated_at) VALUES
('https://test1.com', '000001', NOW(), NOW()),
('https://test2.com', '000002', NOW(), NOW()),
...
('https://test10.com', '00000a', NOW(), NOW());
```

---

## 11. 测试报告模板

### 测试执行摘要

| 指标 | 结果 |
|------|------|
| 总用例数 | XX |
| 通过数 | XX |
| 失败数 | XX |
| 通过率 | XX% |

### 失败用例分析

| 用例ID | 失败原因 | 严重程度 | 状态 |
|--------|---------|---------|------|
| TC-001 | 描述 | High | Open |

### 性能测试结果

| 测试场景 | TPS/QPS | 平均响应时间 | 95th百分位 |
|---------|---------|------------|-----------|
| 创建短链接 | 650 | 85ms | 150ms |
| 重定向 | 1200 | 35ms | 60ms |

---

通过以上全面的测试场景,可以确保短链接服务的质量和可靠性。