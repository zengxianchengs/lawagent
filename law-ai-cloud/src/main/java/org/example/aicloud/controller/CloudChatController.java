package org.example.aicloud.controller;

import lombok.extern.slf4j.Slf4j;
import org.example.common.Constants;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 联网AI对话控制器
 *
 * 通过API Key访问云端大模型，支持：
 * - OpenAI (GPT-4o / GPT-4o-mini 等)
 * - DeepSeek (deepseek-chat / deepseek-reasoner 等)
 * - 通义千问 (qwen-plus / qwen-turbo 等，需配置DashScope兼容端点)
 * - 任何兼容OpenAI协议的API
 *
 * 路由前缀：/ai/**（区别于本地Ollama的 /chat/**）
 */
@Slf4j
@RestController
@RequestMapping("/ai")
public class CloudChatController {

    private final ChatClient chatClient;

    // <think> 标签常量（DeepSeek-R1等模型支持思考过程）
    private static final String THINK_START = "<think>";
    private static final String THINK_END = "</think>";

    public CloudChatController(ChatModel chatModel) {
        this.chatClient = ChatClient.builder(chatModel).build();
    }

    /**
     * 接口1：普通对话（同步阻塞，返回完整结果）
     * GET /ai/ask?message=你好
     */
    @GetMapping("/ask")
    public String ask(@RequestParam(value = "message", defaultValue = "你好，请介绍一下你自己") String message,
                      HttpServletRequest request) {
        String user = request.getHeader(Constants.HEADER_USER);
        log.info("[联网AI] 同步对话请求，用户：{}，消息：{}", user, message);
        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }

    /**
     * 接口2：流式对话（SSE流式返回，逐字输出）
     * GET /ai/stream?message=请写一首关于法律的诗
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream(@RequestParam(value = "message", defaultValue = "请介绍一下中国法律体系") String message,
                               HttpServletRequest request) {
        String user = request.getHeader(Constants.HEADER_USER);
        log.info("[联网AI] 流式对话请求，用户：{}，消息：{}", user, message);
        return chatClient.prompt()
                .user(message)
                .stream()
                .content()
                .doOnError(error -> log.error("[联网AI] 流式对话异常：{}", error.getMessage()))
                .onErrorResume(error -> Flux.empty());
    }

    /**
     * 接口3：思考+结果流式输出（适用于DeepSeek-R1等支持思考的模型）
     * GET /ai/stream-thinking?message=分析一下合同纠纷的常见类型
     *
     * 流式返回原始内容（包含 <think>...</think> 标签），前端实时解析并分别展示思考和结果
     * 后端通过日志实时打印每个token，区分【思考】和【回答】两个阶段
     */
    @GetMapping(value = "/stream-thinking", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamWithThinking(@RequestParam(value = "message", defaultValue = "分析一下合同纠纷的常见类型") String message,
                                           HttpServletRequest request) {
        String user = request.getHeader(Constants.HEADER_USER);
        log.info("\n========== [联网AI] 思考流式对话开始 ==========");
        log.info("用户：{}，提问：{}", user, message);

        AtomicBoolean inThinking = new AtomicBoolean(false);
        AtomicBoolean thinkingStarted = new AtomicBoolean(false);
        AtomicBoolean contentStarted = new AtomicBoolean(false);
        AtomicReference<String> buffer = new AtomicReference<>("");

        return chatClient.prompt()
                .user(message)
                .stream()
                .content()
                .doOnNext(token -> {
                    String currentBuffer = buffer.get() + token;
                    buffer.set(currentBuffer);

                    // 检测 <think> 开始标签
                    if (!thinkingStarted.get() && currentBuffer.contains(THINK_START)) {
                        thinkingStarted.set(true);
                        inThinking.set(true);
                        log.info("\n--- \uD83E\uDDE0 【思考过程】开始 ---");
                        String afterTag = currentBuffer.substring(currentBuffer.indexOf(THINK_START) + THINK_START.length());
                        if (!afterTag.isEmpty()) {
                            System.out.print(afterTag);
                        }
                        buffer.set("");
                        return;
                    }

                    // 检测 </think> 结束标签
                    if (inThinking.get() && currentBuffer.contains(THINK_END)) {
                        String beforeTag = currentBuffer.substring(0, currentBuffer.indexOf(THINK_END));
                        if (!beforeTag.isEmpty()) {
                            System.out.print(beforeTag);
                        }
                        inThinking.set(false);
                        log.info("\n--- \uD83E\uDDE0 【思考过程】结束 ---");
                        log.info("\n--- \u2705 【正式回答】开始 ---");
                        contentStarted.set(true);
                        String afterTag = currentBuffer.substring(currentBuffer.indexOf(THINK_END) + THINK_END.length());
                        if (!afterTag.isEmpty()) {
                            System.out.print(afterTag);
                        }
                        buffer.set("");
                        return;
                    }

                    // 正常输出
                    if (inThinking.get()) {
                        System.out.print(token);
                        buffer.set("");
                    } else if (thinkingStarted.get() && !inThinking.get()) {
                        if (!contentStarted.get()) {
                            contentStarted.set(true);
                            log.info("\n--- \u2705 【正式回答】开始 ---");
                        }
                        System.out.print(token);
                        buffer.set("");
                    } else {
                        if (!contentStarted.get()) {
                            contentStarted.set(true);
                            log.info("\n--- \u2705 【正式回答】开始（无思考过程）---");
                        }
                        System.out.print(token);
                        buffer.set("");
                    }
                })
                .doOnComplete(() -> {
                    System.out.println();
                    log.info("--- \u2705 【正式回答】结束 ---");
                    log.info("========== [联网AI] 思考流式对话结束 ==========\n");
                })
                .doOnError(error -> {
                    log.error("\n========== [联网AI] 流式对话异常 ==========");
                    log.error("错误信息：{}", error.getMessage());
                })
                .onErrorResume(error -> Flux.empty());
    }
}
