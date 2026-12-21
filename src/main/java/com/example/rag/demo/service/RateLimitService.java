package com.example.rag.demo.service;

import com.example.rag.demo.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 固定窗口限流：同一个来源（IP）每分钟最多问10次
 * 为什么必须做：每问一次就用一次大模型=花钱
 * 没有限流，一个死循环的前端、一次误操作连点、一个恶意脚本都能在几分钟内把额度刷爆
 * <p>
 * 实现原理（固定窗口计数）
 * 1. INCR key        → 当前窗口计数 +1
 * 2. 第一次时 EXPIRE  → 给 key 设 60 秒生命周期，到期自动删除
 * 3. 计数 > 阈值      → 拒绝
 * 简单、原子、够用。缺点：窗口边界处可能瞬时放过 2 倍流量（学习阶段可接受）。
 */
@Service
public class RateLimitService {
    /**
     * 每分钟允许次数（测试时可以先改成3，方便验证）
     */
    private static final int LIMIT_PER_MINUTE = 10;
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);
    private final StringRedisTemplate redis;

    public RateLimitService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * @param clientKey 限流维度,这里用客户端ip
     * @thorws BizException code=420时表示太频繁
     */
    public void checkChat(String clientKey) {

        String key = "rate:chat:" + clientKey;
        //INCR是原子操作：并发请求也不会算错
        Long count = redis.opsForValue().increment(key);
        Long ttlSeconds = redis.getExpire(key); //秒；-1无过期，-2不存在
        //第一次计数，或这个key意外没有过期时间（防止永久锁死），都补设TTL
        if (count != null && (count == 1 || ttlSeconds == null || ttlSeconds < 0)) {
            redis.expire(key, WINDOW);
        }
        if (count != null && count > LIMIT_PER_MINUTE) {
            long wait = (ttlSeconds == null || ttlSeconds < 0) ? WINDOW.getSeconds() : ttlSeconds;
            throw new BizException(429, "提问太频繁了，请" + wait + "秒后再试");
        }
    }

}
