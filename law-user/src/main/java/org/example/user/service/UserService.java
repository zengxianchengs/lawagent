package org.example.user.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.common.Constants;
import org.example.common.Result;
import org.example.entity.User;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 用户业务逻辑服务
 * 使用Redis存储用户信息和Token
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final RedisService redisService;

    /**
     * 用户注册
     */
    public Result<Void> register(String username, String password, String nickname) {
        if (username == null || username.isBlank()) {
            return Result.error(400, "用户名不能为空");
        }
        if (password == null || password.isBlank()) {
            return Result.error(400, "密码不能为空");
        }

        String userKey = Constants.USER_PREFIX + username;
        if (redisService.hasKey(userKey)) {
            return Result.error(400, "用户名已存在");
        }

        User user = new User(username, password, nickname != null ? nickname : username);
        redisService.set(userKey, user);
        log.info("用户注册成功：{}", username);
        return Result.success("注册成功", null);
    }

    /**
     * 用户登录
     */
    public Result<String> login(String username, String password) {
        if (username == null || username.isBlank()) {
            return Result.error(400, "用户名不能为空");
        }
        if (password == null || password.isBlank()) {
            return Result.error(400, "密码不能为空");
        }

        String userKey = Constants.USER_PREFIX + username;
        Object userObj = redisService.get(userKey);

        if (userObj == null) {
            return Result.error(400, "用户不存在");
        }

        User user;
        try {
            if (userObj instanceof java.util.Map) {
                java.util.Map<String, Object> map = (java.util.Map<String, Object>) userObj;
                user = new User(
                        (String) map.get("username"),
                        (String) map.get("password"),
                        (String) map.get("nickname")
                );
            } else {
                user = (User) userObj;
            }
        } catch (Exception e) {
            log.error("反序列化用户信息失败", e);
            return Result.error("系统错误");
        }

        if (!user.getPassword().equals(password)) {
            return Result.error(400, "密码错误");
        }

        // 生成Token
        String token = UUID.randomUUID().toString().replace("-", "");
        String tokenKey = Constants.TOKEN_PREFIX + token;

        // 存储Token -> 用户名映射（使用StringRedisTemplate兼容的方式）
        redisService.set(tokenKey, username, Constants.TOKEN_EXPIRE_SECONDS);
        log.info("用户登录成功：{}，Token：{}", username, token);

        return Result.success("登录成功", token);
    }

    /**
     * 用户登出
     */
    public Result<Void> logout(String token) {
        if (token == null || token.isBlank()) {
            return Result.error(400, "Token不能为空");
        }

        String tokenKey = Constants.TOKEN_PREFIX + token;
        Boolean deleted = redisService.delete(tokenKey);

        if (deleted != null && deleted) {
            log.info("用户登出成功，Token：{}", token);
            return Result.success("登出成功", null);
        } else {
            return Result.error(400, "Token无效");
        }
    }

    /**
     * 根据Token获取用户信息
     */
    public User getUserByToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }

        String tokenKey = Constants.TOKEN_PREFIX + token;
        Object usernameObj = redisService.get(tokenKey);
        if (usernameObj == null) {
            return null;
        }

        String username = usernameObj.toString();
        String userKey = Constants.USER_PREFIX + username;
        Object userObj = redisService.get(userKey);

        if (userObj == null) {
            return null;
        }

        try {
            if (userObj instanceof java.util.Map) {
                java.util.Map<String, Object> map = (java.util.Map<String, Object>) userObj;
                return new User(
                        (String) map.get("username"),
                        (String) map.get("password"),
                        (String) map.get("nickname")
                );
            } else {
                return (User) userObj;
            }
        } catch (Exception e) {
            log.error("反序列化用户信息失败", e);
            return null;
        }
    }

    /**
     * 根据用户名获取用户信息
     */
    public User getUserByUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }

        String userKey = Constants.USER_PREFIX + username;
        Object userObj = redisService.get(userKey);

        if (userObj == null) {
            return null;
        }

        try {
            if (userObj instanceof java.util.Map) {
                java.util.Map<String, Object> map = (java.util.Map<String, Object>) userObj;
                return new User(
                        (String) map.get("username"),
                        (String) map.get("password"),
                        (String) map.get("nickname")
                );
            } else {
                return (User) userObj;
            }
        } catch (Exception e) {
            log.error("反序列化用户信息失败", e);
            return null;
        }
    }
}
