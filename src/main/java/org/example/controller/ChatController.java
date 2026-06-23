package org.example.controller;

import lombok.extern.slf4j.Slf4j;
import org.example.annotation.RequireLogin;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * AI 对话控制器
 * 所有AI接口均需登录后才能访问（@RequireLogin）
 */
@Slf4j
@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatClient chatClient;

    public ChatController(ChatModel chatModel) {
        this.chatClient = ChatClient.builder(chatModel).build();
    }

    /**
     * 接口1：普通对话（同步阻塞，返回完整结果）
     * 需要登录验证
     * GET /chat/ask?message=你好
     */
    @RequireLogin
    @GetMapping("/ask")
    public String ask(@RequestParam(value = "message", defaultValue = "你好，请介绍一下你自己") String message) {
        log.info("同步对话请求：{}", message);
        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }

    /**
     * 接口2：流式对话（SSE流式返回，逐字输出）
     * 需要登录验证
     * GET /chat/stream?message=请写一首关于法律的诗
     */
    @RequireLogin
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream(@RequestParam(value = "message", defaultValue = "请介绍一下中国法律体系") String message) {
        log.info("流式对话请求：{}", message);
        return chatClient.prompt()
                .user(message)
                .stream()
                .content();
    }

    /**
     * 接口3：思考+结果流式输出
     * 需要登录验证
     * GET /chat/stream-thinking?message=分析一下合同纠纷的常见类型
     *
     * 返回原始流式内容，前端负责解析 .../AFP96 标签来区分思考过程和最终结果
     * qwen3模型启用思考模式后，回复中包含 <arg_key>.../AFP96 标签
     */
    @RequireLogin
    @GetMapping(value = "/stream-thinking", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamWithThinking(@RequestParam(value = "message", defaultValue = "分析一下合同纠纷的常见类型") String message) {
        log.info("思考流式对话请求：{}", message);
        return chatClient.prompt()
                .user(message)
                .stream()
                .content();
    }
}
