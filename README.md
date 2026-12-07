# markdown-lcy-backend-java

Markdown-LCY 的 Java（Spring Boot）后端。与现有 NestJS 后端**并存**，对外提供同一套 HTTP 契约，
共用同一个 PostgreSQL 库与同一个 `JWT_SECRET`，因此两边的账号、文档、访问令牌完全互通。

```
          +-------------------+        +-------------------+
  浏览器  |  Node 后端 :3001  |        |  Java 后端 :3002  |
 -------> |  (NestJS/Prisma)  |        | (Spring Boot)     |
   /api   +---------+---------+        +---------+---------+
                     |                          |
                     +----------+---------------+
                                v
                    +---------------------------+
                    |  PostgreSQL markdown_lcy  |
                    |  "User" "Document"        |
                    |  "RefreshToken"           |
                    +---------------------------+
```

## 版本选型

| 组件 | 版本 | 依据 |
| --- | --- | --- |
| JDK | 21 (LTS) | Spring Boot 4.1 支持 17–26；21 是维护期最长的 LTS。`pom.xml` 用 `java.version=21` 编译（`--release 21`），在本机更高的 JDK（如 27）上运行 Maven 也会产出 21 字节码 |
| Spring Boot | 4.1.3 | 3.5 的 OSS 支持已于 2026-06-30 结束，4.0 于 2026-12-31 到期；4.1 支持到 2027-07-31，4.2 刚发布（2026-11）生态仍在补齐 |
| mybatis-spring-boot-starter | 4.1.0 | 与 Boot 4.1 对应的稳定线 |
| 令牌 | 自实现 HS256（JDK `Mac` + Base64URL） | 不用 jjwt：0.12 在签名/验证时强制密钥 ≥ 256 bit，默认密钥只有 248 bit，会直接抛 `WeakKeyException`，两边无法互认 |
| springdoc-openapi | 3.2.1 | 支持 Boot 4 的 3.x 线里最新的稳定版 |
| PostgreSQL Driver | 由 Boot BOM 管理 | 与 Prisma 一致 |

参考文档（`docs/tech-stack.md`）中的 Dubbo + ZooKeeper、RocketMQ/Kafka、ShardingSphere、
XXL-Job、Apollo、Elasticsearch、Fastjson(AutoType) 均**未引入**：本项目是单体 CRUD 服务，
浏览器直连 REST 即可，引入这些组件只会扩大攻击面与运维成本。

## 快速开始

```bash
cd backend-java

# 1. 准备环境变量（Spring Boot 不读 .env，需要导出）
cp .env.example .env
set -a; source .env; set +a

# 2. 启动（监听 3002）
./mvnw spring-boot:run        # 首次需先生成 wrapper，见下
# 或：mvn spring-boot:run
```

没有 wrapper 时用系统 `mvn`：

```bash
mvn -q -DskipTests package && java -jar target/*.jar
```

前置条件：

- JDK 21+（`java -version`）
- Maven 3.9+
- PostgreSQL 可访问，且已由 Node 后端跑过 `prisma migrate deploy`（**schema 归 Prisma 所有**）

> **macOS / Homebrew 安装 JDK 的常见坑**：`brew install openjdk@21` 不会自动把 `java` 链进 PATH，
> `/usr/bin/java` 只是一个存根，此时 `mvn` 可能仍能跑（它自己找 JDK），但 `java -jar` 会报
> “Unable to locate a Java Runtime”。任选一种解决：
>
> ```bash
> export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # 由 java_home 选版本
> # 或直接用 brew 的路径：
> /opt/homebrew/opt/openjdk@21/bin/java -version
> ```

验证：

```bash
curl -s localhost:3002/health
# {"status":"ok","timestamp":"...","service":"markdown-lcy-backend-java","db":"ok"}

./scripts/smoke.sh                                    # 单后端全链路
NODE_BASE=http://127.0.0.1:3001 ./scripts/smoke.sh    # 额外验证跨后端令牌互认
```

## HTTP 接口

与 Node 后端一致（状态码、字段名与错误体结构；两处有意的文案/字段差异见下方表格）：

| 方法 | 路径 | 说明 | 成功状态码 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 注册并直接返回令牌 | 201 |
| POST | `/api/auth/login` | 登录 | 200 |
| POST | `/api/auth/refresh` | 刷新（旧 refreshToken 立即失效） | 200 |
| POST | `/api/auth/logout` | 登出（需 access token） | 204 |
| GET | `/api/auth/me` | 当前用户 | 200 |
| GET | `/api/documents` | 列表（USER 仅本人 / ADMIN 全部，`updatedAt` 倒序） | 200 |
| POST | `/api/documents` | 创建（`title` 缺省「未命名文档」） | 201 |
| GET | `/api/documents/{id}` | 详情 | 200 |
| PUT | `/api/documents/{id}` | 部分更新 | 200 |
| DELETE | `/api/documents/{id}` | 删除 | 204 |
| GET | `/health` | 健康检查（**不带** `/api` 前缀） | 200 |

错误统一为 `{"statusCode": 409, "message": "用户名已存在"}`，**不使用** Spring 默认的 ProblemDetail。

## 配置项

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `3002` | 监听端口 |
| `DB_URL` | `jdbc:postgresql://localhost:5432/markdown_lcy` | JDBC URL |
| `DB_USER` / `DB_PASSWORD` | 当前系统用户 / 空 | 数据库凭据 |
| `JWT_SECRET` | `dev-secret-change-in-production` | **必须与 `backend/.env` 一致** |
| `JWT_EXPIRES_IN` | `15m` | access token 有效期（`15m` / `3600` 两种写法都支持） |
| `REFRESH_EXPIRES_IN` | `7d` | refresh token 有效期 |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://127.0.0.1:3000` | 允许的跨域来源 |
| `REFRESH_CLEANUP_ENABLED` / `REFRESH_CLEANUP_CRON` | `true` / `0 10 3 * * *` | 过期 refresh token 清理任务 |

## 与 Node 的互操作约束

1. **schema 归属**：`"User"`、`"Document"`、`"RefreshToken"` 三张表由 Prisma 迁移创建与演进。
   Java 侧只有显式 SQL（`@Select`/`@Insert`/`@Update`），**不引入 Flyway/Liquibase**，避免两边争抢 schema 所有权。
2. **大小写敏感**：Prisma 生成的表名/列名是 camelCase 且带引号，SQL 必须写 `"Document"."updatedAt"` 这种形式；
   `mybatis.configuration.map-underscore-to-camel-case` 必须为 `false`。
3. **PG 枚举**：`"User"."role"` 是枚举 `"Role"`。写入用 `CAST(#{role} AS "Role")`，读取用 `"role"::text`。
4. **`updatedAt` 没有触发器**：Prisma 的 `@updatedAt` 由客户端维护，所以 Java 的 `UPDATE` 必须显式写 `"updatedAt"`。
5. **时间**：列是 `TIMESTAMP(3)`（无时区），按 UTC 存取；响应统一 `yyyy-MM-dd'T'HH:mm:ss.SSS'Z'`。
6. **令牌互认**：HS256 + 相同 `JWT_SECRET` + claims `sub/username/role/iat/exp`。
   Node 用原始密钥字节做 HMAC，而 jjwt 会在 `signWith`/`verifyWith` 阶段拒绝 < 256 bit 的密钥
   （默认密钥只有 248 bit），所以 `JwtService` **没有使用 jjwt**，而是按 RFC 7518 直接用 JDK 的
   `Mac(HmacSHA256)` + Base64URL 实现签发与验证，与 `jsonwebtoken` 逐字节一致。
   **改动这一段会立刻破坏互认**，`JwtServiceTest.acceptsTokenSignedTheWayNodeDoes` 就是这条约束的回归测试。
7. **ID 生成**：Prisma 的 `@id @default(cuid())` 是客户端生成，数据库列没有默认值。
   Java 侧插入前必须自己生成字符串 id（这里用 UUID），否则 `NOT NULL` 约束会报错。

## 与 Node 的差异（有意的）

| 项 | Node | Java | 影响 |
| --- | --- | --- | --- |
| 请求校验 | 无（缺字段易 500） | `@Valid` 返回 400 + 中文提示 | 更严格，前端只会更早看到错误 |
| 文档响应字段 | 列表不含 `userId` | 均含 `userId` | 超集，前端不依赖 |
| 未知路径的 404 文案 | `Cannot GET /api/nope` | `接口不存在` | 状态码与字段结构相同，仅 `message` 文案不同；前端不会请求未定义路径 |
| refresh token 存储 | 明文 | 明文 | 见「已知债务」 |

## 已知债务

- **refresh token 明文入库**：为了与 Node 侧数据双向互认（任何一边都必须能验证另一边写入的 token），
  本轮延续明文存储。若要改为哈希存储，需要 Node 与 Java 同步改造并做一次性数据迁移，
  属于独立变更，不在本项目范围内。
- **无 Testcontainers 集成测试**：本机与 CI 均无 Docker，测试用 Mockito + standalone MockMvc 覆盖业务与错误契约，
  数据库相关行为由 `scripts/smoke.sh` 对真实 PostgreSQL 做端到端验证。

## 目录结构

```
src/main/java/com/lcy/md
├── MdApplication.java          启动类（@ConfigurationPropertiesScan + @MapperScan(annotationClass=Mapper)）
├── common/                     统一错误体、异常、TraceId、时间工具
├── config/                     AppProperties、过期时间解析
├── security/                   JwtService、JwtAuthenticationFilter、SecurityConfig
├── user/                       UserRow / UserMapper / UserResponse
├── auth/                       登录注册、refresh 轮换、清理任务
├── document/                   文档 CRUD 与权限
└── health/                     GET /health
```

## 部署

- 容器：`docker build -t markdown-lcy-java .`，`docker run -p 3002:3002 --env-file .env markdown-lcy-java`
- Nginx 切换到 Java 上游的步骤见 `deploy/README-java-upstream.md`