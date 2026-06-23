# LawAgent - 法律智能助手（微服务架构）

## 一、项目简介

LawAgent 是一个基于 **Spring Cloud + Spring AI** 构建的法律智能助手系统，采用微服务架构设计，提供法律领域的智能对话能力。系统支持**本地 Ollama 大模型**和**云端 API（DeepSeek/OpenAI/通义千问等）**双通道接入，同时具备同步问答、SSE 流式输出、思考过程展示三种交互模式。

系统通过 **Spring Cloud Gateway 网关统一鉴权**，替代了原有的 AOP 切面方案，实现了更加标准化的微服务认证体系。

## 二、系统架构

### 2.1 模块划分

```
LawAgent/                                 # 父工程（POM聚合）
├── law-common/                           # 公共模块 - 共享实体、常量、工具类
├── law-gateway/                          # API网关 - 路由转发、全局Token鉴权、前端页面
├── law-user/                             # 用户服务 - 注册、登录、用户信息管理
├── law-chat/                             # 本地AI对话服务 - 基于 Ollama 本地模型
└── law-ai-cloud/                         # 联网AI对话服务 - 基于 DeepSeek/OpenAI 等云端API
```

### 2.2 详细目录结构

```
LawAgent/
├── pom.xml                                              # 父POM（统一版本管理）
│
├── law-common/                                          # 公共模块
│   ├── pom.xml
│   └── src/main/java/org/example/
│       ├── common/
│       │   ├── Constants.java                           # 系统常量（Token前缀、过期时间等）
│       │   └── Result.java                              # 统一API响应封装
│       └── entity/
│           └── User.java                                # 用户实体
│
├── law-gateway/                                         # API网关（端口：8080）
│   ├── pom.xml
│   └── src/main/
│       ├── java/org/example/gateway/
│       │   ├── GatewayApplication.java                  # 网关启动类
│       │   ├── config/
│       │   │   └── CorsConfig.java                      # 跨域配置（Reactive WebFlux版）
│       │   └── filter/
│       │       └── AuthGlobalFilter.java                # 全局Token认证过滤器
│       └── resources/
│           ├── application.yml                          # 路由规则、Redis配置
│           └── static/
│               └── index.html                           # 前端单页应用
│
├── law-user/                                            # 用户服务（端口：8081）
│   ├── pom.xml
│   └── src/main/
│       ├── java/org/example/user/
│       │   ├── UserApplication.java                     # 用户服务启动类
│       │   ├── config/
│       │   │   └── RedisConfig.java                     # Redis序列化配置
│       │   ├── controller/
│       │   │   └── UserController.java                  # 用户认证控制器
│       │   └── service/
│       │       ├── RedisService.java                    # Redis操作封装
│       │       └── UserService.java                     # 用户业务逻辑
│       └── resources/
│           └── application.yml                          # 服务端口、Nacos、Redis配置
│
├── law-chat/                                            # 本地AI对话服务（端口：8082）
│   ├── pom.xml
│   └── src/main/
│       ├── java/org/example/chat/
│       │   ├── ChatApplication.java                     # 本地AI服务启动类
│       │   └── controller/
│       │       └── ChatController.java                  # 本地AI对话控制器
│       └── resources/
│           └── application.yml                          # Ollama模型配置
│
└── law-ai-cloud/                                        # 联网AI对话服务（端口：8083）
    ├── pom.xml
    └── src/main/
        ├── java/org/example/aicloud/
        │   ├── AiCloudApplication.java                  # 联网AI服务启动类
        │   └── controller/
        │       └── CloudChatController.java             # 联网AI对话控制器
        └── resources/
            └── application.yml                          # API Key、模型配置
```

### 2.3 架构设计图

```
                        ┌──────────────────────────────────────────────────────────────┐
                        │                    law-gateway (8080)                         │
                        │                                                              │
     浏览器 ──────────▶│  index.html (前端SPA)                                        │
                        │       │                                                      │
                        │       ▼                                                      │
                        │  AuthGlobalFilter (全局Token鉴权)                             │
                        │       │                                                      │
                        │       ├── /user/**  ──────▶  law-user (8081)                 │
                        │       │                        ├── 注册/登录/登出              │
                        │       │                        └── Redis Token管理            │
                        │       │                                                      │
                        │       ├── /chat/**  ──────▶  law-chat (8082)                 │
                        │       │                        ├── Ollama本地模型             │
                        │       │                        └── qwen3.6:27b               │
                        │       │                                                      │
                        │       └── /ai/**   ──────▶  law-ai-cloud (8083)             │
                        │                                ├── DeepSeek API              │
                        │                                ├── OpenAI API                │
                        │                                └── 通义千问 API              │
                        └──────────────────────────────────────────────────────────────┘
                                                    │
                                                    ▼
                                          Nacos (8848) 服务注册发现
```

### 2.4 核心交互流程

```
┌─────────────────────────────────────────────────────────────────────────────────────┐
│ 登录认证流程                                                                         │
│                                                                                     │
│ 前端 → Gateway → /user/login（白名单放行）→ law-user → Redis存储Token → 返回Token     │
└─────────────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────────────┐
│ AI对话流程（需登录）                                                                  │
│                                                                                     │
│ 前端请求(Header携带Token)                                                            │
│   → Gateway: AuthGlobalFilter                                                       │
│   → Redis验证Token有效性 & 刷新过期时间                                               │
│   → 通过Header(X-User-Name)传递用户信息给下游                                        │
│   → 路由到 law-chat(本地) 或 law-ai-cloud(联网)                                      │
│   → ChatClient (Spring AI) → AI模型                                                 │
│   → SSE流式响应（逐字返回）                                                          │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

## 三、技术栈

| 类别 | 技术 | 版本 | 说明 |
|------|------|------|------|
| 编程语言 | Java | 21 | LTS 版本 |
| 基础框架 | Spring Boot | 3.3.5 | 应用开发框架 |
| 微服务框架 | Spring Cloud | 2023.0.3 | 微服务治理 |
| 注册中心 | Spring Cloud Alibaba Nacos | 2023.0.1.2 | 服务注册与发现 |
| API网关 | Spring Cloud Gateway | - | 路由转发、全局鉴权（基于WebFlux） |
| 负载均衡 | Spring Cloud LoadBalancer | - | 客户端负载均衡 |
| AI框架 | Spring AI | 1.0.0 | AI模型统一接入层 |
| 本地模型 | Ollama + Qwen3 (27B) | - | 本地大模型推理 |
| 云端模型 | DeepSeek / OpenAI / 通义千问 | - | OpenAI兼容协议接入 |
| 缓存 | Redis | - | Token存储与用户信息 |
| 构建工具 | Apache Maven | - | 多模块聚合构建 |
| 工具库 | Lombok | - | 简化Java代码 |
| 响应式 | Project Reactor | - | Flux流式数据支持 |
| 序列化 | Jackson | - | JSON处理 |

## 四、模块详细说明

### 4.1 law-common（公共模块）

提供所有微服务共享的基础组件，不可独立启动。

| 类 | 说明 |
|----|------|
| `Constants` | 系统常量：Token Key前缀(`law_agent:token:`)、用户Key前缀(`law_agent:user:`)、过期时间(24h)、Header名 |
| `Result<T>` | 统一API响应封装：code + message + data |
| `User` | 用户实体：username、password、nickname |

### 4.2 law-gateway（API网关）

系统唯一入口，端口 **8080**，职责如下：

| 功能 | 实现 |
|------|------|
| 路由转发 | `/user/**` → law-user, `/chat/**` → law-chat, `/ai/**` → law-ai-cloud |
| 全局鉴权 | `AuthGlobalFilter` - 基于Redis的Token验证，白名单：`/user/login`、`/user/register` |
| 用户传递 | Token验证通过后，通过 `X-User-Name` Header将用户名传递给下游服务 |
| Token续期 | 每次有效请求自动刷新Token过期时间（24小时滑动窗口） |
| 跨域处理 | `CorsConfig` - 允许所有来源跨域访问 |
| 静态资源 | 托管前端SPA页面（`/static/index.html`） |

**鉴权白名单规则：**
- `/user/login`、`/user/register` → 直接放行
- 静态资源（`.html`、`.css`、`.js`、`.ico`、`/static/`） → 直接放行
- 其他所有请求 → 必须携带有效Token

### 4.3 law-user（用户服务）

端口 **8081**，提供用户认证相关功能。

| 接口 | 方法 | 说明 |
|------|------|------|
| `/user/register` | POST | 用户注册（用户名+密码+昵称） |
| `/user/login` | POST | 用户登录，返回UUID Token |
| `/user/logout` | POST | 用户登出，删除Redis中的Token |
| `/user/info` | GET | 获取当前登录用户信息 |
| `/user/verify` | GET | 验证Token有效性 |

**Token存储规则：**

| Redis Key | Value | 过期时间 |
|-----------|-------|---------|
| `law_agent:token:<token值>` | 用户名(String) | 24小时（滑动续期） |
| `law_agent:user:<用户名>` | 用户对象(JSON) | 永不过期 |

### 4.4 law-chat（本地AI对话服务）

端口 **8082**，基于本地 Ollama 服务调用 Qwen3 模型。

| 接口 | 方法 | 响应方式 | 说明 |
|------|------|---------|------|
| `/chat/ask` | GET | 同步JSON | 阻塞等待完整回答 |
| `/chat/stream` | GET | SSE流 | 逐字流式输出 |
| `/chat/stream-thinking` | GET | SSE流 | 包含`<think>`标签的思考过程 + 正式回答 |

**模型配置：**
- Ollama地址：`http://localhost:11434`
- 模型名称：`qwen3.6:27b`
- 温度：`0.7`
- 上下文长度：`4096`

### 4.5 law-ai-cloud（联网AI对话服务）

端口 **8083**，通过 OpenAI 兼容协议接入云端大模型。

| 接口 | 方法 | 响应方式 | 说明 |
|------|------|---------|------|
| `/ai/ask` | GET | 同步JSON | 阻塞等待完整回答 |
| `/ai/stream` | GET | SSE流 | 逐字流式输出 |
| `/ai/stream-thinking` | GET | SSE流 | 支持DeepSeek-R1等模型的思考过程 |

**支持的云端模型服务商：**

| 服务商 | base-url | 模型名称示例 |
|--------|----------|------------|
| DeepSeek | `https://api.deepseek.com` | `deepseek-chat` / `deepseek-reasoner` |
| OpenAI | `https://api.openai.com` | `gpt-4o` / `gpt-4o-mini` |
| 通义千问 | `https://dashscope.aliyuncs.com/compatible-mode` | `qwen-plus` / `qwen-max` |
| 硅基流动 | `https://api.siliconflow.cn` | `deepseek-ai/DeepSeek-V3` |
| 月之暗面 | `https://api.moonshot.cn` | `moonshot-v1-8k` |

**配置方式（环境变量优先）：**
```yaml
spring.ai.openai:
  api-key: ${AI_API_KEY:sk-xxx}
  base-url: ${AI_BASE_URL:https://api.deepseek.com}
  chat.options:
    model: ${AI_MODEL:deepseek-chat}
    temperature: 0.7
    stream-usage: false   # 必须设为false，部分服务商不支持stream_options参数
```

### 4.6 前端页面

内置于 `law-gateway` 模块的完整单页应用，启动后访问 `http://localhost:8080` 即可使用。

**功能特性：**
- 登录/注册页面：渐变背景 + 表单切换动画
- AI对话界面：类 ChatGPT 的气泡式对话 UI
- **五种对话模式一键切换：**
  - 🧠 思考流式（本地）：Ollama模型的思考过程 + 正式回答
  - 📝 流式对话（本地）：逐字流式输出
  - 💬 同步对话（本地）：等待完整回复
  - 🌐 联网思考：云端模型(如DeepSeek-R1)的思考 + 正式回答
  - ⚡ 联网流式：云端模型逐字流式输出
- Markdown渲染：支持标题、列表、代码高亮、步骤格式化
- 流式中断：支持中途停止 AI 回复
- Token自动管理：登录后自动存储，刷新页面自动验证

## 五、快速启动

### 环境要求

| 组件 | 要求 | 说明 |
|------|------|------|
| JDK | 21+ | 必须 |
| Maven | 3.8+ | 必须 |
| Redis | 6.0+ | 必须（Token存储） |
| Nacos | 2.x | 必须（服务注册发现） |
| Ollama | - | 可选（使用本地模型时需要） |
| 云端API Key | - | 可选（使用联网AI时需要） |

### 启动步骤

#### 1. 启动基础设施

```bash
# 启动 Redis
redis-server

# 启动 Nacos（单机模式）
sh nacos/bin/startup.sh -m standalone
```

#### 2. 启动 Ollama（可选，使用本地模型时）

```bash
ollama pull qwen3.6:27b
ollama serve
```

#### 3. 启动微服务（按顺序）

```bash
# 启动用户服务（端口8081）
cd law-user && mvn spring-boot:run

# 启动本地AI对话服务（端口8082）
cd law-chat && mvn spring-boot:run

# 启动联网AI对话服务（端口8083）
cd law-ai-cloud && mvn spring-boot:run

# 启动API网关（端口8080，最后启动）
cd law-gateway && mvn spring-boot:run
```

或在IDE中分别启动各模块的 Application 类：
- `UserApplication` → 8081
- `ChatApplication` → 8082
- `AiCloudApplication` → 8083
- `GatewayApplication` → 8080

#### 4. 访问系统

打开浏览器访问：`http://localhost:8080`

### API 测试（curl）

```bash
# 1. 注册
curl -X POST "http://localhost:8080/user/register" \
  -d "username=admin&password=123456&nickname=管理员"

# 2. 登录（返回Token）
curl -X POST "http://localhost:8080/user/login" \
  -d "username=admin&password=123456"

# 3. 本地AI对话（替换<token>为登录返回的token值）
curl "http://localhost:8080/chat/ask?message=什么是合同法" \
  -H "Authorization: <token>"

# 4. 本地AI流式对话
curl "http://localhost:8080/chat/stream?message=请介绍中国法律体系" \
  -H "Authorization: <token>"

# 5. 联网AI流式对话
curl "http://localhost:8080/ai/stream?message=酒驾的法律后果" \
  -H "Authorization: <token>"

# 6. 联网AI思考流式对话
curl "http://localhost:8080/ai/stream-thinking?message=分析合同纠纷" \
  -H "Authorization: <token>"
```

## 六、与旧版架构的对比（重构说明）

### 6.1 架构变化

| 维度 | 旧版（单体应用） | 新版（微服务） |
|------|---------------|-------------|
| 架构模式 | 单体 Spring Boot 应用 | Spring Cloud 微服务集群 |
| 鉴权方式 | `@RequireLogin` 自定义注解 + AOP切面 | Gateway 全局过滤器 `AuthGlobalFilter` |
| Token验证 | 每个Controller方法前AOP拦截 | 网关统一验证，下游服务无需关心鉴权 |
| 用户传递 | AOP切面内部获取 | 网关通过 `X-User-Name` Header传递 |
| AI接入 | 仅本地Ollama | 本地Ollama + 云端API双通道 |
| 服务治理 | 无 | Nacos注册发现 + Gateway负载均衡 |
| 部署方式 | 单一JAR包 | 各服务独立部署、独立扩展 |
| 前端托管 | Spring Boot静态资源 | Gateway模块静态资源 |

### 6.2 重构内容

1. **拆分微服务模块**
   - 原 `Main.java` 单一启动类 → 4个独立服务各自的Application
   - 原 `ChatController` → `law-chat` 模块（本地AI）
   - 新增 `law-ai-cloud` 模块（联网AI）
   - 原 `UserController` + `UserService` → `law-user` 模块
   - 原 `Constants` + `Result` + `User` → `law-common` 公共模块

2. **鉴权方案升级**
   - 移除：`@RequireLogin` 注解、`RequireLoginAspect` 切面、`spring-boot-starter-aop` 依赖
   - 新增：`AuthGlobalFilter` 全局过滤器（基于 Reactive Redis 的响应式鉴权）
   - 优势：下游服务完全解耦鉴权逻辑，只需关注业务

3. **新增Spring Cloud基础设施**
   - Nacos 服务注册发现
   - Spring Cloud Gateway 路由转发
   - Spring Cloud LoadBalancer 负载均衡
   - Reactive Redis（网关使用响应式Redis客户端）

4. **新增联网AI能力**
   - `law-ai-cloud` 模块通过 OpenAI 兼容协议接入多家云端大模型
   - 支持 DeepSeek / OpenAI / 通义千问 / 硅基流动 / 月之暗面等
   - 通过环境变量灵活切换服务商

5. **前端增强**
   - 新增"联网思考"和"联网流式"两种对话模式
   - SSE解析器升级：正确处理多行SSE事件中的换行符保留
   - Markdown渲染增强：中文步骤格式自动识别、标题层级统一

## 七、端口与服务一览

| 服务 | 端口 | Spring应用名 | 说明 |
|------|------|-------------|------|
| Nacos | 8848 | - | 服务注册中心（外部组件） |
| Redis | 6379 | - | 缓存中间件（外部组件） |
| Ollama | 11434 | - | 本地模型服务（外部组件） |
| law-gateway | 8080 | law-gateway | API网关 + 前端页面 |
| law-user | 8081 | law-user | 用户认证服务 |
| law-chat | 8082 | law-chat | 本地AI对话服务 |
| law-ai-cloud | 8083 | law-ai-cloud | 联网AI对话服务 |

## 八、统一响应格式

所有 JSON 接口均使用统一响应格式：

```json
{
  "code": 200,       // 状态码：200成功，400参数错误，401未登录/Token过期，500系统错误
  "message": "...",  // 提示信息
  "data": null       // 响应数据（可为null）
}
```

## 九、注意事项

1. **启动顺序**：先启动 Nacos + Redis → 再启动各业务服务 → 最后启动 Gateway
2. **Nacos必须运行**：所有微服务依赖 Nacos 进行服务注册与发现，Gateway 的 `lb://` 路由需要它
3. **Redis必须运行**：Gateway鉴权和User服务都依赖Redis，未启动将无法正常工作
4. **模型名称一致性**：`law-chat` 的模型名需与 `ollama list` 输出一致；`law-ai-cloud` 的模型名需与对应服务商的要求一致
5. **stream-usage配置**：`law-ai-cloud` 必须设置 `stream-usage: false`，否则部分服务商（如DashScope）会返回400错误
6. **Token有效期**：24小时滑动过期，每次有效请求自动续期
7. **跨域配置**：Gateway已配置允许所有来源，生产环境建议限制 `allowedOriginPatterns`
8. **API Key安全**：建议通过环境变量 `AI_API_KEY`、`AI_BASE_URL`、`AI_MODEL` 配置，避免硬编码
