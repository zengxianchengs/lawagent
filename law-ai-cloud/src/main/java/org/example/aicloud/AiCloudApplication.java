package org.example.aicloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 联网AI对话服务启动类
 * 通过API Key访问云端大模型（OpenAI/DeepSeek/通义千问等兼容OpenAI协议的模型）
 */
@SpringBootApplication
@EnableDiscoveryClient
public class AiCloudApplication {
    public static void main(String[] args) {
        SpringApplication.run(AiCloudApplication.class, args);
    }
}
