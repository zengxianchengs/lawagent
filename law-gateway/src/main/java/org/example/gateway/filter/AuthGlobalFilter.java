package org.example.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.example.common.Constants;
import org.example.common.Result;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * 全局认证过滤器
 * 在网关层统一验证Token，无需每个微服务单独做鉴权
 * 验证通过后将用户名通过Header传递给下游服务
 */
@Slf4j
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 白名单路径 - 无需登录即可访问
     */
    private static final List<String> WHITE_LIST = List.of(
            "/user/login",
            "/user/register"
    );

    public AuthGlobalFilter(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 白名单路径直接放行
        for (String whitePath : WHITE_LIST) {
            if (path.contains(whitePath)) {
                return chain.filter(exchange);
            }
        }

        // 静态资源直接放行
        if (path.equals("/") || path.endsWith(".html") || path.endsWith(".css")
                || path.endsWith(".js") || path.endsWith(".ico") || path.startsWith("/static/")) {
            return chain.filter(exchange);
        }

        // 获取Token
        String token = request.getHeaders().getFirst(Constants.TOKEN_HEADER);
        if (token == null || token.isBlank()) {
            log.warn("请求缺少Token，路径：{}", path);
            return unauthorizedResponse(exchange, "请先登录");
        }

        // 在Redis中验证Token
        String tokenKey = Constants.TOKEN_PREFIX + token;
        return redisTemplate.opsForValue().get(tokenKey)
                .flatMap(username -> {
                    // Token有效，刷新过期时间
                    return redisTemplate.expire(tokenKey, Duration.ofSeconds(Constants.TOKEN_EXPIRE_SECONDS))
                            .then(Mono.defer(() -> {
                                // 将用户名通过Header传递给下游服务
                                ServerHttpRequest newRequest = request.mutate()
                                        .header(Constants.HEADER_USER, username)
                                        .build();
                                ServerWebExchange newExchange = exchange.mutate()
                                        .request(newRequest)
                                        .build();
                                log.debug("Token验证通过，用户：{}，路径：{}", username, path);
                                return chain.filter(newExchange);
                            }));
                })
                .switchIfEmpty(Mono.defer(() -> {
                    log.warn("Token无效或已过期，路径：{}", path);
                    return unauthorizedResponse(exchange, "登录已过期，请重新登录");
                }));
    }

    /**
     * 返回401未授权响应
     */
    private Mono<Void> unauthorizedResponse(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        Result<Void> result = Result.unauthorized(message);
        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(result);
        } catch (JsonProcessingException e) {
            bytes = ("{\"code\":401,\"message\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8);
        }

        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100; // 高优先级，在其他过滤器之前执行
    }
}
