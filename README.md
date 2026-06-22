# LawAgent - 法律智能助手

## 一、项目简介

LawAgent 是一个基于 Spring Boot + Spring AI 构建的法律智能助手项目，通过集成本地 Ollama 大语言模型服务，提供法律领域的智能对话能力。项目目前以 Qwen3（通义千问3）作为底层 AI 模型，支持同步问答与 SSE 流式输出两种交互模式，能够为用户提供法律咨询、法律知识科普等智能服务。

## 二、项目架构

```
LawAgent
├── src/main/java/org/example/
│   ├── Main.java                          # Spring Boot 启动类
│   └── controller/
│       └── ChatController.java            # AI 对话控制器
├── src/main/resources/
│   └── application.yml                    # 应用配置文件
├── src/test/java/                         # 测试代码目录
├── pom.xml                                # Maven 构建配置
└── README.md                              # 项目说明文档
```

### 架构说明

项目采用经典的三层架构思路，当前阶段聚焦于 AI 对话核心能力的搭建：

- **启动层**：`Main.java` 作为 Spring Boot 应用入口，负责引导应用启动与自动配置
- **控制层**：`ChatController` 封装 AI 对话接口，通过 Spring AI 的 `ChatClient` 与 Ollama 模型交互
- **配置层**：`application.yml` 集中管理应用端口、Ollama 服务地址、模型参数等配置

### 核心交互流程

```
用户请求 → ChatController → ChatClient (Spring AI) → Ollama 本地服务 → Qwen3 模型 → 响应返回
```

## 三、项目技术栈

| 类别 | 技术 | 版本 | 说明 |
|------|------|------|------|
| 编程语言 | Java | 21 | 项目运行环境 |
| 基础框架 | Spring Boot | 3.3.5 | 应用框架，提供自动配置与 Web 能力 |
| AI 框架 | Spring AI | 1.0.0 | AI 模型接入抽象层，统一模型调用接口 |
| AI 运行时 | Ollama | - | 本地大模型服务，负责模型加载与推理 |
| AI 模型 | Qwen3 (qwen3.6:27b) | - | 通义千问3系列，27B 参数量模型 |
| 构建工具 | Apache Maven | - | 依赖管理与项目构建 |
| 工具库 | Lombok | - | 减少样板代码（日志、getter/setter 等） |
| 响应式 | Reactor | - | 提供 Flux 流式数据支持 |

### 核心依赖

- `spring-boot-starter-web`：提供 RESTful Web 服务能力
- `spring-ai-starter-model-ollama`：Spring AI 的 Ollama 集成启动器，封装模型调用逻辑
- `lombok`：编译期代码生成，简化 Java 开发
- `spring-boot-starter-test`：测试框架支持

## 四、功能模块

### 4.1 AI 对话模块

项目当前的核心模块，提供两种对话交互方式：

#### 同步对话接口

- **接口地址**：`GET /chat/ask`
- **请求参数**：`message`（可选，默认值："你好，请介绍一下你自己"）
- **响应方式**：同步阻塞，等待模型生成完整内容后一次性返回
- **返回类型**：`String`
- **测试示例**：`http://localhost:8080/chat/ask?message=你好`

#### 流式对话接口

- **接口地址**：`GET /chat/stream`
- **请求参数**：`message`（可选，默认值："请介绍一下中国法律体系"）
- **响应方式**：SSE（Server-Sent Events）流式输出，逐字返回模型生成内容
- **返回类型**：`Flux<String>`（`text/event-stream`）
- **测试示例**：`http://localhost:8080/chat/stream?message=请写一首关于法律的诗`

### 4.2 模型配置

通过 `application.yml` 进行模型参数配置：

| 配置项 | 值 | 说明 |
|--------|------|------|
| `server.port` | 8080 | 应用监听端口 |
| `spring.ai.ollama.base-url` | http://localhost:11434 | Ollama 服务地址 |
| `spring.ai.ollama.chat.model` | qwen3.6:27b | 使用的模型名称（需与 `ollama list` 输出一致） |
| `spring.ai.ollama.chat.options.temperature` | 0.7 | 生成温度，控制输出随机性 |
| `spring.ai.ollama.chat.options.num-ctx` | 4096 | 上下文窗口大小（token 数） |

### 4.3 快速启动

1. **启动 Ollama 服务**：确保本地已安装 Ollama 并拉取 `qwen3.6:27b` 模型
   ```bash
   ollama pull qwen3.6:27b
   ollama serve
   ```

2. **启动应用**：运行 `Main.java` 或使用 Maven 命令
   ```bash
   mvn spring-boot:run
   ```

3. **验证服务**：访问 `http://localhost:8080/chat/ask?message=你好` 测试对话功能
