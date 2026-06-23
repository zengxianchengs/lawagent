package org.example.common;

/**
 * 系统常量
 */
public class Constants {

    /**
     * Redis Token Key前缀
     */
    public static final String TOKEN_PREFIX = "law_agent:token:";

    /**
     * Redis User Key前缀
     */
    public static final String USER_PREFIX = "law_agent:user:";

    /**
     * Token过期时间（秒） - 24小时
     */
    public static final long TOKEN_EXPIRE_SECONDS = 86400;

    /**
     * Token请求Header名称
     */
    public static final String TOKEN_HEADER = "Authorization";

    /**
     * 网关传递的用户名Header
     */
    public static final String HEADER_USER = "X-User-Name";
}
