package org.example.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * AI 对话测试接口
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
     * 测试地址：GET http://localhost:8080/chat/ask?message=你好
     */
    @GetMapping("/ask")
    public String ask(@RequestParam(value = "message", defaultValue = "你好，请介绍一下你自己") String message) {
              //将模型思考日志打印出来
        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }

    /**
     * 接口2：流式对话（SSE 流式返回，逐字输出）
     * 测试地址：GET http://localhost:8080/chat/stream?message=请写一首关于法律的诗
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream(@RequestParam(value = "message", defaultValue = "请介绍一下中国法律体系") String message) {
        log.info("stream: {}", message);
        return chatClient.prompt()
                .user(message)
                .stream()
                .content();
    }
}
