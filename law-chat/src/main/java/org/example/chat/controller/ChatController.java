package org.example.chat.controller;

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

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * AI 对话控制器
 * 
 * 微服务架构下，鉴权由网关统一处理，
 * 此服务不再需要 @RequireLogin 注解和 AOP 切面
 * 网关验证通过后会通过 X-User-Name 传递用户信息
 */
@Slf4j
@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatClient chatClient;

    // <think> 标签常量
    private static final String THINK_START = "<think>";
    private static final String THINK_END = "</think>";

    public ChatController(ChatModel chatModel) {
        this.chatClient = ChatClient.builder(chatModel).build();
    }

    /**
     * 接口1：普通对话（同步阻塞，返回完整结果）
     * GET /chat/ask?message=你好
     */
    @GetMapping("/ask")
    public String ask(@RequestParam(value = "message", defaultValue = "你好，请介绍一下你自己") String message,
                      HttpServletRequest request) {
        String user = request.getHeader(Constants.HEADER_USER);
        log.info("同步对话请求，用户：{}，消息：{}", user, message);
        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }

    /**
     * 接口2：流式对话（SSE流式返回，逐字输出）
     * GET /chat/stream?message=请写一首关于法律的诗
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream(@RequestParam(value = "message", defaultValue = "请介绍一下中国法律体系") String message,
                               HttpServletRequest request) {
        String user = request.getHeader(Constants.HEADER_USER);
        log.info("流式对话请求，用户：{}，消息：{}", user, message);
        return chatClient.prompt()
                .user(message)
                .stream()
                .content();
    }

    /**
     * 接口3：思考+结果流式输出
     * GET /chat/stream-thinking?message=分析一下合同纠纷的常见类型
     *
     * 流式返回原始内容（包含 <think>...</think> 标签），前端实时解析并分别展示思考和结果
     * 后端通过日志实时打印每个token，区分【思考】和【回答】两个阶段
     */
    @GetMapping(value = "/stream-thinking", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamWithThinking(@RequestParam(value = "message", defaultValue = "分析一下合同纠纷的常见类型") String message,
                                           HttpServletRequest request) {
        String user = request.getHeader(Constants.HEADER_USER);
        log.info("\n========== 思考流式对话开始 ==========");
        log.info("用户：{}，提问：{}", user, message);

        // 使用原子变量在流式回调中追踪状态
        AtomicBoolean inThinking = new AtomicBoolean(false);
        AtomicBoolean thinkingStarted = new AtomicBoolean(false);
        AtomicBoolean contentStarted = new AtomicBoolean(false);
        AtomicReference<String> buffer = new AtomicReference<>("");

        return chatClient.prompt()
                .user(message)
                .stream()
                .content()
                .doOnNext(token -> {
                    // 将token累加到缓冲区用于标签检测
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
                    log.info("========== 思考流式对话结束 ==========\n");
                })
                .doOnError(error -> {
                    log.error("\n========== 流式对话异常 ==========");
                    log.error("错误信息：{}", error.getMessage());
                });
    }
}
