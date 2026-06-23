# LawAgent - 法律智能助手

## 一、项目简介

LawAgent 是一个基于 Spring Boot + Spring AI 构建的法律智能助手项目，通过集成本地 Ollama 大语言模型服务，提供法律领域的智能对话能力。项目使用 Qwen3（通义千问3）作为底层 AI 模型，支持同步问答、SSE 流式输出、思考过程流式展示三种交互模式。

系统具备完整的用户认证体系，采用 **自定义注解 + AOP 切面 + Redis Token** 实现登录鉴权，并提供精美的前端交互页面，开箱即用。

## 二、项目架构

```
LawAgent
├── src/main/java/org/example/
│   ├── Main.java                              # Spring Boot 启动类
│   ├── annotation/
│   │   └── RequireLogin.java                  # 自定义登录验证注解
│   ├── aspect/
│   │   └── RequireLoginAspect.java            # AOP 登录验证切面
│   ├── common/
│   │   ├── Constants.java                     # 系统常量（Token前缀、过期时间等）
│   │   └── Result.java                        # 统一API响应封装
│   ├── config/
│   │   ├── RedisConfig.java                   # Redis 序列化配置
│   │   └── WebConfig.java                     # CORS 跨域配置
│   ├── controller/
│   │   ├── ChatController.java                # AI 对话控制器
│   │   └── UserController.java                # 用户认证控制器
│   ├── entity/
│   │   └── User.java                          # 用户实体
│   └── service/
│       ├── RedisService.java                  # Redis 操作服务
│       └── UserService.java                   # 用户业务逻辑服务
├── src/main/resources/
│   ├── application.yml                        # 应用配置文件
│   └── static/
│       └── index.html                         # 前端页面（登录注册+AI对话）
├── pom.xml                                    # Maven 构建配置
└── README.md                                  # 项目说明文档
```

### 架构说明

项目采用分层架构设计：

- **启动层**：`Main.java` 作为 Spring Boot 应用入口
- **认证层**：通过 `@RequireLogin` 自定义注解 + `RequireLoginAspect` AOP 切面实现声明式鉴权
- **控制层**：`ChatController` 封装 AI 对话接口，`UserController` 封装用户认证接口
- **服务层**：`UserService` 处理登录注册业务逻辑，`RedisService` 封装 Redis 操作
- **配置层**：`application.yml` 集中管理配置，`RedisConfig` / `WebConfig` 提供基础设施配置
- **前端层**：`static/index.html` 提供完整的单页应用（SPA），包含登录注册和AI对话功能

### 核心交互流程

```
┌─────────────────────────────────────────────────────────────────────┐
│ 登录认证流程                                                         │
│                                                                     │
│ 前端页面 → POST /user/login → UserService → Redis存储Token → 返回Token │
└─────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────┐
│ AI对话流程（需登录）                                                   │
│                                                                     │
│ 前端请求(Header携带Token)                                            │
│   → AOP切面拦截(@RequireLogin)                                       │
│   → Redis验证Token                                                   │
│   → ChatController                                                   │
│   → ChatClient (Spring AI)                                           │
│   → Ollama本地服务                                                    │
│   → Qwen3模型                                                        │
│   → 响应返回（支持同步/流式/思考流式）                                   │
└─────────────────────────────────────────────────────────────────────┘
```

## 三、项目技术栈

| 类别 | 技术 | 版本 | 说明 |
|------|------|------|------|
| 编程语言 | Java | 21 | 项目运行环境 |
| 基础框架 | Spring Boot | 3.3.5 | 应用框架，提供自动配置与 Web 能力 |
| AI 框架 | Spring AI | 1.0.0 | AI 模型接入抽象层，统一模型调用接口 |
| AI 运行时 | Ollama | - | 本地大模型服务，负责模型加载与推理 |
| AI 模型 | Qwen3 (qwen3.6:27b) | - | 通义千问3系列，27B 参数量模型 |
| 缓存 | Redis | - | Token 存储与用户信息缓存 |
| 切面编程 | Spring AOP | - | 基于注解的声明式登录鉴权 |
| 构建工具 | Apache Maven | - | 依赖管理与项目构建 |
| 工具库 | Lombok | - | 减少样板代码（日志、getter/setter 等） |
| 响应式 | Reactor | - | 提供 Flux 流式数据支持 |
| 序列化 | Jackson | - | JSON 序列化/反序列化 |

### 核心依赖

- `spring-boot-starter-web`：提供 RESTful Web 服务能力
- `spring-ai-starter-model-ollama`：Spring AI 的 Ollama 集成启动器
- `spring-boot-starter-data-redis`：Redis 数据访问支持
- `spring-boot-starter-aop`：AOP 切面编程支持
- `jackson-databind`：JSON 处理
- `lombok`：编译期代码生成，简化 Java 开发

## 四、功能模块

### 4.1 用户认证模块

#### 注册接口

- **接口地址**：`POST /user/register`
- **请求参数**：
  - `username`（必填）：用户名
  - `password`（必填）：密码
  - `nickname`（可选）：昵称，不填则使用用户名
- **响应示例**：
  ```json
  { "code": 200, "message": "注册成功", "data": null }
  ```

#### 登录接口

- **接口地址**：`POST /user/login`
- **请求参数**：
  - `username`（必填）：用户名
  - `password`（必填）：密码
- **响应示例**：
  ```json
  { "code": 200, "message": "登录成功", "data": "a1b2c3d4e5f6..." }
  ```
- **说明**：返回的 `data` 为 Token，前端需保存并在后续请求的 `Authorization` 请求头中携带

#### 登出接口

- **接口地址**：`POST /user/logout`
- **请求头**：`Authorization: <token>`
- **响应示例**：
  ```json
  { "code": 200, "message": "登出成功", "data": null }
  ```

#### Token验证接口

- **接口地址**：`GET /user/verify`
- **请求头**：`Authorization: <token>`
- **说明**：前端可调用此接口验证 Token 是否仍然有效

#### 获取用户信息

- **接口地址**：`GET /user/info`
- **请求头**：`Authorization: <token>`
- **响应示例**：
  ```json
  { "code": 200, "message": "success", "data": { "username": "admin", "password": null, "nickname": "管理员" } }
  ```

### 4.2 登录鉴权机制（AOP + 自定义注解 + Redis）

#### 实现原理

1. **自定义注解 `@RequireLogin`**：标注在 Controller 方法或类上，声明该接口需要登录才能访问
2. **AOP 切面 `RequireLoginAspect`**：环绕通知拦截所有 `@RequireLogin` 注解的方法
3. **验证流程**：
   - 从 HTTP 请求头 `Authorization` 获取 Token
   - 以 `law_agent:token:<token>` 为 Key 在 Redis 中查询
   - Token 有效则刷新过期时间并放行，无效则返回 401

#### 使用方式

在需要登录验证的 Controller 方法上添加 `@RequireLogin` 注解即可：

```java
@RequireLogin
@GetMapping("/ask")
public String ask(@RequestParam String message) {
    // 仅登录用户可访问
}
```

#### Token 存储规则

| Redis Key | Value | 过期时间 |
|-----------|-------|---------|
| `law_agent:token:<token值>` | 用户名 | 24小时 |
| `law_agent:user:<用户名>` | 用户对象(JSON) | 永不过期 |

### 4.3 AI 对话模块

所有 AI 对话接口均需登录后才能访问（请求头携带 Token）。

#### 同步对话接口

- **接口地址**：`GET /chat/ask`
- **请求头**：`Authorization: <token>`
- **请求参数**：`message`（可选，默认值："你好，请介绍一下你自己"）
- **响应方式**：同步阻塞，等待模型生成完整内容后一次性返回
- **返回类型**：`String`

#### 流式对话接口

- **接口地址**：`GET /chat/stream`
- **请求头**：`Authorization: <token>`
- **请求参数**：`message`（可选，默认值："请介绍一下中国法律体系"）
- **响应方式**：SSE（Server-Sent Events）流式输出，逐字返回
- **返回类型**：`Flux<String>`（`text/event-stream`）

#### 思考流式对话接口

- **接口地址**：`GET /chat/stream-thinking`
- **请求头**：`Authorization: <token>`
- **请求参数**：`message`（可选，默认值："分析一下合同纠纷的常见类型"）
- **响应方式**：SSE 流式输出，返回包含 `<think>...</think>` 标签的原始内容
- **返回类型**：`Flux<String>`（`text/event-stream`）
- **说明**：前端会实时解析 `<think>` 标签，将思考过程和最终回答分别展示

### 4.4 前端页面

项目内置了完整的前端单页应用（`static/index.html`），无需额外前端工程，启动后直接访问 `http://localhost:8080` 即可使用。

#### 功能特性

- **登录/注册页面**：渐变背景 + 表单切换动画
- **AI 对话界面**：类 ChatGPT 的气泡式对话 UI
- **三种对话模式一键切换**：
  - 🧠 思考流式：展示 AI 思考过程（可折叠） + 最终结果
  - 📝 流式对话：逐字流式输出 AI 回复
  - 💬 同步对话：等待完整回复后展示
- **快捷提问按钮**：法律体系框架、合同纠纷分析、劳动仲裁流程、知识产权侵权
- **Token 自动管理**：登录后自动存储 Token，刷新页面自动验证
- **流式中断**：支持中途停止 AI 回复

### 4.5 模型配置

通过 `application.yml` 进行参数配置：

| 配置项 | 值 | 说明 |
|--------|------|------|
| `server.port` | 8080 | 应用监听端口 |
| `spring.ai.ollama.base-url` | http://localhost:11434 | Ollama 服务地址 |
| `spring.ai.ollama.chat.model` | qwen3.6:27b | 使用的模型名称 |
| `spring.ai.ollama.chat.options.temperature` | 0.7 | 生成温度，控制输出随机性 |
| `spring.ai.ollama.chat.options.num-ctx` | 4096 | 上下文窗口大小（token 数） |
| `spring.data.redis.host` | localhost | Redis 服务地址 |
| `spring.data.redis.port` | 6379 | Redis 服务端口 |
| `spring.data.redis.database` | 0 | Redis 数据库编号 |

## 五、快速启动

### 环境要求

- JDK 21+
- Redis 服务（默认 localhost:6379）
- Ollama 服务（默认 localhost:11434）
- Maven 3.8+

### 启动步骤

1. **启动 Redis 服务**

   ```bash
   # macOS
   brew services start redis

   # Linux
   sudo systemctl start redis

   # Docker
   docker run -d -p 6379:6379 redis
   ```

2. **启动 Ollama 服务并拉取模型**

   ```bash
   ollama pull qwen3.6:27b
   ollama serve
   ```

3. **启动应用**

   ```bash
   # 方式一：IDE 中直接运行 Main.java

   # 方式二：Maven 命令
   mvn spring-boot:run
   ```

4. **访问前端页面**

   打开浏览器访问：`http://localhost:8080`

5. **使用流程**
   - 先注册一个账号
   - 使用账号密码登录
   - 选择对话模式，输入法律问题开始对话

### API 测试（curl）

```bash
# 1. 注册
curl -X POST "http://localhost:8080/user/register" \
  -d "username=admin&password=123456&nickname=管理员"

# 2. 登录（返回Token）
curl -X POST "http://localhost:8080/user/login" \
  -d "username=admin&password=123456"

# 3. AI对话（替换<token>为登录返回的token值）
curl "http://localhost:8080/chat/ask?message=什么是合同法" \
  -H "Authorization: <token>"

# 4. 流式对话
curl "http://localhost:8080/chat/stream?message=请介绍中国法律体系" \
  -H "Authorization: <token>"

# 5. 思考流式对话
curl "http://localhost:8080/chat/stream-thinking?message=分析合同纠纷" \
  -H "Authorization: <token>"
```

## 六、统一响应格式

所有 JSON 接口均使用统一响应格式：

```json
{
  "code": 200,       // 状态码：200成功，400参数错误，401未登录/Token过期，500系统错误
  "message": "...",  // 提示信息
  "data": null       // 响应数据（可为null）
}
```

## 七、注意事项

1. **模型名称**：`application.yml` 中的 `model` 值需与 `ollama list` 输出的模型名称完全一致
2. **Redis 必须启动**：项目依赖 Redis 存储 Token 和用户信息，未启动 Redis 将无法运行
3. **思考模式**：Qwen3 模型支持自带思考功能，输出中包含 `<think>...</think>` 标签，前端会自动解析展示
4. **Token 有效期**：Token 默认 24 小时过期，每次有效请求会自动刷新过期时间
5. **跨域**：已配置允许所有来源跨域访问，生产环境建议限制 `allowedOriginPatterns`
