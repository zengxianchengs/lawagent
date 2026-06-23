package org.example.user.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.common.Constants;
import org.example.common.Result;
import org.example.entity.User;
import org.example.user.service.UserService;
import org.springframework.web.bind.annotation.*;

/**
 * 用户控制器
 * 提供注册、登录、登出、获取用户信息接口
 * 
 * 注意：在微服务架构下，鉴权由网关统一处理
 * login和register接口在网关白名单中，无需Token
 * 其他接口需要Token（由网关验证后转发）
 */
@Slf4j
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 用户注册
     * POST /user/register
     */
    @PostMapping("/register")
    public Result<Void> register(@RequestParam String username,
                                  @RequestParam String password,
                                  @RequestParam(required = false) String nickname) {
        return userService.register(username, password, nickname);
    }

    /**
     * 用户登录
     * POST /user/login
     * 返回Token
     */
    @PostMapping("/login")
    public Result<String> login(@RequestParam String username,
                                 @RequestParam String password) {
        return userService.login(username, password);
    }

    /**
     * 用户登出
     * POST /user/logout
     * 网关已验证Token，直接从Header获取
     */
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        String token = request.getHeader(Constants.TOKEN_HEADER);
        return userService.logout(token);
    }

    /**
     * 获取当前登录用户信息
     * GET /user/info
     * 网关已验证Token并传递了用户名
     */
    @GetMapping("/info")
    public Result<User> getUserInfo(HttpServletRequest request) {
        // 优先从网关传递的Header获取用户名
        String username = request.getHeader(Constants.HEADER_USER);
        if (username != null && !username.isBlank()) {
            User user = userService.getUserByUsername(username);
            if (user != null) {
                user.setPassword(null);
                return Result.success(user);
            }
        }

        // 兼容直接通过Token获取
        String token = request.getHeader(Constants.TOKEN_HEADER);
        User user = userService.getUserByToken(token);
        if (user != null) {
            user.setPassword(null);
            return Result.success(user);
        }
        return Result.error("获取用户信息失败");
    }

    /**
     * 验证Token是否有效
     * GET /user/verify
     * 如果网关允许请求到达这里，说明Token有效
     */
    @GetMapping("/verify")
    public Result<Void> verifyToken() {
        return Result.success("Token有效", null);
    }
}
